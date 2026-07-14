package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.AdditionalCharge;
import com.mcr.rental.booking.repo.AdditionalChargeRepository;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.*;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stripe")
public class StripeWebhookController {

    private final AdditionalChargeRepository chargeRepo;
    private final BookingRepository bookingRepo;
    private final BookingEmailService emailService;
    private final com.mcr.rental.booking.service.NotificationService notificationService;

    @Value("${stripe.webhook.secret:}")
    private String webhookSecret;

    public StripeWebhookController(AdditionalChargeRepository chargeRepo,
                                    BookingRepository bookingRepo,
                                    BookingEmailService emailService,
                                    com.mcr.rental.booking.service.NotificationService notificationService) {
        this.chargeRepo          = chargeRepo;
        this.bookingRepo         = bookingRepo;
        this.emailService        = emailService;
        this.notificationService = notificationService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<?> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String sigHeader) {

        if (webhookSecret == null || webhookSecret.isBlank()) {
            System.out.println("[StripeWebhook] No webhook secret — skipping");
            return ResponseEntity.ok(Map.of("received", true));
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader != null ? sigHeader : "", webhookSecret);
        } catch (SignatureVerificationException e) {
            return ResponseEntity.badRequest().body("Invalid signature");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Invalid payload: " + e.getMessage());
        }

        System.out.println("[StripeWebhook] Received event: " + event.getType() + " id=" + event.getId());

        // ── checkout.session.completed (Payment Link payment) ──────────────────
        if ("checkout.session.completed".equals(event.getType())) {
            try {
                EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                if (deserializer.getObject().isPresent()) {
                    Session session   = (Session) deserializer.getObject().get();
                    String bookingId  = session.getMetadata().get("bookingId");
                    String chargeType = session.getMetadata().get("chargeType");
                    double amount     = session.getAmountTotal() / 100.0;

                    if (bookingId != null) {
                        // Mark charge as paid
                        List<AdditionalCharge> charges = chargeRepo.findByBookingId(bookingId);
                        charges.stream()
                            .filter(c -> "PENDING".equals(c.getStatus()))
                            .forEach(c -> {
                                c.setStatus("PAID");
                                c.setPaidAt(java.time.Instant.now());
                                chargeRepo.save(c);
                            });

                        String shortId = bookingId.substring(Math.max(0, bookingId.length() - 8)).toUpperCase();
                        emailService.sendRawEmail("support@drivemcr.com",
                            "✅ Charge Paid — Booking #" + shortId + " ($" + String.format("%.2f", amount) + ")",
                            "<div style='font-family:Arial;padding:20px;'>" +
                            "<h2 style='color:#2e7d32;'>✅ Additional Charge Paid</h2>" +
                            "<p>Booking <strong>#" + shortId + "</strong></p>" +
                            "<p>Amount: <strong>$" + String.format("%.2f", amount) + "</strong></p>" +
                            "<p>Type: " + (chargeType != null ? chargeType : "N/A") + "</p>" +
                            "<p>Paid via Stripe Payment Link.</p>" +
                            "</div>");

                        System.out.println("[StripeWebhook] Charge paid for booking " + bookingId + " amount $" + amount);
                    }
                }
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing checkout.session.completed: " + e.getMessage());
            }
        }

        // ── payment_intent.succeeded (extension card payments, pay-balance) ────
        if ("payment_intent.succeeded".equals(event.getType())) {
            try {
                EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                if (deserializer.getObject().isPresent()) {
                    PaymentIntent intent  = (PaymentIntent) deserializer.getObject().get();
                    String bookingId      = intent.getMetadata().get("bookingId");
                    double amount         = intent.getAmountReceived() / 100.0;

                    String shortId = bookingId != null
                        ? bookingId.substring(Math.max(0, bookingId.length() - 8)).toUpperCase()
                        : "UNKNOWN";
                    System.out.println("[StripeWebhook] PaymentIntent succeeded: " + intent.getId() + " booking=" + bookingId);

                    // In-app notifications
                    if (bookingId != null) {
                        bookingRepo.findById(bookingId).ifPresent(bk ->
                            notificationService.notifyCustomer(bk.getUserId(),
                                "Payment received — $" + String.format("%.2f", amount),
                                "Your payment has been processed successfully.",
                                "PAYMENT", bookingId)
                        );
                        notificationService.notifyAdmin(
                            "Payment received — $" + String.format("%.2f", amount),
                            "Card payment processed for booking #" + shortId,
                            "PAYMENT", bookingId);
                    }

                    // Auto-record payment on booking
                    if (bookingId != null) {
                        bookingRepo.findById(bookingId).ifPresent(b -> {
                            String type = intent.getMetadata().getOrDefault("type", "rental");
                            if ("SECURITY_DEPOSIT".equals(type)) {
                                b.setDepositCardPaid(amount);
                                b.setDepositPaymentIntentId(intent.getId());
                            } else {
                                b.setRentalCardPaid(amount);
                            }
                            bookingRepo.save(b);
                            System.out.println("[StripeWebhook] Auto-recorded payment on booking " + bookingId);
                        });
                    }
                }
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing payment_intent.succeeded: " + e.getMessage());
            }
        }

        // ── payment_intent.amount_capturable_updated (deposit authorized) ──────
        if ("payment_intent.amount_capturable_updated".equals(event.getType())) {
            try {
                EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                if (deserializer.getObject().isPresent()) {
                    PaymentIntent intent = (PaymentIntent) deserializer.getObject().get();
                    String bookingId     = intent.getMetadata().get("bookingId");
                    double amount        = intent.getAmount() / 100.0;

                    if (bookingId != null) {
                        String shortId = bookingId.substring(Math.max(0, bookingId.length() - 8)).toUpperCase();
                        emailService.sendRawEmail("support@drivemcr.com",
                            "🔒 Deposit Authorized — Booking #" + shortId + " ($" + String.format("%.2f", amount) + ")",
                            "<div style='font-family:Arial;padding:20px;'>" +
                            "<h2 style='color:#1976d2;'>🔒 Deposit Hold Authorized</h2>" +
                            "<p>Booking <strong>#" + shortId + "</strong></p>" +
                            "<p>Deposit amount: <strong>$" + String.format("%.2f", amount) + "</strong></p>" +
                            "<p>Funds are on hold — ready to capture or release.</p>" +
                            "</div>");
                        System.out.println("[StripeWebhook] Deposit authorized for booking " + bookingId);
                    }
                }
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing deposit authorized: " + e.getMessage());
            }
        }

        // ── invoice.paid / invoice.payment_succeeded (Stripe invoice payments) ─
        if ("invoice.paid".equals(event.getType()) || "invoice.payment_succeeded".equals(event.getType())) {
            try {
                EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                if (deserializer.getObject().isPresent()) {
                    Invoice invoice = (Invoice) deserializer.getObject().get();

                    // Re-fetch from Stripe API — deserialized webhook objects do NOT carry metadata reliably
                    try {
                        invoice = Invoice.retrieve(invoice.getId());
                        System.out.println("[StripeWebhook] Re-fetched invoice " + invoice.getId() + " metadata=" + invoice.getMetadata());
                    } catch (Exception fetchEx) {
                        System.err.println("[StripeWebhook] Could not re-fetch invoice: " + fetchEx.getMessage());
                    }

                    String bookingId = invoice.getMetadata() != null ? invoice.getMetadata().get("bookingId") : null;
                    double amount    = invoice.getAmountPaid() / 100.0;

                    System.out.println("[StripeWebhook] Invoice paid: " + invoice.getId()
                        + " bookingId=" + bookingId + " amount=$" + amount);

                    if (bookingId == null) {
                        System.err.println("[StripeWebhook] ⚠️ invoice.paid has no bookingId in metadata — invoice=" + invoice.getId());
                        return ResponseEntity.ok(Map.of("received", true));
                    }

                    final String finalBookingId = bookingId;
                    final String shortId = bookingId.substring(Math.max(0, bookingId.length() - 8)).toUpperCase();

                    bookingRepo.findById(bookingId).ifPresentOrElse(b -> {

                        // 1. Record payment amount
                        b.setRentalCardPaid((b.getRentalCardPaid() != 0 ? b.getRentalCardPaid() : 0) + amount);
                        b.setExtensionPaymentStatus("PAID");

                        // 2. Extend trip end date if a pending extension exists
                        String pendingDate = b.getPendingExtensionEndDate();
                        if (pendingDate != null && !pendingDate.isBlank()) {
                            try {
                                java.time.Instant newEnd = java.time.Instant.parse(pendingDate);
                                b.setEndDate(newEnd);
                                int additionalDays = (int) Math.round(b.getPendingExtensionTotal() / b.getDailyRate());
                                b.setRentalDays(b.getRentalDays() + additionalDays);
                                b.setGrandTotal(b.getGrandTotal() + b.getPendingExtensionTotal());
                                System.out.println("[StripeWebhook] ✅ Booking " + finalBookingId
                                    + " extended → endDate=" + newEnd
                                    + " totalDays=" + b.getRentalDays()
                                    + " grandTotal=" + b.getGrandTotal());
                            } catch (Exception e) {
                                System.err.println("[StripeWebhook] ❌ Failed to parse pendingExtensionEndDate '"
                                    + pendingDate + "' for booking " + finalBookingId + ": " + e.getMessage());
                            }
                        } else {
                            System.err.println("[StripeWebhook] ⚠️ Invoice paid for booking " + finalBookingId
                                + " but pendingExtensionEndDate is null/blank — trip dates not extended");
                        }

                        // 3. Always clear pending extension fields after payment
                        b.setPendingExtensionEndDate(null);
                        b.setPendingExtensionTotal(0);
                        b.setPendingExtensionCost(0);
                        b.setPendingExtensionTax(0);
                        b.setExtensionAmountDue(0);
                        b.setExtensionReminder1Sent(false);
                        b.setExtensionReminder2Sent(false);

                        // 4. Reset trip-ending notification flags so they fire again for new end date
                        b.setTripEndingNotificationSent(false);
                        b.setTripEnding4HrSent(false);
                        b.setTripEnding1HrSent(false);

                        bookingRepo.save(b);
                        System.out.println("[StripeWebhook] Booking saved: " + finalBookingId);

                    }, () -> System.err.println("[StripeWebhook] ❌ Booking not found for id=" + finalBookingId));

                    // 5. Notify admin
                    emailService.sendRawEmail("support@drivemcr.com",
                        "✅ Invoice Paid — Booking #" + shortId + " ($" + String.format("%.2f", amount) + ")",
                        "<div style='font-family:Arial;padding:20px;'>" +
                        "<h2 style='color:#2e7d32;'>✅ Stripe Invoice Paid</h2>" +
                        "<p>Booking <strong>#" + shortId + "</strong></p>" +
                        "<p>Amount: <strong>$" + String.format("%.2f", amount) + "</strong></p>" +
                        "<p>Invoice: " + invoice.getId() + "</p>" +
                        "<p>Trip has been extended automatically.</p>" +
                        "<a href='https://drivemcr.com/admin/bookings/" + bookingId + "' " +
                        "style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;" +
                        "border-radius:6px;display:inline-block;margin-top:12px;'>View Booking</a>" +
                        "</div>");

                    notificationService.notifyAdmin(
                        "Invoice paid — $" + String.format("%.2f", amount),
                        "Stripe invoice paid for booking #" + shortId,
                        "PAYMENT", bookingId);

                } else {
                    System.err.println("[StripeWebhook] ⚠️ Could not deserialize Invoice object for event=" + event.getId());
                }
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing invoice.paid: " + e.getMessage());
                e.printStackTrace();
            }
        }

        return ResponseEntity.ok(Map.of("received", true));
    }
}
