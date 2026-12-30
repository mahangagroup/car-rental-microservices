package com.mcr.rental.booking.controller;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Balance;
import com.stripe.model.PaymentIntent;
import java.util.Optional;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.service.BookingEmailService;
import com.stripe.param.PaymentIntentSearchParams;
import com.stripe.model.PaymentIntentSearchResult;
import com.stripe.model.Transfer;
import com.stripe.model.BalanceTransaction;
import com.stripe.model.BalanceTransactionCollection;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.TransferCreateParams;
import com.stripe.param.BalanceTransactionListParams;
import org.springframework.beans.factory.annotation.Value;
import com.mcr.rental.booking.service.SmsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    @Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${stripe.connect-account-id:}")
    private String connectAccountId;

    @org.springframework.beans.factory.annotation.Autowired
    private BookingRepository bookingRepo;
    @org.springframework.beans.factory.annotation.Autowired
    private SmsService smsService;

    @org.springframework.beans.factory.annotation.Autowired
    private UserClient userClient;

    @org.springframework.beans.factory.annotation.Autowired
    private VehicleClient vehicleClient;

    @org.springframework.beans.factory.annotation.Autowired
    private BookingEmailService emailService;

    @PostConstruct
    public void init() {
        Stripe.apiKey = stripeSecretKey;
    }


    /**
     * POST /api/payments/create-deposit-hold
     * Creates a Stripe PaymentIntent with capture_method=manual for the security deposit.
     * This authorizes (holds) the amount without charging — released after vehicle return.
     */
    /**
     * POST /api/payments/send-deposit-request/{bookingId}
     * Creates a Stripe Invoice for the deposit amount and emails the customer a payment link.
     */
    /**
     * POST /api/payments/refund-rental/{bookingId}
     * Refunds a rental payment via Stripe and records it on the booking.
     */
    @PostMapping("/refund-rental/{bookingId}")
    public ResponseEntity<?> refundRentalPayment(
            @PathVariable("bookingId") String bookingId,
            @RequestBody Map<String, Object> body) {
        try {
            Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
            if (opt.isEmpty()) return ResponseEntity.notFound().build();
            com.mcr.rental.booking.model.Booking b = opt.get();

            double refundAmount = Double.parseDouble(body.getOrDefault("amount", "0").toString());
            String note = body.getOrDefault("note", "Rental refund").toString();

            if (refundAmount <= 0)
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid refund amount"));

            String stripeCustomerId = b.getStripeCustomerId();
            if (stripeCustomerId == null || stripeCustomerId.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "No Stripe customer on file for this booking"));

            // If invoice ID provided, refund via invoice charge
            String invoiceId = body.containsKey("invoiceId") ? body.get("invoiceId").toString().trim() : null;
            com.stripe.model.Refund refund;

            if (invoiceId != null && !invoiceId.isBlank()) {
                String paymentIntentId;
                if (invoiceId.startsWith("pi_")) {
                    // Direct PaymentIntent ID
                    paymentIntentId = invoiceId;
                } else {
                    // Invoice ID — retrieve and get PaymentIntent
                    com.stripe.model.Invoice invoice = com.stripe.model.Invoice.retrieve(invoiceId);
                    paymentIntentId = invoice.getPaymentIntent();
                    if (paymentIntentId == null || paymentIntentId.isBlank())
                        return ResponseEntity.badRequest().body(Map.of("error", "Invoice has no payment attached"));
                }
                refund = com.stripe.model.Refund.create(
                    com.stripe.param.RefundCreateParams.builder()
                        .setPaymentIntent(paymentIntentId)
                        .setAmount(Math.round(refundAmount * 100.0))
                        .setReason(com.stripe.param.RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                        .build());
            } else {
                // Find most recent successful PaymentIntent for this customer
                com.stripe.model.PaymentIntentCollection intents = com.stripe.model.PaymentIntent.list(
                    com.stripe.param.PaymentIntentListParams.builder()
                        .setCustomer(stripeCustomerId)
                        .setLimit(10L)
                        .build());
                com.stripe.model.PaymentIntent refundIntent = intents.getData().stream()
                    .filter(pi -> "succeeded".equals(pi.getStatus()))
                    .findFirst().orElse(null);
                if (refundIntent == null)
                    return ResponseEntity.badRequest().body(Map.of("error", "No successful payment found to refund"));
                refund = com.stripe.model.Refund.create(
                    com.stripe.param.RefundCreateParams.builder()
                        .setPaymentIntent(refundIntent.getId())
                        .setAmount(Math.round(refundAmount * 100.0))
                        .setReason(com.stripe.param.RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                        .build());
            }

            // Update booking
            double newPaid = Math.max(0, b.getRentalCardPaid() - refundAmount);
            b.setRentalCardPaid(newPaid);
            bookingRepo.save(b);

            // Email + SMS customer
            try {
                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                String userPhone = userClient.getUserPhone(b.getUserId());
                String shortId   = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
                String displayName = userName != null ? userName.split(" ")[0] : "there";
                if (userEmail != null) {
                    emailService.sendRawEmail(userEmail,
                        "Refund Processed — MCR Booking #" + shortId,
                        "<div style='font-family:Arial;padding:20px;max-width:600px;'>"
                        + "<div style='background:#1565C0;padding:20px;text-align:center;'><h1 style='color:white;margin:0;'>MCR Car Rental</h1></div>"
                        + "<div style='padding:24px;'>"
                        + "<h2 style='color:#2e7d32;'>Refund Processed</h2>"
                        + "<p>Hi " + displayName + ", a refund of <strong>$" + String.format("%.2f", refundAmount) + "</strong> has been processed to your original payment method.</p>"
                        + "<p>Reason: " + note + "</p>"
                        + "<p>Please allow 5-10 business days for the refund to appear.</p>"
                        + "</div></div>");
                }
                if (userPhone != null && !userPhone.isBlank()) {
                    smsService.send(userPhone, "MCR Car Rental: A refund of $"
                        + String.format("%.2f", refundAmount)
                        + " has been processed to your original payment method. Please allow 5-10 business days. Questions? (469) 215-5413");
                }
            } catch (Exception emailEx) {
                System.err.println("[PaymentController] Refund notification failed: " + emailEx.getMessage());
            }

            return ResponseEntity.ok(Map.of(
                "status", "refunded",
                "refundId", refund.getId(),
                "amount", refundAmount
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/payments/pay-deposit
     * Creates a PaymentIntent for the security deposit
     */
    @PostMapping("/pay-deposit")
    public ResponseEntity<?> payDeposit(@RequestBody Map<String, Object> body) {
        try {
            String bookingId = body.getOrDefault("bookingId", "").toString();
            Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
            if (opt.isEmpty()) return ResponseEntity.notFound().build();
            com.mcr.rental.booking.model.Booking b = opt.get();

            double amount = b.getDepositAmount() > 0 ? b.getDepositAmount() : 100.0;

            com.stripe.param.PaymentIntentCreateParams params = com.stripe.param.PaymentIntentCreateParams.builder()
                .setAmount(Math.round(amount * 100.0))
                .setCurrency("usd")
                .setAutomaticPaymentMethods(com.stripe.param.PaymentIntentCreateParams.AutomaticPaymentMethods.builder().setEnabled(true).build())
                .putMetadata("bookingId", bookingId)
                .putMetadata("type", "SECURITY_DEPOSIT")
                .build();

            com.stripe.model.PaymentIntent intent = com.stripe.model.PaymentIntent.create(params);

            b.setDepositPaymentIntentId(intent.getId());
            bookingRepo.save(b);

            return ResponseEntity.ok(Map.of(
                "clientSecret", intent.getClientSecret(),
                "amount", amount
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/send-deposit-request/{bookingId}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> sendDepositRequest(@PathVariable("bookingId") String bookingId) {
        try {
            Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
            if (opt.isEmpty()) return ResponseEntity.notFound().build();
            com.mcr.rental.booking.model.Booking b = opt.get();

            double depositAmount = b.getDepositAmount();
            if (depositAmount <= 0) depositAmount = 100.0;

            // Get or create Stripe customer
            String stripeCustomerId = b.getStripeCustomerId();
            if (stripeCustomerId == null || stripeCustomerId.isBlank()) {
                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                com.stripe.model.Customer customer = com.stripe.model.Customer.create(
                    com.stripe.param.CustomerCreateParams.builder()
                        .setEmail(userEmail)
                        .setName(userName)
                        .putMetadata("userId", b.getUserId())
                        .build());
                stripeCustomerId = customer.getId();
                b.setStripeCustomerId(stripeCustomerId);
                bookingRepo.save(b);
            }

            String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();

            // Create invoice first, then attach item to it
            com.stripe.model.Invoice invoice = com.stripe.model.Invoice.create(
                com.stripe.param.InvoiceCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setCollectionMethod(com.stripe.param.InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
                    .setDaysUntilDue(0L)
                    .putMetadata("bookingId", bookingId)
                    .putMetadata("type", "SECURITY_DEPOSIT")
                    .build());

            // Attach invoice item to the invoice
            com.stripe.model.InvoiceItem.create(
                com.stripe.param.InvoiceItemCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setInvoice(invoice.getId())
                    .setAmount(Math.round(depositAmount * 100.0))
                    .setCurrency("usd")
                    .setDescription("Security Deposit — MCR Car Rental Booking #" + shortId)
                    .build());

            // Finalize invoice
            invoice = invoice.finalizeInvoice();

            String invoiceUrl = invoice.getHostedInvoiceUrl();

            // Email customer
            String userEmail   = userClient.getUserEmail(b.getUserId());
            String userName    = userClient.getUserName(b.getUserId());
            String displayName = userName != null ? userName.split(" ")[0] : "there";
            emailService.sendRawEmail(userEmail,
                "Security Deposit Required — MCR Booking #" + shortId,
                "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#1565C0;margin-top:0;'>Security Deposit Required</h2>" +
                "<p>Hi " + displayName + ",</p>" +
                "<p>Please pay your refundable security deposit of <strong>$" + String.format("%.2f", depositAmount) + "</strong> to confirm your booking.</p>" +
                "<div style='background:white;border-radius:8px;padding:16px;margin:16px 0;border:1px solid #e0e0e0;'>" +
                "<p style='margin:0;'><strong>Booking:</strong> #" + shortId + "</p>" +
                "<p style='margin:8px 0 0;'><strong>Deposit Amount:</strong> $" + String.format("%.2f", depositAmount) + " (fully refundable)</p>" +
                "</div>" +
                "<div style='text-align:center;margin:24px 0;'>" +
                "<a href='" + invoiceUrl + "' style='background:#1565C0;color:white;padding:14px 32px;text-decoration:none;border-radius:8px;font-weight:bold;font-size:15px;display:inline-block;'>Pay Deposit Now →</a>" +
                "</div>" +
                "<p style='color:#666;font-size:13px;'>The deposit is fully refundable after vehicle return in good condition.</p>" +
                "</div></div>");

            // Send SMS to customer with deposit payment link
            try {
                String customerPhone = userClient.getUserPhone(b.getUserId());
                if (customerPhone != null && !customerPhone.isBlank()) {
                    String firstName = userName != null ? userName.split(" ")[0] : "there";
                    smsService.send(customerPhone,
                        "Hi " + firstName + ", MCR Car Rental here. Your refundable security deposit of $"
                        + String.format("%.2f", depositAmount)
                        + " is required to confirm your booking. Pay here: " + invoiceUrl);
                    System.out.println("[PaymentController] Deposit SMS sent to " + customerPhone);
                }
            } catch (Exception smsEx) {
                System.err.println("[PaymentController] Deposit SMS failed: " + smsEx.getMessage());
            }

            System.out.println("[PaymentController] Deposit request sent for booking " + bookingId);
            return ResponseEntity.ok(Map.of("status", "sent", "invoiceUrl", invoiceUrl, "amount", depositAmount));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/create-deposit-hold")
    public ResponseEntity<?> createDepositHold(@RequestBody Map<String, Object> body) {
        try {
            double depositAmount = Double.parseDouble(body.getOrDefault("amount", "100").toString());
            String bookingId     = body.getOrDefault("bookingId", "").toString();

            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(Math.round(depositAmount * 100.0))
                .setCurrency("usd")
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.MANUAL)
                .putMetadata("bookingId", bookingId)
                .putMetadata("type", "SECURITY_DEPOSIT")
                .setAutomaticPaymentMethods(
                    PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                        .setEnabled(true)
                        .build()
                )
                .build();

            PaymentIntent intent = PaymentIntent.create(params);

            return ResponseEntity.ok(Map.of(
                "clientSecret",    intent.getClientSecret(),
                "paymentIntentId", intent.getId(),
                "depositAmount",   depositAmount,
                "type",            "SECURITY_DEPOSIT"
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
    // ── POST /api/payments/create-intent ─────────────────────────────────────
    // Creates a Stripe PaymentIntent — supports card, Apple Pay, Google Pay.
    // Pass cashAmount if guest is paying part in cash (reduces card charge).
    // ─────────────────────────────────────────────────────────────────────────
    @PostMapping("/create-intent")
    public ResponseEntity<?> createPaymentIntent(@RequestBody Map<String, Object> body) {
        try {
            double totalAmount = Double.parseDouble(body.get("amount").toString());
            double cashAmount  = body.containsKey("cashAmount")
                ? Double.parseDouble(body.get("cashAmount").toString()) : 0.0;
            String currency    = body.getOrDefault("currency", "usd").toString();
            String bookingId   = body.getOrDefault("bookingId", "").toString();

            // Card charge = total - cash portion
            double cardAmount = totalAmount - cashAmount;
            if (cardAmount < 0.50) {
                // Stripe minimum is $0.50 — if card portion is less, don't create intent
                return ResponseEntity.ok(Map.of(
                    "status",      "CASH_ONLY",
                    "message",     "Full amount covered by cash payment",
                    "cashAmount",  cashAmount,
                    "cardAmount",  0.0
                ));
            }

            PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount(Math.round(cardAmount * 100.0)) // Stripe uses cents
                .setCurrency(currency)
                .putMetadata("bookingId",  bookingId)
                .putMetadata("totalAmount", String.valueOf(totalAmount))
                .putMetadata("cashAmount",  String.valueOf(cashAmount))
                .putMetadata("cardAmount",  String.valueOf(cardAmount))
                // AutomaticPaymentMethods enables card, Apple Pay, Google Pay automatically
                .setAutomaticPaymentMethods(
                    PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                        .setEnabled(true)
                        .build()
                );

            PaymentIntent intent = PaymentIntent.create(builder.build());

            return ResponseEntity.ok(Map.of(
                "clientSecret",    intent.getClientSecret(),
                "paymentIntentId", intent.getId(),
                "totalAmount",     totalAmount,
                "cashAmount",      cashAmount,
                "cardAmount",      cardAmount,
                "currency",        currency,
                "message",         cashAmount > 0
                    ? String.format("Pay $%.2f by card/Apple Pay. Cash portion ($%.2f) pending admin approval.", cardAmount, cashAmount)
                    : String.format("Pay $%.2f by card, Apple Pay, or Google Pay.", cardAmount)
            ));
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST /api/payments/payout ─────────────────────────────────────────────
    @PostMapping("/payout")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('DELEGATE_FINANCIAL')")
    public ResponseEntity<?> createPayout(@RequestBody Map<String, Object> body) {
        if (connectAccountId == null || connectAccountId.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Stripe Connect account ID not configured."
            ));
        }
        try {
            double amount   = Double.parseDouble(body.get("amount").toString());
            String currency = body.getOrDefault("currency", "usd").toString();
            String note     = body.getOrDefault("note", "Manual payout").toString();

            TransferCreateParams params = TransferCreateParams.builder()
                .setAmount(Math.round(amount * 100.0))
                .setCurrency(currency)
                .setDestination(connectAccountId)
                .putMetadata("note", note)
                .build();

            Transfer transfer = Transfer.create(params);

            return ResponseEntity.ok(Map.of(
                "transferId",  transfer.getId(),
                "amount",      amount,
                "currency",    currency,
                "status",      "created",
                "destination", transfer.getDestination(),
                "created",     transfer.getCreated()
            ));
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── GET /api/payments/history ─────────────────────────────────────────────
    @GetMapping("/history")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('DELEGATE_FINANCIAL')")
    public ResponseEntity<?> getPaymentHistory() {
        try {
            BalanceTransactionListParams params = BalanceTransactionListParams.builder()
                .setLimit(50L).build();
            BalanceTransactionCollection transactions = BalanceTransaction.list(params);

            List<Map<String, Object>> results = new ArrayList<>();
            for (BalanceTransaction tx : transactions.getData()) {
                results.add(Map.of(
                    "id",          tx.getId(),
                    "amount",      tx.getAmount() / 100.0,
                    "currency",    tx.getCurrency(),
                    "type",        tx.getType(),
                    "status",      tx.getStatus(),
                    "created",     tx.getCreated(),
                    "description", tx.getDescription() != null ? tx.getDescription() : ""
                ));
            }
            return ResponseEntity.ok(results);
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── GET /api/payments/balance ─────────────────────────────────────────────
    @GetMapping("/balance")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('DELEGATE_FINANCIAL')")
    public ResponseEntity<?> getBalance() {
        try {
            Balance balance = Balance.retrieve();

            List<Map<String, Object>> available = new ArrayList<>();
            balance.getAvailable().forEach(fund -> available.add(Map.of(
                "amount",   fund.getAmount() / 100.0,
                "currency", fund.getCurrency()
            )));

            List<Map<String, Object>> pending = new ArrayList<>();
            balance.getPending().forEach(fund -> pending.add(Map.of(
                "amount",   fund.getAmount() / 100.0,
                "currency", fund.getCurrency()
            )));

            return ResponseEntity.ok(Map.of("available", available, "pending", pending));
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/refund-deposit
     * Releases/cancels the security deposit hold for a booking.
     * Since deposits use capture_method=manual, cancelling the PaymentIntent releases the hold.
     */
    @PostMapping("/deposit-refund/{id}")
    public ResponseEntity<?> refundDeposit(@PathVariable("id") String id,
                                            @RequestHeader(value = "X-User-Role", required = false) String role,
                                            @RequestBody(required = false) Map<String, Object> body) {
        double partialAmount = 0;
        if (body != null && body.containsKey("amount")) {
            try { partialAmount = Double.parseDouble(body.get("amount").toString()); } catch (Exception ignored) {}
        }
        final double refundAmount = partialAmount;
        String r = role != null ? role : "";
        if (!r.equals("ADMIN") && !r.equals("DELEGATE_FINANCIAL"))
            return ResponseEntity.status(403).body(Map.of("error", "Admin or financial delegate required"));

        try {
            // First try stored depositPaymentIntentId on booking
            Optional<Booking> bookingOpt2 = bookingRepo.findById(id);
            if (bookingOpt2.isEmpty())
                return ResponseEntity.notFound().build();

            String storedIntentId = bookingOpt2.get().getDepositPaymentIntentId();

            PaymentIntent depositIntent;
            if (storedIntentId != null && !storedIntentId.isBlank()) {
                depositIntent = PaymentIntent.retrieve(storedIntentId);
            } else {
                // Fallback: search Stripe by metadata
                PaymentIntentSearchParams searchParams = PaymentIntentSearchParams.builder()
                    .setQuery("metadata[\'bookingId\']:\'" + id + "\' AND metadata[\'type\']:\'SECURITY_DEPOSIT\'")
                    .build();
                PaymentIntentSearchResult results = PaymentIntent.search(searchParams);
                if (results.getData().isEmpty())
                    return ResponseEntity.status(404).body(Map.of("error",
                        "No deposit PaymentIntent found for this booking. Deposit may not have been collected via card."));
                depositIntent = results.getData().get(0);
            }
            String intentStatus = depositIntent.getStatus();
            String action;

            if ("requires_capture".equals(intentStatus)) {
                if (refundAmount > 0) {
                    // Capture partial amount then cancel remainder
                    depositIntent.capture(
                        com.stripe.param.PaymentIntentCaptureParams.builder()
                            .setAmountToCapture(Math.round(refundAmount * 100.0))
                            .build()
                    );
                    action = "partial_captured";
                } else {
                    depositIntent.cancel();
                    action = "released";
                }
            } else if ("succeeded".equals(intentStatus)) {
                com.stripe.param.RefundCreateParams.Builder refundBuilder =
                    com.stripe.param.RefundCreateParams.builder()
                        .setPaymentIntent(depositIntent.getId());
                if (refundAmount > 0) {
                    // Partial refund — convert to cents
                    refundBuilder.setAmount(Math.round(refundAmount * 100.0));
                }
                com.stripe.model.Refund.create(refundBuilder.build());
                action = refundAmount > 0 ? "partial_refund" : "refunded";
            } else {
                return ResponseEntity.ok(Map.of(
                    "status", "no_action",
                    "intentStatus", intentStatus,
                    "message", "Deposit intent status is " + intentStatus + " — no action taken"
                ));
            }

            // Send deposit released + review request email
            try {
                Optional<Booking> bookingOpt = bookingRepo.findById(id);
                if (bookingOpt.isPresent()) {
                    Booking booking = bookingOpt.get();
                    String userEmail   = userClient.getUserEmail(booking.getUserId());
                    String userName    = userClient.getUserName(booking.getUserId());
                    VehicleDto vehicle = vehicleClient.getVehicleById(booking.getVehicleId());
                    String vehicleName = vehicle != null
                        ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                        : "your vehicle";
                    double depositAmt  = depositIntent.getAmount() / 100.0;
                    if (userEmail != null && !userEmail.isBlank()) {
                        emailService.sendDepositRefundedWithReview(
                            userEmail, userName, id, vehicleName,
                            booking.getVehicleId(), depositAmt);
                    }
                }
            } catch (Exception emailEx) {
                System.err.println("Deposit refund email failed: " + emailEx.getMessage());
            }

            return ResponseEntity.ok(Map.of(
                "status", action,
                "paymentIntentId", depositIntent.getId(),
                "amount", depositIntent.getAmount() / 100.0,
                "bookingId", id
            ));

        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }


    /**
     * POST /api/payments/record-cash
     * Records a cash payment for deposit or rental fee.
     * If both are collected, booking is auto-confirmed.
     */
    @PostMapping("/record-cash")
    public ResponseEntity<?> recordCash(@RequestBody Map<String, Object> body) {
        try {
            String bookingId = body.get("bookingId").toString();
            String type      = body.get("type").toString(); // "deposit" or "rental"
            double amount    = Double.parseDouble(body.get("amount").toString());

            Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
            if (opt.isEmpty()) return ResponseEntity.notFound().build();
            com.mcr.rental.booking.model.Booking b = opt.get();

            if ("deposit".equals(type)) {
                b.setDepositCashPaid(amount);
                b.setDepositCollected(true);
            } else if ("rental".equals(type)) {
                b.setRentalCashPaid(amount);
                b.setRentalFeeCollected(true);
            }

            // Auto-confirm if both deposit and rental are collected
            if (b.isDepositCollected() && b.isRentalFeeCollected()) {
                b.setStatus("CONFIRMED");
            }

            bookingRepo.save(b);
            return ResponseEntity.ok(Map.of(
                "status", b.getStatus(),
                "depositCollected", b.isDepositCollected(),
                "rentalFeeCollected", b.isRentalFeeCollected()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }


    // ── POST /api/payments/create-extension-intent ───────────────────────
    @PostMapping("/create-extension-intent")
    public ResponseEntity<?> createExtensionIntent(@RequestBody Map<String,Object> body) {
        String bookingId = body.getOrDefault("bookingId","").toString();
        Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        com.mcr.rental.booking.model.Booking b = opt.get();
        if (!"PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()))
            return ResponseEntity.badRequest().body(Map.of("error","No pending extension for this booking"));
        try {
            long amountCents = Math.round(b.getPendingExtensionTotal() * 100);
            // SAVE_CARD_FOR_LATER: attach a Stripe customer so the card can be kept for future extensions
            String extCustomerId = b.getStripeCustomerId();
            if (extCustomerId == null || extCustomerId.isBlank()) {
                try {
                    com.stripe.model.Customer extCust = com.stripe.model.Customer.create(
                        com.stripe.param.CustomerCreateParams.builder()
                            .setEmail(userClient.getUserEmail(b.getUserId()))
                            .setName(userClient.getUserName(b.getUserId()))
                            .putMetadata("userId", b.getUserId())
                            .build());
                    extCustomerId = extCust.getId();
                    b.setStripeCustomerId(extCustomerId);
                    bookingRepo.save(b);
                } catch (Exception ce) {
                    System.err.println("[ExtensionIntent] Could not create Stripe customer: " + ce.getMessage());
                    extCustomerId = null;
                }
            }
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amountCents)
                .setCurrency("usd")
                .setCustomer(extCustomerId)
                .setSetupFutureUsage(extCustomerId != null ? PaymentIntentCreateParams.SetupFutureUsage.OFF_SESSION : null)
                .putMetadata("bookingId", bookingId)
                .putMetadata("type", "extension")
                .setAutomaticPaymentMethods(
                    PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                        .setEnabled(true).build())
                .build();
            PaymentIntent intent = PaymentIntent.create(params);
            return ResponseEntity.ok(Map.of(
                "clientSecret", intent.getClientSecret(),
                "amount", b.getPendingExtensionTotal(),
                "bookingId", bookingId));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST /api/payments/confirm-extension ─────────────────────────────
    // Called after successful Stripe payment OR cash/deposit payment
    @PostMapping("/confirm-extension")
    public ResponseEntity<?> confirmExtension(@RequestBody Map<String,Object> body) {
        String bookingId  = body.getOrDefault("bookingId","").toString();
        String method     = body.getOrDefault("method","CARD").toString(); // CARD, CASH, DEPOSIT
        Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        com.mcr.rental.booking.model.Booking b = opt.get();
        if (!"PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()) &&
            !"PENDING_CASH".equals(b.getExtensionPaymentStatus()))
            return ResponseEntity.badRequest().body(Map.of("error","No pending extension"));

        try {
            // Cash requires admin confirmation — just mark as pending cash
            if ("CASH".equals(method) && !"ADMIN_CONFIRM".equals(body.getOrDefault("source","").toString())) {
                b.setExtensionPaymentStatus("PENDING_CASH");
                bookingRepo.save(b);
                return ResponseEntity.ok(Map.of("status","pending_cash",
                    "message","Cash payment registered. MCR will confirm once collected."));
            }

            java.time.Instant newEnd = java.time.Instant.parse(b.getPendingExtensionEndDate());
            java.time.Instant currentEnd = b.getEndDate();
            int addDays = (int) java.time.Duration.between(currentEnd, newEnd).toDays();

            // Update booking dates and financials
            com.mcr.rental.booking.model.BookingExtension ext =
                new com.mcr.rental.booking.model.BookingExtension(
                    currentEnd, newEnd, addDays,
                    b.getPendingExtensionCost(), b.getPendingExtensionTax(),
                    b.getPendingExtensionTotal(), "CUSTOMER", (String)null);
            ext.setPaymentMethod(method);
            b.getExtensions().add(ext);
            b.setEndDate(newEnd);
            b.setRentalDays(b.getRentalDays() + addDays);
            b.setTotalPrice(b.getTotalPrice() + b.getPendingExtensionCost());
            b.setTaxAmount(b.getTaxAmount() + b.getPendingExtensionTax());
            b.setGrandTotal(b.getGrandTotal() + b.getPendingExtensionTotal());

            // Handle deposit deduction
            if ("DEPOSIT".equals(method)) {
                double newDeposit = b.getDepositAmount() - b.getPendingExtensionTotal();
                b.setDepositAmount(Math.max(0, newDeposit));
            }

            // Save costs before clearing
            double confirmedCost  = b.getPendingExtensionCost();
            double confirmedTax   = b.getPendingExtensionTax();
            double confirmedTotal = b.getPendingExtensionTotal();
            java.time.Instant confirmedEnd = newEnd;

            // Clear pending extension
            b.setExtensionPaymentStatus("PAID_" + method);
            // Reset trip ending notification flags so reminders fire for new end date
            b.setTripEndingNotificationSent(false);
            b.setTripEnding4HrSent(false);
            b.setTripEnding1HrSent(false);
            b.setExtensionAmountDue(0);
            b.setPendingExtensionEndDate(null);
            b.setPendingExtensionCost(0);
            b.setPendingExtensionTax(0);
            b.setPendingExtensionTotal(0);
            bookingRepo.save(b);

            // Send updated contract email with correct values
            try {
                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                String userPhone = userClient.getUserPhone(b.getUserId());
                com.mcr.rental.booking.client.VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
                int    vehicleYear = vehicle != null ? vehicle.getYear() : 0;
                emailService.sendBookingExtended(
                    userEmail, b.getId(), vehicleName, confirmedEnd, confirmedTotal,
                    userName, userPhone,
                    vehicle != null ? vehicle.getMake()  : "",
                    vehicle != null ? vehicle.getModel() : "",
                    vehicleYear, b);
            } catch (Exception e) {
                System.err.println("[ExtensionConfirm] Email error: " + e.getMessage());
            }

            return ResponseEntity.ok(Map.of("status","confirmed","method",method));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST /api/payments/cancel-extension ──────────────────────────────
    @PostMapping("/cancel-extension")
    public ResponseEntity<?> cancelExtension(@RequestBody Map<String,Object> body) {
        String bookingId = body.getOrDefault("bookingId","").toString();
        Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        com.mcr.rental.booking.model.Booking b = opt.get();
        b.setExtensionPaymentStatus(null);
        b.setExtensionAmountDue(0);
        b.setPendingExtensionEndDate(null);
        b.setPendingExtensionCost(0); b.setPendingExtensionTax(0); b.setPendingExtensionTotal(0);
        bookingRepo.save(b);
        return ResponseEntity.ok(Map.of("status","cancelled"));
    }


    // ── POST /api/admin/payments/confirm-extension-cash ──────────────────
    // Admin confirms cash was collected for extension
    @PostMapping("/admin/confirm-extension-cash")
    public ResponseEntity<?> adminConfirmExtensionCash(@RequestBody Map<String,Object> body) {
        String bookingId = body.getOrDefault("bookingId","").toString();
        Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        com.mcr.rental.booking.model.Booking b = opt.get();
        if (!"PENDING_CASH".equals(b.getExtensionPaymentStatus()))
            return ResponseEntity.badRequest().body(Map.of("error","No pending cash extension"));

        // Delegate to confirm-extension with ADMIN_CONFIRM source
        Map<String,Object> confirmBody = new java.util.HashMap<>();
        confirmBody.put("bookingId", bookingId);
        confirmBody.put("method", "CASH");
        confirmBody.put("source", "ADMIN_CONFIRM");
        return confirmExtension(confirmBody);
    }


    // ── POST /api/payments/pay-balance ────────────────────────────────────
    @PostMapping("/pay-balance")
    public ResponseEntity<?> payBalance(@RequestBody java.util.Map<String,Object> body) {
        String bookingId = body.getOrDefault("bookingId","").toString();
        Optional<com.mcr.rental.booking.model.Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        com.mcr.rental.booking.model.Booking b = opt.get();
        // Calculate balance due: grandTotal - cashPaid - cardPaid
        double balanceDue = b.getGrandTotal() - b.getRentalCashPaid() - b.getRentalCardPaid();
        if (balanceDue <= 0.01)
            return ResponseEntity.badRequest().body(java.util.Map.of("error","No balance due"));
        try {
            com.stripe.param.PaymentIntentCreateParams params =
                com.stripe.param.PaymentIntentCreateParams.builder()
                    .setAmount(Math.round(balanceDue * 100.0))
                    .setCurrency("usd")
                    .setDescription("Balance payment for booking #" + bookingId.substring(Math.max(0,bookingId.length()-8)).toUpperCase())
                    .putMetadata("bookingId", bookingId)
                    .putMetadata("type", "RENTAL_PAYMENT")
                    .build();
            com.stripe.model.PaymentIntent pi = com.stripe.model.PaymentIntent.create(params);
            return ResponseEntity.ok(java.util.Map.of("clientSecret", pi.getClientSecret()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(java.util.Map.of("error", e.getMessage()));
        }
    }

}