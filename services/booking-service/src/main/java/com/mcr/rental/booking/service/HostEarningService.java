package com.mcr.rental.booking.service;

import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.HostEarning;
import com.mcr.rental.booking.model.HostPayoutAccount;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.HostEarningRepository;
import com.mcr.rental.booking.repo.HostPayoutAccountRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Account;
import com.stripe.model.AccountLink;
import com.stripe.model.Transfer;
import com.stripe.net.RequestOptions;
import com.stripe.param.AccountCreateParams;
import com.stripe.param.AccountLinkCreateParams;
import com.stripe.param.TransferCreateParams;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class HostEarningService {

    private final HostEarningRepository earnings;
    private final HostPayoutAccountRepository accounts;
    private final BookingRepository bookings;
    private final VehicleClient vehicleClient;

    @Value("${stripe.secret-key}")
    private String stripeKey;
    @Value("${host.default-commission:15.0}")
    private double defaultCommission;

    @Value("${host.full-service-commission:30.0}")
    private double fullServiceCommission;
    @Value("${host.stripe-fee-percent:2.9}")
    private double feePercent;
    @Value("${host.stripe-fee-fixed:0.30}")
    private double feeFixed;
    @Value("${host.payout-hold-days:3}")
    private long holdDays;
    @Value("${app.frontend-url:https://drivemcr.com}")
    private String frontendUrl;

    public HostEarningService(HostEarningRepository earnings,
                              HostPayoutAccountRepository accounts,
                              BookingRepository bookings,
                              VehicleClient vehicleClient) {
        this.earnings = earnings;
        this.accounts = accounts;
        this.bookings = bookings;
        this.vehicleClient = vehicleClient;
    }

    @PostConstruct
    void init() {
        if (stripeKey != null && !stripeKey.isBlank()) Stripe.apiKey = stripeKey;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String call(Object o, String method) {
        try {
            Object r = o.getClass().getMethod(method).invoke(o);
            return r == null ? null : r.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private static String vehicleName(Object v) {
        String make = call(v, "getMake"), model = call(v, "getModel"), year = call(v, "getYear");
        String s = ((year == null ? "" : year + " ") + (make == null ? "" : make + " ") + (model == null ? "" : model)).trim();
        if (!s.isEmpty()) return s;
        String n = call(v, "getName");
        return n == null ? "" : n;
    }

    @Scheduled(cron = "0 15 * * * *")
    public void scheduledSync() {
        try {
            sync();
        } catch (Exception e) {
            System.err.println("[HostEarnings] scheduled sync failed: " + e.getMessage());
        }
    }

    /** Creates or refreshes an earning for every booking on a host-owned car. Paid rows are never touched. */
    public synchronized Map<String, Object> sync() {
        Map<String, String[]> hostCars = new HashMap<>();   // vehicleId -> [hostId, name]
        for (var v : vehicleClient.getAllVehicles()) {
            String h = v.getHostId();
            if (h == null || h.isBlank() || "MCR_OWNER".equals(h)) continue;
            hostCars.put(v.getId(), new String[]{h, vehicleName(v)});
        }
        Map<String, Double> rateByHost = new HashMap<>();
        for (HostPayoutAccount a : accounts.findAll()) {
            if (a.commissionRate != null) rateByHost.put(a.hostId, a.commissionRate);
        }
        Instant now = Instant.now();
        int created = 0, updated = 0, voided = 0;
        for (Booking b : bookings.findAll()) {
            String[] car = hostCars.get(b.getVehicleId());
            if (car == null || b.getId() == null) continue;
            String st = b.getStatus();
            boolean live = "CONFIRMED".equals(st) || "COMPLETED".equals(st);
            HostEarning e = earnings.findByBookingId(b.getId()).orElse(null);
            if (e != null && "PAID".equals(e.status)) continue;
            if (!live) {
                if (e != null && !"VOID".equals(e.status)) {
                    e.status = "VOID";
                    earnings.save(e);
                    voided++;
                }
                continue;
            }
            if (b.getEndDate() == null || b.getTotalPrice() <= 0) continue;
            boolean isNew = (e == null);
            if (isNew) {
                e = new HostEarning();
                e.bookingId = b.getId();
            }
            e.hostId = car[0];
            e.vehicleId = b.getVehicleId();
            e.vehicleName = car[1];
            e.gross = round2(b.getTotalPrice());
            if (isNew) e.commissionRate = rateByHost.getOrDefault(e.hostId, defaultCommission);   // existing rows keep their rate
            e.commission = round2(e.gross * e.commissionRate / 100.0);
            if (!e.feeOverridden) {
                boolean card = b.getRentalCardPaid() > 0
                        || (b.getStripeSessionId() != null && !b.getStripeSessionId().isBlank());
                e.stripeFee = card ? round2(e.gross * feePercent / 100.0 + feeFixed) : 0.0;
            }
            e.net = Math.max(0.0, round2(e.gross - e.commission - e.stripeFee));
            e.tripEnd = b.getEndDate();
            e.payableAt = e.tripEnd.plus(Duration.ofDays(holdDays));
            e.status = now.isBefore(e.payableAt) ? "PENDING" : "PAYABLE";
            earnings.save(e);
            if (isNew) created++; else updated++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("created", created);
        out.put("updated", updated);
        out.put("voided", voided);
        return out;
    }

    public List<HostEarning> list(String status, String hostId) {
        List<HostEarning> all;
        if (hostId != null && !hostId.isBlank() && status != null && !status.isBlank()) {
            all = earnings.findByHostIdAndStatus(hostId, status);
        } else if (hostId != null && !hostId.isBlank()) {
            all = earnings.findByHostId(hostId);
        } else if (status != null && !status.isBlank()) {
            all = earnings.findByStatus(status);
        } else {
            all = earnings.findAll();
        }
        all.sort((a, b) -> {
            Instant x = a.tripEnd == null ? Instant.EPOCH : a.tripEnd;
            Instant y = b.tripEnd == null ? Instant.EPOCH : b.tripEnd;
            return y.compareTo(x);
        });
        return all;
    }

    public List<Map<String, Object>> summary() {
        Map<String, Map<String, Object>> byHost = new TreeMap<>();
        for (HostPayoutAccount a : accounts.findAll()) {
            byHost.computeIfAbsent(a.hostId, this::blankRow);
        }
        for (HostEarning e : earnings.findAll()) {
            if ("VOID".equals(e.status) || e.hostId == null) continue;
            Map<String, Object> m = byHost.computeIfAbsent(e.hostId, this::blankRow);
            String key = e.status.toLowerCase();
            m.put(key, round2((Double) m.get(key) + e.net));
            m.put("bookings", (Integer) m.get("bookings") + 1);
        }
        for (Map<String, Object> m : byHost.values()) {
            HostPayoutAccount a = accounts.findByHostId((String) m.get("hostId")).orElse(null);
            m.put("stripeAccountId", a == null ? null : a.stripeAccountId);
            m.put("payoutsEnabled", a != null && a.payoutsEnabled);
            m.put("commissionRate", a != null && a.commissionRate != null ? a.commissionRate : defaultCommission);
            m.put("serviceLevel", a != null && "FULL".equals(a.serviceLevel) ? "FULL" : "STANDARD");
            m.put("serviceRequestStatus", a == null ? null : a.serviceRequestStatus);
        }
        return new ArrayList<>(byHost.values());
    }

    /** A host asks to move to Full service (MCR cleans and preps, MCR keeps the full-service rate). */
    public synchronized void requestFullService(String hostId) {
        HostPayoutAccount a = accounts.findByHostId(hostId).orElseGet(() -> {
            HostPayoutAccount n = new HostPayoutAccount();
            n.hostId = hostId;
            return n;
        });
        if ("FULL".equals(a.serviceLevel)) throw new IllegalStateException("You already have Full service");
        if ("PENDING".equals(a.serviceRequestStatus))
            throw new IllegalStateException("Your request is already waiting for approval");
        a.serviceRequestStatus = "PENDING";
        a.serviceRequestedAt = Instant.now();
        accounts.save(a);
    }

    /** Approve or decline. Approval sets the full-service rate for bookings made from now on. */
    public synchronized void decideFullService(String hostId, boolean approve) {
        HostPayoutAccount a = accounts.findByHostId(hostId)
                .orElseThrow(() -> new IllegalStateException("Host not found"));
        if (!"PENDING".equals(a.serviceRequestStatus))
            throw new IllegalStateException("There is no pending request for this host");
        if (approve) {
            a.serviceLevel = "FULL";
            a.commissionRate = fullServiceCommission;
            a.serviceRequestStatus = "APPROVED";
        } else {
            a.serviceRequestStatus = "DECLINED";
        }
        accounts.save(a);
    }

    /** Back to Standard: the default rate applies to bookings made from now on. */
    public synchronized void endFullService(String hostId) {
        HostPayoutAccount a = accounts.findByHostId(hostId)
                .orElseThrow(() -> new IllegalStateException("Host not found"));
        a.serviceLevel = null;
        a.commissionRate = null;
        a.serviceRequestStatus = null;
        accounts.save(a);
    }

    private Map<String, Object> blankRow(String hostId) {
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("hostId", hostId);
        x.put("pending", 0.0);
        x.put("payable", 0.0);
        x.put("paid", 0.0);
        x.put("bookings", 0);
        return x;
    }

    public void setFee(String earningId, double fee) {
        HostEarning e = earnings.findById(earningId).orElseThrow(() -> new IllegalStateException("Earning not found"));
        if ("PAID".equals(e.status)) throw new IllegalStateException("Already paid");
        e.stripeFee = round2(Math.max(0, fee));
        e.feeOverridden = true;
        e.net = Math.max(0.0, round2(e.gross - e.commission - e.stripeFee));
        earnings.save(e);
    }

    public int markPaid(List<String> ids, String method, String reference) {
        int n = 0;
        for (String id : ids) {
            HostEarning e = earnings.findById(id).orElse(null);
            if (e == null || "PAID".equals(e.status) || "VOID".equals(e.status)) continue;
            e.status = "PAID";
            e.paidAt = Instant.now();
            e.payoutMethod = method == null ? "MANUAL" : method;
            e.payoutRef = reference;
            earnings.save(e);
            n++;
        }
        return n;
    }

    public HostPayoutAccount saveAccount(String hostId, String stripeAccountId, Double rate) {
        HostPayoutAccount a = accounts.findByHostId(hostId).orElseGet(() -> {
            HostPayoutAccount n = new HostPayoutAccount();
            n.hostId = hostId;
            return n;
        });
        if (stripeAccountId != null && !stripeAccountId.isBlank() && !stripeAccountId.equals(a.stripeAccountId)) {
            a.stripeAccountId = stripeAccountId.trim();
            a.payoutsEnabled = false;
        }
        if (rate != null) a.commissionRate = rate;
        return accounts.save(a);
    }

    private void refresh(HostPayoutAccount a) throws StripeException {
        Account acct = Account.retrieve(a.stripeAccountId);
        a.payoutsEnabled = Boolean.TRUE.equals(acct.getPayoutsEnabled());
        accounts.save(a);
    }

    /** Creates the host's Stripe Express account if needed and returns a hosted onboarding link. */
    public String onboardingLink(String hostId, String email) throws StripeException {
        HostPayoutAccount a = accounts.findByHostId(hostId).orElseGet(() -> {
            HostPayoutAccount n = new HostPayoutAccount();
            n.hostId = hostId;
            return n;
        });
        if (a.stripeAccountId == null || a.stripeAccountId.isBlank()) {
            AccountCreateParams.Builder pb = AccountCreateParams.builder()
                    .setType(AccountCreateParams.Type.EXPRESS)
                    .setCountry("US")
                    .setCapabilities(AccountCreateParams.Capabilities.builder()
                            .setTransfers(AccountCreateParams.Capabilities.Transfers.builder().setRequested(true).build())
                            .build());
            if (email != null && !email.isBlank()) pb.setEmail(email.trim());
            Account acct = Account.create(pb.build());
            a.stripeAccountId = acct.getId();
            accounts.save(a);
        }
        AccountLink link = AccountLink.create(AccountLinkCreateParams.builder()
                .setAccount(a.stripeAccountId)
                .setRefreshUrl(frontendUrl + "/host/dashboard")
                .setReturnUrl(frontendUrl + "/host/dashboard")
                .setType(AccountLinkCreateParams.Type.ACCOUNT_ONBOARDING)
                .build());
        return link.getUrl();
    }

    /** Sends everything PAYABLE for this host in one Stripe transfer and marks it PAID. */
    public Map<String, Object> payHost(String hostId) throws StripeException {
        sync();
        HostPayoutAccount a = accounts.findByHostId(hostId).orElse(null);
        if (a == null || a.stripeAccountId == null || a.stripeAccountId.isBlank())
            throw new IllegalStateException("This host has no Stripe account yet. Use Set up payouts first.");
        refresh(a);
        if (!a.payoutsEnabled)
            throw new IllegalStateException("This host has not finished Stripe onboarding yet.");
        List<HostEarning> due = earnings.findByHostIdAndStatus(hostId, "PAYABLE");
        double total = round2(due.stream().mapToDouble(x -> x.net).sum());
        if (due.isEmpty() || total <= 0) throw new IllegalStateException("Nothing is payable for this host yet.");
        String key = "host-payout-" + hostId + "-"
                + due.stream().map(x -> x.id).sorted().collect(Collectors.joining(",")).hashCode();
        Transfer t = Transfer.create(
                TransferCreateParams.builder()
                        .setAmount(Math.round(total * 100.0))
                        .setCurrency("usd")
                        .setDestination(a.stripeAccountId)
                        .putMetadata("hostId", hostId)
                        .putMetadata("bookings", String.valueOf(due.size()))
                        .build(),
                RequestOptions.builder().setIdempotencyKey(key).build());
        Instant now = Instant.now();
        for (HostEarning e : due) {
            e.status = "PAID";
            e.paidAt = now;
            e.payoutMethod = "STRIPE";
            e.payoutRef = t.getId();
            earnings.save(e);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("transferId", t.getId());
        out.put("amount", total);
        out.put("bookings", due.size());
        return out;
    }

    // ---------------------------------------------------------------- host-facing

    /** What a host sees on their own dashboard. VOID rows are hidden. */
    public Map<String, Object> hostSummary(String hostId) {
        Map<String, Object> m = blankRow(hostId);
        List<HostEarning> mine = new ArrayList<>();
        for (HostEarning e : earnings.findByHostId(hostId)) {
            if ("VOID".equals(e.status)) continue;
            mine.add(e);
            String key = e.status.toLowerCase();
            m.put(key, round2((Double) m.get(key) + e.net));
            m.put("bookings", (Integer) m.get("bookings") + 1);
        }
        mine.sort((a, b) -> {
            Instant x = a.tripEnd == null ? Instant.EPOCH : a.tripEnd;
            Instant y = b.tripEnd == null ? Instant.EPOCH : b.tripEnd;
            return y.compareTo(x);
        });
        HostPayoutAccount a = accounts.findByHostId(hostId).orElse(null);
        if (a != null && a.stripeAccountId != null && !a.stripeAccountId.isBlank() && !a.payoutsEnabled) {
            try {
                refresh(a);
            } catch (Exception ignored) {
                // keep the stored value if Stripe is unreachable
            }
        }
        m.put("hasAccount", a != null && a.stripeAccountId != null && !a.stripeAccountId.isBlank());
        m.put("payoutsEnabled", a != null && a.payoutsEnabled);
        m.put("commissionRate", a != null && a.commissionRate != null ? a.commissionRate : defaultCommission);
        m.put("holdDays", holdDays);
        m.put("serviceLevel", a != null && "FULL".equals(a.serviceLevel) ? "FULL" : "STANDARD");
        m.put("serviceRequestStatus", a == null ? null : a.serviceRequestStatus);
        m.put("fullServiceCommission", fullServiceCommission);
        m.put("earnings", mine);
        return m;
    }

    /** Trimmed bookings on this host's cars: no renter details. */
    public List<Map<String, Object>> hostBookings(String hostId) {
        Map<String, String> carName = new HashMap<>();
        for (var v : vehicleClient.getAllVehicles()) {
            if (hostId.equals(v.getHostId())) carName.put(v.getId(), vehicleName(v));
        }
        Map<String, HostEarning> byBooking = new HashMap<>();
        for (HostEarning e : earnings.findByHostId(hostId)) byBooking.put(e.bookingId, e);
        List<Booking> mine = new ArrayList<>();
        for (Booking b : bookings.findAll()) {
            if (carName.containsKey(b.getVehicleId())) mine.add(b);
        }
        mine.sort((x, y) -> {
            Instant a = x.getStartDate() == null ? Instant.EPOCH : x.getStartDate();
            Instant c = y.getStartDate() == null ? Instant.EPOCH : y.getStartDate();
            return c.compareTo(a);
        });
        List<Map<String, Object>> out = new ArrayList<>();
        for (Booking b : mine) {
            HostEarning e = byBooking.get(b.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("vehicleId", b.getVehicleId());
            m.put("vehicleName", carName.get(b.getVehicleId()));
            m.put("startDate", b.getStartDate());
            m.put("endDate", b.getEndDate());
            m.put("grandTotal", b.getGrandTotal());
            m.put("status", b.getStatus());
            m.put("hostNet", (e == null || "VOID".equals(e.status)) ? null : e.net);
            out.add(m);
        }
        return out;
    }
}
