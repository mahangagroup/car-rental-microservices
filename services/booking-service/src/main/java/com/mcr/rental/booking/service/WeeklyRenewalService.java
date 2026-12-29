package com.mcr.rental.booking.service;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.stripe.Stripe;
import com.stripe.model.Invoice;
import com.stripe.model.InvoiceItem;
import com.stripe.param.InvoiceCreateParams;
import com.stripe.param.InvoiceItemCreateParams;
import com.stripe.param.InvoiceListParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Weekly renewals for long-term renters (enabled per booking with weeklyRenewTotal > 0).
 *
 *  - Hourly: when a renter's return time is within 12 hours (or just passed) and no renewal is pending,
 *    create a Stripe invoice for the weekly total, set it as the booking's pending extension, and text the renter.
 *  - Any payment (full, partial, custom) accumulates; the trip extends 7 days only once the week is fully paid.
 *    The existing invoice.paid webhook already does the accumulating; this job also reconciles paid invoices
 *    the webhook missed, and never applies the same invoice twice.
 *  - Text replies: 1 = pay in full, 2 = pay half, or an amount (minimum $100).
 */
@Service
public class WeeklyRenewalService {

    private static final double MIN_PAYMENT = 100.0;
    private static final long   WINDOW_HOURS = 12;
    private static final Set<String> SKIP_STATUS = Set.of(
        "CANCELLED", "COMPLETED", "REJECTED", "REQUESTED", "LICENSE_REVIEW", "NO_VEHICLE");
    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("EEE MMM d 'at' h:mma z").withZone(ZoneId.of("America/Chicago"));

    private final BookingRepository   bookingRepo;
    private final BookingEmailService emailService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VoiceCallService voice;

    private final SmsService          smsService;
    private final UserClient          userClient;

    @Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${twilio.admin-number:+19047186455}")
    private String adminNumber;

    public WeeklyRenewalService(BookingRepository bookingRepo, BookingEmailService emailService,
                                SmsService smsService, UserClient userClient) {
        this.bookingRepo  = bookingRepo;
        this.emailService = emailService;
        this.smsService   = smsService;
        this.userClient   = userClient;
    }

    private static double r2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static String money(double v) { return String.format("%.2f", v); }
    private static String shortId(Booking b) {
        String id = b.getId();
        return id.substring(Math.max(0, id.length() - 8)).toUpperCase();
    }

    // ── Hourly cycle ─────────────────────────────────────────────────────────
    @Scheduled(cron = "0 10 * * * *")
    public void hourly() {
        try { runCycle(); } catch (Exception e) {
            System.err.println("[WeeklyRenewal] Cycle failed: " + e.getMessage());
        }
    }

    public synchronized Map<String, Object> runCycle() {
        List<Booking> enabled = new ArrayList<>();
        for (Booking b : bookingRepo.findAll()) {
            if (b.getWeeklyRenewTotal() > 0) enabled.add(b);
        }
        int created = 0, reconciled = 0, nudged = 0, called = 0;
        for (Booking b : enabled) {
            try {
                if (b.getStatus() != null && SKIP_STATUS.contains(b.getStatus())) continue;
                if (b.getEndDate() == null) continue;
                boolean hasPending = b.getPendingExtensionEndDate() != null
                                  && !b.getPendingExtensionEndDate().isBlank();
                if (hasPending) {
                    if (reconcile(b)) reconciled++;
                    hasPending = b.getPendingExtensionEndDate() != null
                              && !b.getPendingExtensionEndDate().isBlank();
                    if (hasPending && maybeNudge(b)) nudged++;
                    if (hasPending && maybeCall(b, false)) called++;
                    continue;
                }
                Instant now = Instant.now();
                if (now.isBefore(b.getEndDate().minus(WINDOW_HOURS, ChronoUnit.HOURS))) continue;
                if (now.isAfter(b.getEndDate().plus(10, ChronoUnit.DAYS))) continue;
                createRenewal(b);
                created++;
            } catch (Exception e) {
                System.err.println("[WeeklyRenewal] Failed for booking " + b.getId() + ": " + e.getMessage());
            }
        }
        System.out.println("[WeeklyRenewal] enabled=" + enabled.size() + " created=" + created
            + " reconciled=" + reconciled + " nudged=" + nudged + " called=" + called);
        Map<String, Object> out = new HashMap<>();
        out.put("enabled", enabled.size());
        out.put("created", created);
        out.put("reconciled", reconciled);
        out.put("nudged", nudged);
        out.put("called", called);
        return out;
    }

    // ── Create next week's invoice ───────────────────────────────────────────
    private void createRenewal(Booking b) throws Exception {
        String cust = b.getStripeCustomerId();
        if (cust == null || cust.isBlank()) {
            System.err.println("[WeeklyRenewal] No stripeCustomerId for " + b.getId() + " — skipped");
            return;
        }
        double total  = r2(b.getWeeklyRenewTotal());
        Instant newEnd = b.getEndDate().plus(7, ChronoUnit.DAYS);
        double tax  = b.getTaxRate() > 0 ? r2(total - total / (1 + b.getTaxRate() / 100.0)) : 0;
        double cost = r2(total - tax);

        String url = createInvoice(b, total, newEnd, "weeklyRenewal");

        b.setPendingExtensionEndDate(newEnd.toString());
        b.setPendingExtensionCost(cost);
        b.setPendingExtensionTax(tax);
        b.setPendingExtensionTotal(total);
        b.setExtensionAmountDue(total);
        b.setExtensionAmountCollected(0);
        b.setExtensionPaymentStatus("PENDING_PAYMENT");
        b.setExtensionReminder1Sent(false);
        b.setExtensionReminder2Sent(false);
        b.setWeeklyRenewNotifiedAt(Instant.now());
        bookingRepo.save(b);

        String first = firstName(b);
        smsToRenter(b, "Hi " + first + ", your MCR weekly rental renews for $" + money(total)
            + " (new return: " + DATE_FMT.format(newEnd) + "). Choose how to pay (in full, half, or another amount): https://drivemcr.com/pay-week/" + b.getId()
            + "\nOr reply 1 = pay in full, 2 = pay $" + money(r2(total / 2.0))
            + ", or reply an amount (min $" + (int) MIN_PAYMENT + "). Your trip extends once the full week is paid.");
        emailAdmin("Weekly renewal invoice created — #" + shortId(b) + " ($" + money(total) + ")",
            "<p>Renter: " + escape(userClient.getUserName(b.getUserId())) + "</p>"
          + "<p>Booking #" + shortId(b) + " · Amount $" + money(total) + " · New return " + DATE_FMT.format(newEnd) + "</p>"
          + "<p>Invoice: " + url + "</p><p>The renter was texted the link and the 1 / 2 / amount reply options.</p>");
        System.out.println("[WeeklyRenewal] Invoice created for " + b.getId() + " total=" + total + " newEnd=" + newEnd);
    }

    private String createInvoice(Booking b, double amount, Instant newEnd, String marker) throws Exception {
        Stripe.apiKey = stripeSecretKey;
        String cust = b.getStripeCustomerId();
        voidOpenWeeklyInvoices(b);
        Invoice invoice = Invoice.create(InvoiceCreateParams.builder()
            .setCustomer(cust)
            .setCollectionMethod(InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
            .setDaysUntilDue(0L)
            .putMetadata("bookingId", b.getId())
            .putMetadata(marker, "true")
            .putMetadata("newEndDate", newEnd.toString())
            .build());
        InvoiceItem.create(InvoiceItemCreateParams.builder()
            .setCustomer(cust)
            .setInvoice(invoice.getId())
            .setAmount(Math.round(amount * 100.0))
            .setCurrency("usd")
            .setDescription("MCR Car Rental — weekly rental #" + shortId(b) + " (week ending " + DATE_FMT.format(newEnd) + ")")
            .build());
        invoice = invoice.finalizeInvoice();
        return invoice.getHostedInvoiceUrl();
    }

    /** Void any still-open weekly invoice for this booking so there is only ever one open. */
    private void voidOpenWeeklyInvoices(Booking b) {
        try {
            InvoiceListParams p = InvoiceListParams.builder()
                .setCustomer(b.getStripeCustomerId())
                .setStatus(InvoiceListParams.Status.OPEN)
                .setLimit(30L).build();
            for (Invoice inv : Invoice.list(p).getData()) {
                Map<String, String> md = inv.getMetadata();
                if (md == null || !b.getId().equals(md.get("bookingId"))) continue;
                if (!"true".equals(md.get("weeklyRenewal")) && !"true".equals(md.get("weeklyPay"))) continue;
                try { inv.voidInvoice(); System.out.println("[WeeklyRenewal] Voided open invoice " + inv.getId()); }
                catch (Exception e) { System.err.println("[WeeklyRenewal] Void failed " + inv.getId() + ": " + e.getMessage()); }
            }
        } catch (Exception e) {
            System.err.println("[WeeklyRenewal] Could not list open invoices: " + e.getMessage());
        }
    }

    // ── Reconcile paid invoices the webhook missed ───────────────────────────
    private boolean reconcile(Booking b) {
        boolean applied = false;
        try {
            String cust = b.getStripeCustomerId();
            if (cust == null || cust.isBlank()) return false;
            Stripe.apiKey = stripeSecretKey;
            InvoiceListParams p = InvoiceListParams.builder()
                .setCustomer(cust).setStatus(InvoiceListParams.Status.PAID).setLimit(30L).build();
            for (Invoice inv : Invoice.list(p).getData()) {
                if (b.getPendingExtensionEndDate() == null || b.getPendingExtensionEndDate().isBlank()) break;
                Map<String, String> md = inv.getMetadata();
                if (md == null || !b.getId().equals(md.get("bookingId"))) continue;
                if (!"true".equals(md.get("weeklyRenewal")) && !"true".equals(md.get("weeklyPay"))) continue;
                if (b.getAppliedInvoiceIds().contains(inv.getId())) continue;
                double amount = inv.getAmountPaid() == null ? 0 : inv.getAmountPaid() / 100.0;
                if (amount <= 0) continue;
                applyPayment(b, inv.getId(), amount);
                applied = true;
            }
        } catch (Exception e) {
            System.err.println("[WeeklyRenewal] Reconcile failed for " + b.getId() + ": " + e.getMessage());
        }
        return applied;
    }

    private void applyPayment(Booking b, String invoiceId, double amount) {
        b.getAppliedInvoiceIds().add(invoiceId);
        b.setRentalCardPaid(b.getRentalCardPaid() + amount);
        double collected = b.getExtensionAmountCollected() + amount;
        b.setExtensionAmountCollected(collected);
        double totalDue  = b.getPendingExtensionTotal();
        double remaining = totalDue - collected;
        if (collected >= totalDue - 0.01) {
            Instant newEnd = Instant.parse(b.getPendingExtensionEndDate());
            b.setEndDate(newEnd);
            b.setRentalDays(b.getRentalDays() + 7);
            b.setGrandTotal(b.getGrandTotal() + totalDue);
            b.setExtensionPaymentStatus("PAID");
            b.setOverdueNoticeSent(false);
            b.setTripEndingNotificationSent(false);
            b.setTripEnding4HrSent(false);
            b.setTripEnding1HrSent(false);
            b.setPendingExtensionEndDate(null);
            b.setPendingExtensionTotal(0);
            b.setPendingExtensionCost(0);
            b.setPendingExtensionTax(0);
            b.setExtensionAmountDue(0);
            b.setExtensionAmountCollected(0);
            b.setExtensionReminder1Sent(false);
            b.setExtensionReminder2Sent(false);
            bookingRepo.save(b);
            smsToRenter(b, "MCR Car Rental: payment received — thank you! Your rental is extended through "
                + DATE_FMT.format(newEnd) + ". Questions? (469) 215-5413");
            emailAdmin("Weekly renewal paid (reconciled) — #" + shortId(b),
                "<p>Booking #" + shortId(b) + " extended to " + DATE_FMT.format(newEnd)
              + ". Applied invoice " + invoiceId + " ($" + money(amount) + ") that the webhook had not processed.</p>");
        } else {
            b.setExtensionAmountDue(Math.max(0, remaining));
            b.setExtensionPaymentStatus("PARTIAL");
            bookingRepo.save(b);
            smsToRenter(b, "MCR Car Rental: we received $" + money(amount) + ". Remaining for this week: $"
                + money(remaining) + ". Reply 1 to pay it now, or an amount (min $"
                + (int) Math.min(MIN_PAYMENT, remaining) + ").");
        }
    }

    // ── Daily phone call while a renewal is unpaid ───────────────────────────
    private static final ZoneId CENTRAL = ZoneId.of("America/Chicago");

    private static String spoken(double v) {
        long dollars = (long) v; long cents = Math.round((v - dollars) * 100);
        return cents == 0 ? dollars + " dollars" : dollars + " dollars and " + cents + " cents";
    }

    // ── Call history and results ─────────────────────────────────────────────
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.mcr.rental.booking.repo.CollectionEventRepository callEvents;

    private final java.util.concurrent.ConcurrentHashMap<String, Instant> callResultsDue =
        new java.util.concurrent.ConcurrentHashMap<>();

    private void logCall(String bookingId, String text) {
        try {
            if (callEvents == null) return;
            com.mcr.rental.booking.model.CollectionEvent e = new com.mcr.rental.booking.model.CollectionEvent();
            e.bookingId = bookingId; e.type = "CALL"; e.by = "SYSTEM"; e.text = text; e.at = Instant.now();
            callEvents.save(e);
        } catch (Exception ex) { System.err.println("[WeeklyRenewal] call log failed: " + ex.getMessage()); }
    }

    /** Every minute: record the outcome of calls placed more than 90 seconds ago. */
    @Scheduled(fixedDelay = 60000, initialDelay = 90000)
    public void checkCallResults() {
        for (Map.Entry<String, Instant> en : new ArrayList<>(callResultsDue.entrySet())) {
            try {
                if (en.getValue().isAfter(Instant.now().minusSeconds(90))) continue;
                Optional<Booking> ob = bookingRepo.findById(en.getKey());
                if (ob.isEmpty()) { callResultsDue.remove(en.getKey()); continue; }
                if (checkResult(ob.get()) || en.getValue().isBefore(Instant.now().minus(30, ChronoUnit.MINUTES)))
                    callResultsDue.remove(en.getKey());
            } catch (Exception e) {
                System.err.println("[WeeklyRenewal] call result check failed: " + e.getMessage());
            }
        }
    }

    /** Returns true once the result has been recorded. */
    private boolean checkResult(Booking b) {
        String sid = b.getWeeklyRenewCallSid();
        if (voice == null || sid == null || sid.isBlank()) return true;
        if (b.isWeeklyRenewCallLogged()) return true;
        String[] info = voice.callInfo(sid);
        String st = info[0];
        if (st == null || st.equals("queued") || st.equals("ringing") || st.equals("in-progress")) return false;
        String first = firstName(b);
        boolean unanswered = st.equals("no-answer") || st.equals("busy") || st.equals("failed") || st.equals("canceled");
        String res;
        if (st.equals("no-answer")) res = "no answer";
        else if (st.equals("busy")) res = "line busy";
        else if (st.equals("failed")) res = "call failed";
        else if (st.equals("canceled")) res = "call canceled";
        else res = "answered, " + (info[1] == null ? "0" : info[1]) + " seconds on the call";
        String extra = (unanswered && !b.isWeeklyRenewRetryDone()) ? " A retry may follow later today." : "";
        b.setWeeklyRenewCallLogged(true);
        bookingRepo.save(b);
        logCall(b.getId(), "Call to " + first + ": " + res + "." + extra);
        try { smsService.send(adminNumber, "[MCR] Call result for " + first + ": " + res + "." + extra); }
        catch (Exception ignored) {}
        return true;
    }

    /** Same-day retry: 3+ hours after a call Twilio says went unanswered (no answer, busy, failed). */
    private boolean retryDue(Booking b, Instant last, Instant now) {
        if (voice == null || b.isWeeklyRenewRetryDone()) return false;
        String sid = b.getWeeklyRenewCallSid();
        if (sid == null || sid.isBlank()) return false;
        if (last.isAfter(now.minus(3, ChronoUnit.HOURS))) return false;
        if (!last.atZone(CENTRAL).toLocalDate().equals(now.atZone(CENTRAL).toLocalDate())) return false;
        String st = voice.status(sid);
        return "no-answer".equals(st) || "busy".equals(st) || "failed".equals(st) || "canceled".equals(st);
    }

    /** Calls the renter once per day (9 AM to 8 PM Central) while the week is unpaid and past due. */
    private boolean maybeCall(Booking b, boolean force) {
        if (voice == null || b.getEndDate() == null) return false;
        Instant now = Instant.now();
        boolean retry = false;
        if (!force) {
            if (now.isBefore(b.getEndDate())) return false;
            if (now.isAfter(b.getEndDate().plus(10, ChronoUnit.DAYS))) return false;
            int hr = now.atZone(CENTRAL).getHour();
            if (hr < 9 || hr >= 20) return false;
            Instant last = b.getWeeklyRenewCalledAt();
            if (last != null && last.isAfter(now.minus(22, ChronoUnit.HOURS))) {
                if (!retryDue(b, last, now)) return false;
                retry = true;
            }
        }
        double remaining = r2(b.getPendingExtensionTotal() - b.getExtensionAmountCollected());
        if (remaining <= 0.01) return false;
        String phone;
        try { phone = userClient.getUserPhone(b.getUserId()); } catch (Exception e) { return false; }
        if (phone == null || phone.isBlank()) return false;
        String first = firstName(b);
        String twiml = "<Response><Pause length=\"2\"/>"
            + "<Say voice=\"Polly.Joanna\">Hello " + escape(first) + ". This is M C R Car Rental calling about your weekly rental payment. "
            + "You have " + spoken(remaining) + " due. Your rental is not extended until the week is paid in full. "
            + "We have texted you a payment link. You can pay the full amount, or any amount of one hundred dollars or more. "
            + "To speak with us now, please stay on the line.</Say>"
            + "<Dial timeout=\"25\">" + adminNumber + "</Dial>"
            + "<Say voice=\"Polly.Joanna\">We could not connect you. Please call us back at 4 6 9, 2 1 5, 5 4 1 3. Thank you.</Say>"
            + "</Response>";
        if (!retry) smsToRenter(b, "Hi " + first + ", MCR Car Rental: we are calling about your $" + money(remaining)
            + " weekly payment. Pay any amount of $100 or more here: https://drivemcr.com/pay-week/" + b.getId());
        String sid = voice.callSid(phone, twiml);
        boolean ok = sid != null;
        if (ok) {
            if (retry) { b.setWeeklyRenewRetryDone(true); }
            else { b.setWeeklyRenewCalledAt(now); b.setWeeklyRenewRetryDone(false); }
            b.setWeeklyRenewCallSid(sid);
            b.setWeeklyRenewCallPlacedAt(now);
            b.setWeeklyRenewCallLogged(false);
            callResultsDue.put(b.getId(), now);
            logCall(b.getId(), (retry ? "Retry call placed to " : "Automated call placed to ") + first
                + " about $" + money(remaining) + " due.");
            bookingRepo.save(b);
            smsService.send(adminNumber, "[MCR] Called " + first + " about $" + money(remaining) + " due (weekly renewal).");
        }
        return ok;
    }

    /** Admin: call the renter right now. */
    public Map<String, Object> callNow(String bookingId) {
        Map<String, Object> out = new HashMap<>();
        Optional<Booking> ob = bookingRepo.findById(bookingId);
        if (ob.isEmpty()) { out.put("error", "Booking not found"); return out; }
        Booking b = ob.get();
        boolean pending = b.getPendingExtensionEndDate() != null && !b.getPendingExtensionEndDate().isBlank();
        if (!pending) { out.put("error", "No pending weekly payment on this booking"); return out; }
        out.put("called", maybeCall(b, true));
        return out;
    }

    // ── Daily nudge while a renewal is unpaid ────────────────────────────────
    private boolean maybeNudge(Booking b) {
        if (b.getEndDate() == null) return false;
        Instant now = Instant.now();
        if (now.isBefore(b.getEndDate().minus(WINDOW_HOURS, ChronoUnit.HOURS))) return false;
        if (now.isAfter(b.getEndDate().plus(10, ChronoUnit.DAYS))) return false;
        Instant last = b.getWeeklyRenewNotifiedAt();
        if (last != null && last.isAfter(now.minus(24, ChronoUnit.HOURS))) return false;
        double remaining = r2(b.getPendingExtensionTotal() - b.getExtensionAmountCollected());
        if (remaining <= 0.01) return false;
        smsToRenter(b, "Hi " + firstName(b) + ", MCR weekly rental: $" + money(remaining)
            + " is still due. Choose how to pay: https://drivemcr.com/pay-week/" + b.getId() + "  Or reply 1 to pay it now, 2 to pay $" + money(Math.min(remaining, r2(b.getPendingExtensionTotal() / 2.0)))
            + ", or an amount (min $" + (int) Math.min(MIN_PAYMENT, remaining) + ").");
        b.setWeeklyRenewNotifiedAt(now);
        bookingRepo.save(b);
        return true;
    }

    // ── Incoming text: 1 / 2 / amount ────────────────────────────────────────
    /** Returns true if the reply was a payment choice for a pending weekly renewal. */
    public boolean handleReply(String fromNumber, String phoneDigits, String body) {
        try {
            String t = body == null ? "" : body.trim().replace("$", "").replace(",", "").trim().toLowerCase();
            if (!t.matches("\\d+(\\.\\d{1,2})?")) return false;
            Optional<Booking> ob = findPendingByPhone(phoneDigits);
            if (ob.isEmpty()) return false;
            Booking b = ob.get();
            double total = b.getPendingExtensionTotal();
            double remaining = r2(total - b.getExtensionAmountCollected());
            if (remaining <= 0.01) return false;

            double amt;
            if (t.equals("1")) amt = remaining;
            else if (t.equals("2")) amt = Math.min(remaining, r2(total / 2.0));
            else amt = Double.parseDouble(t);

            double min = Math.min(MIN_PAYMENT, remaining);
            if (amt < min - 0.001) {
                smsService.send(fromNumber, "MCR Car Rental: the minimum payment is $" + money(min)
                    + ". Reply 1 to pay the full $" + money(remaining) + ", or an amount of $" + money(min) + " or more.");
                return true;
            }
            if (amt > remaining + 0.01) {
                smsService.send(fromNumber, "MCR Car Rental: your balance for this week is $" + money(remaining)
                    + ". Reply 1 to pay it, or a smaller amount.");
                return true;
            }
            amt = Math.min(amt, remaining);
            Instant newEnd = Instant.parse(b.getPendingExtensionEndDate());
            String url = createInvoice(b, amt, newEnd, "weeklyPay");
            boolean full = amt >= remaining - 0.01;
            smsService.send(fromNumber, "MCR Car Rental: your $" + money(amt) + " payment link"
                + (full ? " (pays this week in full)" : " (the rest, $" + money(remaining - amt) + ", stays due)")
                + ": " + url);
            smsService.send(adminNumber, "[MCR] " + firstName(b) + " chose to pay $" + money(amt)
                + " toward weekly renewal #" + shortId(b) + " (balance $" + money(remaining) + ").");
            System.out.println("[WeeklyRenewal] Reply invoice " + money(amt) + " booking=" + b.getId());
            return true;
        } catch (Exception e) {
            System.err.println("[WeeklyRenewal] Reply handling failed: " + e.getMessage());
            smsService.send(fromNumber, "MCR Car Rental: something went wrong. Please call (469) 215-5413.");
            return true;
        }
    }

    private Optional<Booking> findPendingByPhone(String phoneDigits) {
        for (Booking b : bookingRepo.findAll()) {
            if (b.getWeeklyRenewTotal() <= 0) continue;
            if (b.getPendingExtensionEndDate() == null || b.getPendingExtensionEndDate().isBlank()) continue;
            String st = b.getExtensionPaymentStatus();
            if (!"PENDING_PAYMENT".equals(st) && !"PARTIAL".equals(st) && !"BALANCE_DUE".equals(st)) continue;
            if (b.getStatus() != null && SKIP_STATUS.contains(b.getStatus())) continue;
            if (phoneMatches(b.getUserId(), phoneDigits)) return Optional.of(b);
        }
        return Optional.empty();
    }

    // ── Admin switch ─────────────────────────────────────────────────────────
    public Map<String, Object> setEnabled(String bookingId, double total) {
        Booking b = bookingRepo.findById(bookingId).orElse(null);
        Map<String, Object> out = new HashMap<>();
        if (b == null) { out.put("error", "Booking not found"); return out; }
        b.setWeeklyRenewTotal(total < 0 ? 0 : r2(total));
        bookingRepo.save(b);
        out.put("status", total > 0 ? "enabled" : "disabled");
        out.put("weeklyRenewTotal", b.getWeeklyRenewTotal());
        out.put("returnTime", b.getEndDate() == null ? null : b.getEndDate().toString());
        return out;
    }

    // ── Public pay page: one link, choose full / half / other amount ─────────
    private Optional<Booking> pendingById(String bookingId) {
        Optional<Booking> ob = bookingRepo.findById(bookingId);
        if (ob.isEmpty()) return Optional.empty();
        Booking b = ob.get();
        if (b.getWeeklyRenewTotal() <= 0) return Optional.empty();
        if (b.getPendingExtensionEndDate() == null || b.getPendingExtensionEndDate().isBlank()) return Optional.empty();
        String st = b.getExtensionPaymentStatus();
        if (!"PENDING_PAYMENT".equals(st) && !"PARTIAL".equals(st) && !"BALANCE_DUE".equals(st)) return Optional.empty();
        if (b.getStatus() != null && SKIP_STATUS.contains(b.getStatus())) return Optional.empty();
        return Optional.of(b);
    }

    public Map<String, Object> payInfo(String bookingId) {
        Map<String, Object> out = new HashMap<>();
        Optional<Booking> ob = pendingById(bookingId);
        if (ob.isEmpty()) { out.put("found", false); return out; }
        Booking b = ob.get();
        double total = b.getPendingExtensionTotal();
        double remaining = r2(total - b.getExtensionAmountCollected());
        if (remaining <= 0.01) { out.put("found", false); return out; }
        out.put("found", true);
        out.put("firstName", firstName(b));
        out.put("total", total);
        out.put("remaining", remaining);
        out.put("half", Math.min(remaining, r2(total / 2.0)));
        out.put("minPayment", Math.min(MIN_PAYMENT, remaining));
        out.put("newReturn", DATE_FMT.format(Instant.parse(b.getPendingExtensionEndDate())));
        return out;
    }

    public Map<String, Object> startPayment(String bookingId, String mode, Double customAmount) {
        Map<String, Object> out = new HashMap<>();
        Optional<Booking> ob = pendingById(bookingId);
        if (ob.isEmpty()) { out.put("error", "Nothing is due on this booking."); return out; }
        Booking b = ob.get();
        double total = b.getPendingExtensionTotal();
        double remaining = r2(total - b.getExtensionAmountCollected());
        if (remaining <= 0.01) { out.put("error", "Nothing is due on this booking."); return out; }
        if (b.getStripeCustomerId() == null || b.getStripeCustomerId().isBlank()) {
            out.put("error", "We couldn't start the payment. Please call (469) 215-5413."); return out;
        }
        double amt;
        if ("full".equals(mode)) amt = remaining;
        else if ("half".equals(mode)) amt = Math.min(remaining, r2(total / 2.0));
        else if ("custom".equals(mode) && customAmount != null && !customAmount.isNaN()) amt = r2(customAmount);
        else { out.put("error", "Please choose an amount."); return out; }
        double min = Math.min(MIN_PAYMENT, remaining);
        if (amt < min - 0.001) { out.put("error", "The minimum payment is $" + money(min) + "."); return out; }
        if (amt > remaining + 0.01) { out.put("error", "The most you can pay is $" + money(remaining) + "."); return out; }
        amt = Math.min(amt, remaining);
        try {
            String url = createInvoice(b, amt, Instant.parse(b.getPendingExtensionEndDate()), "weeklyPay");
            out.put("url", url);
            out.put("amount", amt);
            System.out.println("[WeeklyRenewal] Pay page invoice $" + money(amt) + " booking=" + b.getId());
        } catch (Exception e) {
            System.err.println("[WeeklyRenewal] Pay page failed: " + e.getMessage());
            out.put("error", "We couldn't start the payment. Please call (469) 215-5413.");
        }
        return out;
    }


    // ── helpers ──────────────────────────────────────────────────────────────
    private boolean phoneMatches(String userId, String phoneDigits) {
        try {
            String p = userClient.getUserPhone(userId);
            if (p == null) return false;
            String pd = p.replaceAll("[^0-9]", "");
            if (pd.length() == 11 && pd.startsWith("1")) pd = pd.substring(1);
            return pd.equals(phoneDigits);
        } catch (Exception e) { return false; }
    }

    private String firstName(Booking b) {
        String n = null;
        try { n = userClient.getUserName(b.getUserId()); } catch (Exception ignored) {}
        return (n != null && !n.isBlank()) ? n.trim().split("\\s+")[0] : "there";
    }

    private void smsToRenter(Booking b, String text) {
        try {
            String phone = userClient.getUserPhone(b.getUserId());
            if (phone != null && !phone.isBlank()) smsService.send(phone, text);
        } catch (Exception e) {
            System.err.println("[WeeklyRenewal] SMS failed for " + b.getId() + ": " + e.getMessage());
        }
    }

    private void emailAdmin(String subject, String html) {
        try { emailService.sendRawEmail(null, subject, "<div style='font-family:Arial;padding:16px;'>" + html + "</div>"); }
        catch (Exception e) { System.err.println("[WeeklyRenewal] Admin email failed: " + e.getMessage()); }
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
