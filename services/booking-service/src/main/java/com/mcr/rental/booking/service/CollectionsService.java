package com.mcr.rental.booking.service;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.CollectionCase;
import com.mcr.rental.booking.model.CollectionEvent;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.CollectionCaseRepository;
import com.mcr.rental.booking.repo.CollectionEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestTemplate;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.Invoice;
import com.stripe.model.InvoiceItem;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.CustomerListParams;
import com.stripe.param.InvoiceCreateParams;
import com.stripe.param.InvoiceItemCreateParams;
import com.stripe.param.InvoiceUpdateParams;

/**
 * Tracks bookings with an unpaid extension balance, sends a repeating 24h/48h/72h reminder ladder
 * (texts 8am to 8pm Central only), pauses on a promise to pay, logs every contact, and texts the
 * admin a daily digest so nothing slips through.
 */
@Service
public class CollectionsService {

    private static final ZoneId CT = ZoneId.of("America/Chicago");
    private static final String PAY_URL = "https://drivemcr.com/dashboard";
    private static final String PHONE = "(469) 215-5413";

    private final BookingRepository bookings;
    private final CollectionCaseRepository cases;
    private final CollectionEventRepository events;
    private final UserClient userClient;
    private final VehicleClient vehicleClient;
    private final SmsService smsService;
    private final BookingEmailService emailService;
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private WeeklyRenewalService weekly;   // FOLLOW_UP_CALL

    @Value("${twilio.admin-number:+19047186455}")
    private String adminNumber;
    @Value("${collections.admin-email:mahangagroup@gmail.com}")
    private String adminEmail;
    @Value("${auth.service.url:http://auth-service.railway.internal:80}")
    private String authUrl;
    private final RestTemplate rest = new RestTemplate();

    public CollectionsService(BookingRepository bookings, CollectionCaseRepository cases,
                              CollectionEventRepository events, UserClient userClient,
                              VehicleClient vehicleClient, SmsService smsService,
                              BookingEmailService emailService) {
        this.bookings = bookings;
        this.cases = cases;
        this.events = events;
        this.userClient = userClient;
        this.vehicleClient = vehicleClient;
        this.smsService = smsService;
        this.emailService = emailService;
    }

    // ------------------------------------------------------------ helpers

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** What the renter still owes. The webhook lowers extensionAmountDue after a partial payment, so the
     *  pending total minus the collected amount is the reliable figure. */
    private static double balance(Booking b) {
        double total = b.getPendingExtensionTotal();
        if (total > 0) return Math.max(0.0, round2(total - b.getExtensionAmountCollected()));
        return Math.max(0.0, round2(b.getExtensionAmountDue()));
    }

    private static boolean unpaid(Booking b) {
        String st = b.getStatus();
        if (!"CONFIRMED".equals(st) && !"ACTIVE".equals(st)) return false;
        String ps = b.getExtensionPaymentStatus();
        return ("PENDING_PAYMENT".equals(ps) || "BALANCE_DUE".equals(ps) || "PARTIAL".equals(ps))
                && b.getEndDate() != null && balance(b) > 0;
    }

    private static String safe(Supplier<String> s) {
        try {
            return s.get();
        } catch (Exception e) {
            return null;
        }
    }

    private static String firstName(String name) {
        if (name == null || name.isBlank()) return "there";
        return name.trim().split("\\s+")[0];
    }

    private static String shortId(Booking b) {
        String id = b.getId();
        return id.substring(Math.max(0, id.length() - 8)).toUpperCase();
    }

    private String carName(Booking b) {
        try {
            VehicleDto v = vehicleClient.getVehicleById(b.getVehicleId());
            if (v != null) return v.getYear() + " " + v.getMake() + " " + v.getModel();
        } catch (Exception ignored) {
            // fall through
        }
        return "your vehicle";
    }

    private CollectionCase caseFor(String bookingId) {
        return cases.findByBookingId(bookingId).orElseGet(() -> {
            CollectionCase c = new CollectionCase();
            c.bookingId = bookingId;
            return c;
        });
    }

    private void log(String bookingId, String type, String by, String text) {
        CollectionEvent e = new CollectionEvent();
        e.bookingId = bookingId;
        e.type = type;
        e.by = by;
        e.text = text;
        e.at = Instant.now();
        events.save(e);
        if ("SMS".equals(type) || "EMAIL".equals(type) || "NOTE".equals(type) || "PROMISE".equals(type)) {
            CollectionCase c = caseFor(bookingId);
            c.lastContactAt = e.at;
            cases.save(c);
        }
    }

    private void alertAdmin(String text) {
        try {
            smsService.send(adminNumber, text);
        } catch (Exception e) {
            System.err.println("[Collections] admin SMS failed: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ messages

    private static String smsText(int step, String first, String car, double bal) {
        String amt = String.format("$%.2f", bal);
        switch (step) {
            case 1:
                return "Hi " + first + ", MCR Car Rental: your payment of " + amt + " for the " + car
                        + " is 1 day past due. Please pay now at " + PAY_URL + " or call " + PHONE + " to arrange.";
            case 2:
                return "Hi " + first + ", MCR Car Rental: your payment of " + amt + " for the " + car
                        + " is now 2 days past due. Please pay today at " + PAY_URL + " to keep your rental in good standing, or call " + PHONE + ".";
            case 3:
                return "FINAL NOTICE from MCR Car Rental: " + first + ", your " + amt + " payment for the " + car
                        + " is 3 days past due. Pay today at " + PAY_URL + " or call " + PHONE
                        + " right away to avoid further action under your rental agreement.";
            default:
                return "Hi " + first + ", MCR Car Rental: a reminder that " + amt + " is due for the " + car
                        + ". Pay at " + PAY_URL + " or call " + PHONE + " with any questions.";
        }
    }

    private static String html(String color, String title, String first, String car, double bal, String body) {
        return "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>"
                + "<div style='background:" + color + ";padding:24px;text-align:center;'>"
                + "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>"
                + "<div style='padding:28px;background:#f9f9f9;'>"
                + "<h2 style='color:" + color + ";margin-top:0;'>" + title + "</h2>"
                + "<p>Hi " + first + ",</p><p>" + body + "</p>"
                + "<div style='background:white;border-radius:8px;padding:16px;margin:16px 0;border:2px solid " + color + ";text-align:center;'>"
                + "<p style='margin:0;font-size:22px;font-weight:bold;'>" + String.format("$%.2f", bal) + " due</p>"
                + "<p style='margin:6px 0 0;color:#666;'>" + car + "</p></div>"
                + "<div style='text-align:center;margin:20px 0;'><a href='" + PAY_URL
                + "' style='background:#1565C0;color:white;padding:14px 28px;text-decoration:none;border-radius:8px;font-weight:700;'>Pay now</a></div>"
                + "<p style='color:#666;font-size:14px;'>Need to arrange payment? Call " + PHONE
                + " or email support@drivemcr.com.</p></div></div>";
    }

    private void contactRenter(Booking b, String subject, String sms, String htmlBody, String by) {
        contactRenter(b, subject, sms, htmlBody, by, balance(b));
    }

    private void contactRenter(Booking b, String subject, String sms, String htmlBody, String by, double payAmount) {
        String payLink = payLinkFor(b, payAmount);
        sms = sms.replace("https://drivemcr.com/dashboard", payLink);
        htmlBody = htmlBody.replace("https://drivemcr.com/dashboard", payLink);
        String phone = safe(() -> userClient.getUserPhone(b.getUserId()));
        String email = safe(() -> userClient.getUserEmail(b.getUserId()));
        boolean any = false;
        if (phone != null && !phone.isBlank()) {
            any = true;
            try {
                smsService.send(phone, sms);
                log(b.getId(), "SMS", by, "To " + phone + ": " + sms);
                try {
                    String who = safe(() -> userClient.getUserName(b.getUserId()));
                    smsService.send(adminNumber, "[Copy to " + (who == null ? "renter" : who) + "] " + sms);
                } catch (Exception ignored) {
                    // the copy is best effort
                }
            } catch (Exception e) {
                log(b.getId(), "SMS_FAILED", by, String.valueOf(e.getMessage()));
            }
        }
        if (email != null && !email.isBlank()) {
            any = true;
            try {
                emailService.sendRawEmail(email, subject, htmlBody);
                log(b.getId(), "EMAIL", by, subject);
                try {
                    emailService.sendRawEmail(adminEmail, "[Copy to renter] " + subject, htmlBody);
                } catch (Exception ignored) {
                    // the copy is best effort
                }
            } catch (Exception e) {
                log(b.getId(), "EMAIL_FAILED", by, String.valueOf(e.getMessage()));
            }
        }
        if (!any) log(b.getId(), "NO_CONTACT", by, "Renter has no phone or email on file");
    }

    // ------------------------------------------------------------ list

    public List<Map<String, Object>> rows() {
        Instant now = Instant.now();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Booking b : bookings.findAll()) {
            if (!unpaid(b)) continue;
            CollectionCase c = cases.findByBookingId(b.getId()).orElse(null);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("bookingId", b.getId());
            m.put("shortId", shortId(b));
            m.put("renter", safe(() -> userClient.getUserName(b.getUserId())));
            m.put("phone", safe(() -> userClient.getUserPhone(b.getUserId())));
            m.put("email", safe(() -> userClient.getUserEmail(b.getUserId())));
            m.put("vehicle", carName(b));
            m.put("balance", balance(b));
            m.put("dueAt", b.getEndDate());
            long mins = Duration.between(b.getEndDate(), now).toMinutes();
            m.put("hoursOverdue", Math.round(mins / 6.0) / 10.0);
            m.put("stepSent", c == null ? 0 : c.stepSent);
            m.put("lastContactAt", c == null ? null : c.lastContactAt);
            m.put("promiseUntil", c == null ? null : c.promiseUntil);
            m.put("promiseNote", c == null ? null : c.promiseNote);
            m.put("plan", planView(c, b));
            out.add(m);
        }
        out.sort((x, y) -> Double.compare((Double) y.get("hoursOverdue"), (Double) x.get("hoursOverdue")));
        return out;
    }

    public List<CollectionEvent> eventsFor(String bookingId) {
        return events.findByBookingIdOrderByAtDesc(bookingId);
    }

    // ------------------------------------------------------------ automatic ladder

    @Scheduled(initialDelay = 120000, fixedDelay = 1800000)
    public void scheduledLadder() {
        try {
            runLadder(false);
        } catch (Exception e) {
            System.err.println("[Collections] ladder failed: " + e.getMessage());
        }
    }

    public synchronized Map<String, Object> runLadder(boolean force) {
        Instant now = Instant.now();
        int hourCt = LocalDateTime.ofInstant(now, CT).getHour();
        boolean quiet = hourCt < 8 || hourCt >= 20;
        int sent = 0, paused = 0;
        Set<String> live = new HashSet<>();
        for (Booking b : bookings.findAll()) {
            if (!unpaid(b)) continue;
            live.add(b.getId());
            long hours = Duration.between(b.getEndDate(), now).toHours();
            int target = hours >= 72 ? 3 : hours >= 48 ? 2 : hours >= 24 ? 1 : 0;
            if (target == 0) continue;
            CollectionCase c = caseFor(b.getId());
            if (c.promiseUntil != null && c.promiseUntil.isAfter(now)) {
                paused++;
                continue;
            }
            if (c.stepSent >= target) continue;
            if (quiet && !force) continue;

            String name = safe(() -> userClient.getUserName(b.getUserId()));
            String first = firstName(name);
            String car = carName(b);
            double bal = balance(b);
            String color = target == 3 ? "#b71c1c" : target == 2 ? "#e65100" : "#1565C0";
            String title = target == 3 ? "Final notice: payment overdue"
                    : target == 2 ? "Your payment is 2 days overdue" : "Your payment is past due";
            String body = target == 3
                    ? "This is a final notice. Your payment is now 3 days overdue. Please pay today or call us right away so we can avoid further action under your rental agreement."
                    : target == 2
                    ? "Your rental payment is now 2 days past due. Please pay today to keep your rental in good standing."
                    : "Your rental payment is 1 day past due. Please pay at your earliest convenience, or call us if you need to arrange something.";
            contactRenter(b, "[MCR] " + title + " - Booking #" + shortId(b),
                    smsText(target, first, car, bal), html(color, title, first, car, bal, body), "SYSTEM");

            c = caseFor(b.getId());
            c.stepSent = target;
            c.lastStepAt = now;
            cases.save(c);
            sent++;

            String adminMsg = "MCR collections: reminder " + target + "/3 sent to "
                    + (name == null ? "renter" : name) + " for " + String.format("$%.2f", bal)
                    + " (" + (hours / 24) + "d overdue, #" + shortId(b) + ")."
                    + (target == 3 ? " FINAL NOTICE sent - your call on next step." : "");
            alertAdmin(adminMsg);
            log(b.getId(), "ADMIN_ALERT", "SYSTEM", adminMsg);
        }
        // clean up cases whose booking is no longer unpaid
        for (CollectionCase c : cases.findAll()) {
            if (!live.contains(c.bookingId)) cases.delete(c);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("remindersSent", sent);
        out.put("pausedByPromise", paused);
        out.put("quietHours", quiet && !force);
        return out;
    }

    // ------------------------------------------------------------ daily digest

    @Scheduled(cron = "0 0 9 * * *", zone = "America/Chicago")
    public void dailyDigest() {
        try {
            List<Map<String, Object>> overdue = new ArrayList<>();
            double total = 0;
            for (Map<String, Object> r : rows()) {
                if ((Double) r.get("hoursOverdue") > 0) {
                    overdue.add(r);
                    total += (Double) r.get("balance");
                }
            }
            if (overdue.isEmpty()) return;
            Map<String, Object> worst = overdue.get(0);
            String sms = "MCR collections: " + overdue.size() + " unpaid, " + String.format("$%.2f", total)
                    + " total. Oldest: " + worst.get("renter") + " " + String.format("$%.2f", (Double) worst.get("balance"))
                    + " (" + Math.round((Double) worst.get("hoursOverdue") / 24.0) + "d). Open Admin, Collections.";
            alertAdmin(sms);
            StringBuilder sb = new StringBuilder("<div style='font-family:Arial,sans-serif;'><h2>Collections digest</h2>")
                    .append("<p>").append(overdue.size()).append(" unpaid, ")
                    .append(String.format("$%.2f", total)).append(" total.</p>")
                    .append("<table cellpadding='6' style='border-collapse:collapse;'>")
                    .append("<tr><th align='left'>Renter</th><th align='left'>Car</th><th align='right'>Owed</th><th align='right'>Days overdue</th><th align='left'>Phone</th></tr>");
            for (Map<String, Object> r : overdue) {
                sb.append("<tr><td>").append(r.get("renter")).append("</td><td>").append(r.get("vehicle"))
                        .append("</td><td align='right'>").append(String.format("$%.2f", (Double) r.get("balance")))
                        .append("</td><td align='right'>").append(String.format("%.1f", (Double) r.get("hoursOverdue") / 24.0))
                        .append("</td><td>").append(r.get("phone")).append("</td></tr>");
            }
            sb.append("</table></div>");
            emailService.sendRawEmail(adminEmail, "MCR collections digest: " + overdue.size() + " unpaid", sb.toString());
        } catch (Exception e) {
            System.err.println("[Collections] digest failed: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ admin actions

    public void remindNow(String bookingId, String adminId) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new IllegalStateException("Booking not found"));
        if (!unpaid(b)) throw new IllegalStateException("This booking has no unpaid balance");
        String first = firstName(safe(() -> userClient.getUserName(b.getUserId())));
        String car = carName(b);
        double bal = balance(b);
        contactRenter(b, "[MCR] Payment reminder - Booking #" + shortId(b), smsText(0, first, car, bal),
                html("#1565C0", "Payment reminder", first, car, bal,
                        "This is a reminder that a payment is due on your rental. You can pay below, or call us if you need to arrange something."),
                adminId == null ? "ADMIN" : adminId);
    }

    public void addNote(String bookingId, String note, String adminId) {
        if (note == null || note.isBlank()) throw new IllegalArgumentException("Note is empty");
        log(bookingId, "NOTE", adminId == null ? "ADMIN" : adminId, note.trim());
    }

    public void setPromise(String bookingId, String date, String note, String adminId) {
        LocalDate d = LocalDate.parse(date);
        Instant until = d.atTime(23, 59).atZone(CT).toInstant();
        CollectionCase c = caseFor(bookingId);
        c.promiseUntil = until;
        c.promiseNote = note;
        cases.save(c);
        log(bookingId, "PROMISE", adminId == null ? "ADMIN" : adminId,
                "Promised to pay by " + date + (note == null || note.isBlank() ? "" : ": " + note));
    }

    public void clearPromise(String bookingId, String adminId) {
        CollectionCase c = caseFor(bookingId);
        c.plan = new ArrayList<>();
        c.planStartBalance = 0;
        c.promiseUntil = null;
        c.promiseNote = null;
        cases.save(c);
        log(bookingId, "NOTE", adminId == null ? "ADMIN" : adminId, "Promise to pay cleared, automatic reminders resume");
    }

    // ------------------------------------------------------------ PAYMENT_PLAN

    /** Several promised payments (date, time, amount) for one booking. Paid so far = balance at start - balance now. */
    public synchronized void setPlan(String bookingId, java.util.List<java.util.Map<String, Object>> items,
                                     String note, String adminId) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new IllegalStateException("Booking not found"));
        if (!unpaid(b)) throw new IllegalStateException("This booking has no unpaid balance");
        if (items == null || items.isEmpty()) throw new IllegalArgumentException("Add at least one payment");
        double bal = balance(b);
        Instant now = Instant.now();
        List<CollectionCase.PlanItem> plan = new ArrayList<>();
        double sum = 0;
        for (java.util.Map<String, Object> m : items) {
            CollectionCase.PlanItem it = new CollectionCase.PlanItem();
            try {
                it.amount = round2(Double.parseDouble(String.valueOf(m.get("amount"))));
                LocalDate d = LocalDate.parse(String.valueOf(m.get("date")));
                java.time.LocalTime t = java.time.LocalTime.parse(String.valueOf(m.get("time")));
                it.dueAt = d.atTime(t).atZone(CT).toInstant();
            } catch (Exception e) {
                throw new IllegalArgumentException("Each payment needs a date (YYYY-MM-DD), a time (HH:MM) and an amount");
            }
            if (it.amount <= 0) throw new IllegalArgumentException("Each amount must be more than zero");
            if (it.dueAt.plusSeconds(3600).isBefore(now)) { it.reminded = true; it.missedAlerted = true; it.followUpDone = true; }
            sum += it.amount;
            plan.add(it);
        }
        if (sum > bal + 0.01)
            throw new IllegalArgumentException(String.format(
                    "The payments add up to $%.2f, which is more than the $%.2f owed", sum, bal));
        plan.sort(java.util.Comparator.comparing(x -> x.dueAt));

        CollectionCase c = caseFor(bookingId);
        c.plan = plan;
        c.planStartBalance = bal;
        c.promiseNote = note;
        refreshPlanPromise(c, bal);
        cases.save(c);

        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("EEE MMM d h:mm a").withZone(CT);
        StringBuilder sb = new StringBuilder("Payment plan: ");
        for (CollectionCase.PlanItem it : plan)
            sb.append(String.format("$%.2f by %s; ", it.amount, f.format(it.dueAt)));
        log(bookingId, "PROMISE", adminId == null ? "ADMIN" : adminId,
                sb + String.format("(owed $%.2f)", bal) + (note == null || note.isBlank() ? "" : " " + note));
    }

    /** Keep the reminder pause pointed at the next payment that is not yet covered (plus one hour of grace). */
    private void refreshPlanPromise(CollectionCase c, double bal) {
        if (c.plan == null || c.plan.isEmpty()) return;
        double paid = c.planStartBalance - bal;
        double cum = 0;
        for (CollectionCase.PlanItem it : c.plan) {
            cum += it.amount;
            if (paid < cum - 0.01) {
                c.promiseUntil = it.dueAt.plusSeconds(3600);
                return;
            }
        }
        c.promiseUntil = null;   // every promised payment is covered; normal reminders resume for any remainder
    }

    private List<java.util.Map<String, Object>> planView(CollectionCase c, Booking b) {
        if (c == null || c.plan == null || c.plan.isEmpty()) return null;
        double paid = c.planStartBalance - balance(b);
        double cum = 0;
        Instant now = Instant.now();
        List<java.util.Map<String, Object>> out = new ArrayList<>();
        for (CollectionCase.PlanItem it : c.plan) {
            cum += it.amount;
            boolean covered = paid >= cum - 0.01;
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("dueAt", it.dueAt);
            m.put("amount", it.amount);
            m.put("status", covered ? "PAID" : now.isAfter(it.dueAt.plusSeconds(3600)) ? "MISSED" : "UPCOMING");
            out.add(m);
        }
        return out;
    }

    @Scheduled(initialDelay = 180000, fixedDelay = 600000)
    public void planTick() {
        try {
            runPlans();
        } catch (Exception e) {
            System.err.println("[Collections] plan check failed: " + e.getMessage());
        }
    }

    public synchronized void runPlans() {
        Instant now = Instant.now();
        int hourCt = LocalDateTime.ofInstant(now, CT).getHour();
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("EEE h:mm a").withZone(CT);
        for (CollectionCase c : cases.findAll()) {
            if (c.plan == null || c.plan.isEmpty()) continue;
            Booking b = bookings.findById(c.bookingId).orElse(null);
            if (b == null || !unpaid(b)) continue;
            double bal = balance(b);
            double paid = c.planStartBalance - bal;
            double cum = 0;
            boolean touched = false;
            for (CollectionCase.PlanItem it : c.plan) {
                cum += it.amount;
                if (paid >= cum - 0.01) continue;                       // this payment is covered
                double due = Math.min(it.amount, round2(cum - paid));
                String when = f.format(it.dueAt);

                if (!it.reminded && now.isAfter(it.dueAt.minusSeconds(3600)) && now.isBefore(it.dueAt)
                        && hourCt >= 8 && hourCt < 21) {
                    String first = firstName(safe(() -> userClient.getUserName(b.getUserId())));
                    String car = carName(b);
                    String msg = "Hi " + first + ", MCR Car Rental: your " + String.format("$%.2f", due)
                            + " payment is due " + when + ", as you arranged. Pay at " + PAY_URL
                            + " or call " + PHONE + " if anything changes." + amountNote(b);
                    contactRenter(b, "[MCR] Payment due " + when + " - Booking #" + shortId(b), msg,
                            html("#1565C0", "Payment due " + when, first, car, due,
                                    "This is a reminder of the payment you arranged for " + when + "."), "SYSTEM", due);
                    it.reminded = true;
                    touched = true;
                }
                if (!it.missedAlerted && now.isAfter(it.dueAt.plusSeconds(3600))) {
                    String name = safe(() -> userClient.getUserName(b.getUserId()));
                    String adminMsg = "MCR collections: " + (name == null ? "renter" : name) + " missed a planned payment of "
                            + String.format("$%.2f", due) + " due " + when + " (#" + shortId(b) + "). Balance now "
                            + String.format("$%.2f", bal) + ". Normal reminders resume.";
                    alertAdmin(adminMsg);
                    log(b.getId(), "ADMIN_ALERT", "SYSTEM", adminMsg);
                    it.missedAlerted = true;
                    touched = true;
                }
                // FOLLOW_UP_CALL: text/email + automated call once a missed payment is detected, only 9 AM - 8 PM Central
                if (it.missedAlerted && !it.followUpDone && hourCt >= 9 && hourCt < 20) {
                    String name2 = safe(() -> userClient.getUserName(b.getUserId()));
                    String first2 = firstName(name2);
                    String car2 = carName(b);
                    String sms2 = "Hi " + first2 + ", MCR Car Rental: we did not receive your " + String.format("$%.2f", due)
                            + " payment due " + when + " as you arranged. Please pay now at " + PAY_URL
                            + " or call " + PHONE + " right away." + amountNote(b);
                    String subject2 = "[MCR] Missed payment - Booking #" + shortId(b);
                    String html2 = html("#e65100", "Missed payment", first2, car2, due,
                            "We did not receive the payment you arranged for " + when
                                    + ". Please pay now, or call us right away if something has changed.");
                    boolean called = false;
                    try {
                        java.util.Map<String, Object> res = weekly.callNow(b.getId());
                        called = res != null && Boolean.TRUE.equals(res.get("called"));
                    } catch (Exception ce) {
                        System.err.println("[Collections] follow-up call failed: " + ce.getMessage());
                    }
                    if (called) {
                        // the call already texts the pay link, so send only the email to avoid a double text
                        String email2 = safe(() -> userClient.getUserEmail(b.getUserId()));
                        if (email2 != null && !email2.isBlank()) {
                            try {
                                emailService.sendRawEmail(email2, subject2, html2.replace(PAY_URL, payLinkFor(b, due)));
                                log(b.getId(), "EMAIL", "SYSTEM", subject2);
                            } catch (Exception ee) {
                                log(b.getId(), "EMAIL_FAILED", "SYSTEM", String.valueOf(ee.getMessage()));
                            }
                        }
                    } else {
                        contactRenter(b, subject2, sms2, html2, "SYSTEM", due);
                    }
                    String fuMsg = "MCR collections: follow-up on the missed " + String.format("$%.2f", due) + " payment (due " + when
                            + ", #" + shortId(b) + "): " + (called ? "automated call placed and text sent." : "text and email sent; the call was not placed.");
                    alertAdmin(fuMsg);
                    log(b.getId(), "ADMIN_ALERT", "SYSTEM", fuMsg);
                    it.followUpDone = true;
                    touched = true;
                }
            }
            refreshPlanPromise(c, bal);
            if (touched) c.lastContactAt = now;
            cases.save(c);
        }
    }

    // ------------------------------------------------------------ payments

    /** The same accounting the Stripe webhook does when an invoice for this booking is paid. */
    public synchronized String applyPayment(String bookingId, double amount, String source, String adminId) {
        if (amount <= 0) throw new IllegalArgumentException("Amount must be more than zero");
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new IllegalStateException("Booking not found"));
        String pendingDate = b.getPendingExtensionEndDate();
        if (pendingDate == null || pendingDate.isBlank())
            throw new IllegalStateException("This booking has no pending extension to apply a payment to");
        double collected = b.getExtensionAmountCollected() + amount;
        b.setExtensionAmountCollected(collected);
        double totalDue = b.getPendingExtensionTotal();
        double remaining = totalDue - collected;
        String result;
        if (collected >= totalDue - 0.01) {
            Instant newEnd = Instant.parse(pendingDate);
            b.setEndDate(newEnd);
            if (b.getDailyRate() > 0) {
                int additionalDays = (int) Math.round(totalDue / b.getDailyRate());
                b.setRentalDays(b.getRentalDays() + additionalDays);
            } else {
                b.setRentalDays(b.getRentalDays() + 1);
            }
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
            result = "Paid in full. Trip extended to " + newEnd + ".";
        } else {
            b.setExtensionAmountDue(Math.max(0, remaining));
            b.setExtensionPaymentStatus("PARTIAL");
            result = String.format("Partial payment recorded. $%.2f still owed.", remaining);
        }
        bookings.save(b);
        log(bookingId, "PAYMENT", adminId == null ? "ADMIN" : adminId,
                String.format("$%.2f received (%s). ", amount, source) + result);
        return result;
    }

    private String customerFor(Booking b) throws StripeException {
        String existing = b.getStripeCustomerId();
        if (existing != null && !existing.isBlank()) return existing;
        String email = safe(() -> userClient.getUserEmail(b.getUserId()));
        if (email == null || email.isBlank())
            throw new IllegalStateException("This renter has no email on file, so Stripe cannot invoice them");
        String name = safe(() -> userClient.getUserName(b.getUserId()));
        List<Customer> found = Customer.list(CustomerListParams.builder().setEmail(email).setLimit(1L).build()).getData();
        String id = !found.isEmpty()
                ? found.get(0).getId()
                : Customer.create(CustomerCreateParams.builder().setEmail(email).setName(name).build()).getId();
        b.setStripeCustomerId(id);
        bookings.save(b);
        return id;
    }

    /** A Stripe invoice for any amount up to the balance. It carries the bookingId so the webhook credits it. */
    public synchronized Map<String, Object> createInvoice(String bookingId, double amount, String note, String adminId)
            throws StripeException {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new IllegalStateException("Booking not found"));
        if (!unpaid(b)) throw new IllegalStateException("This booking has no unpaid balance");
        double bal = balance(b);
        if (amount <= 0) throw new IllegalArgumentException("Amount must be more than zero");
        if (amount > bal + 0.01)
            throw new IllegalArgumentException(String.format("That is more than the $%.2f balance", bal));
        String customerId = customerFor(b);
        String sid = shortId(b);
        String desc = (note == null || note.isBlank()) ? "MCR Car Rental - Booking #" + sid + " payment" : note.trim();
        Invoice invoice = Invoice.create(InvoiceCreateParams.builder()
                .setCustomer(customerId)
                .setCollectionMethod(InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
                .setDaysUntilDue(3L)
                .putMetadata("bookingId", bookingId)
                .setDescription("MCR Car Rental - Booking #" + sid)
                .build());
        InvoiceItem.create(InvoiceItemCreateParams.builder()
                .setCustomer(customerId)
                .setInvoice(invoice.getId())
                .setAmount(Math.round(amount * 100.0))
                .setCurrency("usd")
                .setDescription(desc)
                .build());
        invoice = invoice.sendInvoice();
        String url = invoice.getHostedInvoiceUrl() == null ? "" : invoice.getHostedInvoiceUrl();
        String by = adminId == null ? "ADMIN" : adminId;
        log(bookingId, "INVOICE", by,
                String.format("Stripe invoice for $%.2f sent (%s) %s", amount, invoice.getId(), url));

        String phone = safe(() -> userClient.getUserPhone(b.getUserId()));
        String first = firstName(safe(() -> userClient.getUserName(b.getUserId())));
        if (phone != null && !phone.isBlank() && !url.isEmpty()) {
            String sms = "Hi " + first + ", MCR Car Rental: here is your " + String.format("$%.2f", amount)
                    + " payment link: " + url;
            try {
                smsService.send(phone, sms);
                log(bookingId, "SMS", by, "To " + phone + ": " + sms);
                try {
                    smsService.send(adminNumber, "[Copy to " + first + "] " + sms);
                } catch (Exception ignored) {
                    // the copy is best effort
                }
            } catch (Exception e) {
                log(bookingId, "SMS_FAILED", by, String.valueOf(e.getMessage()));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("url", url);
        out.put("invoiceId", invoice.getId());
        return out;
    }

    /** Attaches a hand-made Stripe invoice to this booking. If it is already paid, credits it now. */
    public synchronized String linkInvoice(String bookingId, String invoiceId, String adminId) throws StripeException {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new IllegalStateException("Booking not found"));
        if (invoiceId == null || !invoiceId.trim().startsWith("in_"))
            throw new IllegalArgumentException("Enter the Stripe invoice id (it starts with in_)");
        String id = invoiceId.trim();
        Invoice inv = Invoice.retrieve(id);
        String linked = inv.getMetadata() == null ? null : inv.getMetadata().get("bookingId");
        if (linked != null && !linked.equals(bookingId))
            throw new IllegalStateException("That invoice is already linked to a different booking");
        String by = adminId == null ? "ADMIN" : adminId;
        if (linked != null) {
            return "That invoice is already linked to this booking, so it is credited automatically when paid.";
        }
        for (CollectionEvent e : events.findByBookingIdOrderByAtDesc(bookingId)) {
            if ("PAYMENT".equals(e.type) && e.text != null && e.text.contains(id))
                return "That invoice was already credited to this booking.";
        }
        boolean paid = "paid".equals(inv.getStatus());
        Long cents = paid ? inv.getAmountPaid() : inv.getAmountDue();
        double amount = (cents == null ? 0 : cents) / 100.0;
        if (paid) {
            String applied = applyPayment(bookingId, amount, "Stripe invoice " + id, by);
            inv.update(InvoiceUpdateParams.builder().putMetadata("bookingId", bookingId).build());
            return String.format("Invoice was already paid. Credited $%.2f. ", amount) + applied;
        }
        inv.update(InvoiceUpdateParams.builder().putMetadata("bookingId", bookingId).build());
        log(bookingId, "INVOICE", by, "Linked existing Stripe invoice " + id + String.format(" ($%.2f). Credited when paid.", amount));
        return String.format("Linked. When the $%.2f invoice is paid, it is credited to this booking automatically.", amount);
    }

    // ------------------------------------------------------------ phone

    private static String normalizePhone(String raw) {
        if (raw == null) throw new IllegalArgumentException("Enter a phone number");
        String t = raw.trim();
        boolean plus = t.startsWith("+");
        String digits = t.replaceAll("\\D", "");
        if (!plus && digits.length() == 10) return "+1" + digits;
        if (!plus && digits.length() == 11 && digits.startsWith("1")) return "+" + digits;
        if (plus && digits.length() >= 8 && digits.length() <= 15) return "+" + digits;
        throw new IllegalArgumentException("That does not look like a valid phone number");
    }

    /** Changes the renter's phone on their profile (same update you used before) and logs old and new. */
    public String updatePhone(String bookingId, String rawPhone, String adminId, String auth, String role) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new IllegalStateException("Booking not found"));
        String phone = normalizePhone(rawPhone);
        String old = safe(() -> userClient.getUserPhone(b.getUserId()));
        HttpHeaders h = new HttpHeaders();
        h.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        if (auth != null) h.set("Authorization", auth);
        if (adminId != null) h.set("X-User-Id", adminId);
        h.set("X-User-Role", role == null ? "ADMIN" : role);
        rest.exchange(authUrl + "/api/auth/admin/users/" + b.getUserId(), HttpMethod.PUT,
                new HttpEntity<>(Map.of("phone", phone), h), Map.class);
        log(bookingId, "NOTE", adminId == null ? "ADMIN" : adminId,
                "Phone changed from " + (old == null || old.isBlank() ? "none" : old) + " to " + phone);
        return phone;
    }

    /** Stripe hosted invoice link for the full balance. Falls back to the site pay page if Stripe fails. */
    private String payLinkFor(Booking b) {
        return payLinkFor(b, balance(b));
    }

    private static boolean isWeekly(Booking b) {
        return "WEEKLY".equals(String.valueOf(b.getRentalType()));
    }

    /** Extra sentence for texts to weekly renters: the pay-week page lets them choose the amount. */
    private static String amountNote(Booking b) {
        return isWeekly(b) ? " You choose the amount (minimum $100)." : "";
    }

    /** PAY_AMOUNT_LINK: a pay link for this amount (never more than the balance). Reuses an open invoice of exactly this
     *  amount; any other unpaid open invoice for the booking is voided so only one link can be paid at a time. */
    private String payLinkFor(Booking b, double amount) {
        String fallback = "https://drivemcr.com/pay-extension/" + b.getId();
        try {
            long cents = Math.round(Math.min(amount, balance(b)) * 100.0);
            if (cents <= 0) return fallback;
            if (isWeekly(b)) return "https://drivemcr.com/pay-week/" + b.getId();   // PAY_WEEK_LINK
            String customerId = customerFor(b);
            for (Invoice inv : Invoice.list(com.stripe.param.InvoiceListParams.builder()
                    .setCustomer(customerId).setStatus(com.stripe.param.InvoiceListParams.Status.OPEN)
                    .setLimit(20L).build()).getData()) {
                if (inv.getMetadata() != null && b.getId().equals(inv.getMetadata().get("bookingId"))
                        && inv.getAmountDue() != null && inv.getAmountDue() == cents
                        && inv.getHostedInvoiceUrl() != null) {
                    return inv.getHostedInvoiceUrl();
                }
            }
            for (Invoice stale : Invoice.list(com.stripe.param.InvoiceListParams.builder()
                    .setCustomer(customerId).setStatus(com.stripe.param.InvoiceListParams.Status.OPEN)
                    .setLimit(20L).build()).getData()) {
                try {
                    if (stale.getMetadata() != null && b.getId().equals(stale.getMetadata().get("bookingId"))
                            && (stale.getAmountPaid() == null || stale.getAmountPaid() == 0L)) {
                        stale.voidInvoice();
                    }
                } catch (Exception ve) {
                    System.err.println("[Collections] could not void an old invoice: " + ve.getMessage());
                }
            }
            Invoice invoice = Invoice.create(InvoiceCreateParams.builder()
                    .setCustomer(customerId)
                    .setCollectionMethod(InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
                    .setDaysUntilDue(7L)
                    .putMetadata("bookingId", b.getId())
                    .setDescription("MCR Car Rental - Booking #" + shortId(b))
                    .build());
            InvoiceItem.create(InvoiceItemCreateParams.builder()
                    .setCustomer(customerId).setInvoice(invoice.getId())
                    .setAmount(cents).setCurrency("usd")
                    .setDescription("MCR Car Rental - Booking #" + shortId(b) + " balance")
                    .build());
            invoice = invoice.finalizeInvoice();
            return invoice.getHostedInvoiceUrl() == null ? fallback : invoice.getHostedInvoiceUrl();
        } catch (Exception e) {
            System.err.println("[Collections] pay link failed, using site link: " + e.getMessage());
            return fallback;
        }
    }
}
