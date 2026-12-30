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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/stripe")
public class StripeWebhookController {

    private final AdditionalChargeRepository chargeRepo;
    private final BookingRepository bookingRepo;
    private final BookingEmailService emailService;
    private final com.mcr.rental.booking.service.NotificationService notificationService;
    private final com.mcr.rental.booking.client.UserClient userClient;
    private final com.mcr.rental.booking.service.SmsService smsService;

    @Value("${stripe.webhook.secret:}")
    private String webhookSecret;

    @Value("${stripe.secret-key:}")
    private String stripeSecretKey;

    public StripeWebhookController(AdditionalChargeRepository chargeRepo,
                                    BookingRepository bookingRepo,
                                    BookingEmailService emailService,
                                    com.mcr.rental.booking.service.NotificationService notificationService,
                                    com.mcr.rental.booking.client.UserClient userClient,
                                    com.mcr.rental.booking.service.SmsService smsService) {
        this.chargeRepo          = chargeRepo;
        this.bookingRepo         = bookingRepo;
        this.emailService        = emailService;
        this.notificationService = notificationService;
        this.userClient          = userClient;
        this.smsService          = smsService;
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

        // ── checkout.session.completed ────────────────────────────────────────
        if ("checkout.session.completed".equals(event.getType())) {
            try {
                EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                if (deserializer.getObject().isPresent()) {
                    Session session   = (Session) deserializer.getObject().get();
                    String bookingId  = session.getMetadata().get("bookingId");
                    String chargeType = session.getMetadata().get("chargeType");
                    double amount     = session.getAmountTotal() / 100.0;

                    if (bookingId != null) {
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
                            "</div>");

                        System.out.println("[StripeWebhook] Charge paid for booking " + bookingId);
                    }
                }
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing checkout.session.completed: " + e.getMessage());
            }
        }

        // ── payment_intent.succeeded ──────────────────────────────────────────
        if ("payment_intent.succeeded".equals(event.getType())) {
            try {
                // Use Gson fallback to handle guest checkout PaymentIntents
                PaymentIntent intent = null;
                try {
                    EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                    if (deserializer.getObject().isPresent()) {
                        intent = (PaymentIntent) deserializer.getObject().get();
                    }
                } catch (Exception ignored) {}

                // Fallback: parse from raw JSON using Jackson
                if (intent == null) {
                    try {
                        com.fasterxml.jackson.databind.JsonNode raw = new com.fasterxml.jackson.databind.ObjectMapper()
                            .readTree(event.toJson());
                        String piId = raw.path("data").path("object").path("id").asText();
                        if (!piId.isBlank()) {
                            intent = PaymentIntent.retrieve(piId);
                        }
                    } catch (Exception fallbackEx) {
                        System.err.println("[StripeWebhook] Failed to parse payment_intent: " + fallbackEx.getMessage());
                    }
                }

                final PaymentIntent finalIntent = intent;
                if (finalIntent != null) {
                    String bookingId      = finalIntent.getMetadata().get("bookingId");
                    double amount         = finalIntent.getAmountReceived() / 100.0;

                    String shortId = bookingId != null
                        ? bookingId.substring(Math.max(0, bookingId.length() - 8)).toUpperCase()
                        : "UNKNOWN";
                    System.out.println("[StripeWebhook] PaymentIntent succeeded: " + intent.getId() + " booking=" + bookingId);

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

                    if (bookingId != null) {
                        bookingRepo.findById(bookingId).ifPresent(b -> {
                            String type = finalIntent.getMetadata().getOrDefault("type", "rental");
                            if ("SECURITY_DEPOSIT".equals(type)) {
                                b.setDepositCardPaid(amount);
                                b.setDepositPaymentIntentId(finalIntent.getId());
                                b.setDepositCollected(true);
                            } else {
                                // WEBHOOK_NO_OVERWRITE: only the FIRST card payment is set here. Later payments
                                // (extensions, add-ons) are added by their own flows; never replace the running total.
                                if (b.getRentalCardPaid() < 0.005) {
                                    b.setRentalCardPaid(amount);
                                } else {
                                    System.out.println("[StripeWebhook] Booking " + bookingId + " already has card paid "
                                        + b.getRentalCardPaid() + "; not overwriting with " + amount);
                                }
                                b.setRentalFeeCollected(true);
                                if ("REQUESTED".equals(b.getStatus()) || "LICENSE_REVIEW".equals(b.getStatus())) {
                                    b.setStatus("CONFIRMED");
                                    System.out.println("[StripeWebhook] Booking " + bookingId + " auto-confirmed after payment");
                                }
                            }
                            // SAVE_CARD_FROM_INTENT: keep the card if the payment was set up for future use
                            if (finalIntent.getSetupFutureUsage() != null && finalIntent.getPaymentMethod() != null) {
                                b.setStripePaymentMethodId(finalIntent.getPaymentMethod());
                                if (finalIntent.getCustomer() != null
                                        && (b.getStripeCustomerId() == null || b.getStripeCustomerId().isBlank())) {
                                    b.setStripeCustomerId(finalIntent.getCustomer());
                                }
                            }
                            bookingRepo.save(b);
                            System.out.println("[StripeWebhook] Auto-recorded payment on booking " + bookingId);
                        });
                    }
                } // end if (intent != null)
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing payment_intent.succeeded: " + e.getMessage());
            }
        }

        // ── payment_intent.amount_capturable_updated ──────────────────────────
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
                            "</div>");
                        System.out.println("[StripeWebhook] Deposit authorized for booking " + bookingId);
                    }
                }
            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing deposit authorized: " + e.getMessage());
            }
        }

        // ── invoice.paid / invoice.payment_succeeded ──────────────────────────
        // IMPORTANT: We do NOT use deserializer.getObject() here because it is
        // unreliable for invoice events — it frequently returns false or returns
        // an object without metadata populated. Instead we extract the invoice ID
        // from the raw payload and always retrieve the full invoice from Stripe API.
        if ("invoice.paid".equals(event.getType()) || "invoice.payment_succeeded".equals(event.getType())) {
            try {
                // Step 1: Extract invoice ID from raw payload
                String invoiceId = null;
                try {
                    // Try deserializer first
                    EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
                    if (deserializer.getObject().isPresent()) {
                        invoiceId = ((Invoice) deserializer.getObject().get()).getId();
                        System.out.println("[StripeWebhook] Got invoice ID from deserializer: " + invoiceId);
                    }
                } catch (Exception ignored) {}

                // Fallback: parse from raw payload JSON using Jackson (already in Spring Boot)
                if (invoiceId == null || invoiceId.isBlank()) {
                    try {
                        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                        com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(payload);
                        invoiceId = root.path("data").path("object").path("id").asText(null);
                        System.out.println("[StripeWebhook] Got invoice ID from parsed JSON: " + invoiceId);
                    } catch (Exception parseEx) {
                        System.err.println("[StripeWebhook] Could not parse invoice ID from payload: " + parseEx.getMessage());
                    }
                }

                if (invoiceId == null || invoiceId.isBlank()) {
                    System.err.println("[StripeWebhook] ❌ Could not extract invoice ID from event " + event.getId());
                    return ResponseEntity.ok(Map.of("received", true));
                }

                // Step 2: Retrieve full invoice from Stripe API
                com.stripe.Stripe.apiKey = stripeSecretKey;
                Invoice invoice = Invoice.retrieve(invoiceId);
                System.out.println("[StripeWebhook] Retrieved invoice " + invoiceId
                    + " metadata=" + invoice.getMetadata()
                    + " amountPaid=" + invoice.getAmountPaid());

                // Step 3: Get bookingId from metadata
                String bookingId = invoice.getMetadata() != null
                    ? invoice.getMetadata().get("bookingId")
                    : null;
                double amount = invoice.getAmountPaid() / 100.0;

                System.out.println("[StripeWebhook] Invoice paid: " + invoiceId
                    + " bookingId=" + bookingId + " amount=$" + amount);

                if (bookingId == null || bookingId.isBlank()) {
                    System.err.println("[StripeWebhook] ⚠️ No bookingId in invoice metadata — invoice=" + invoiceId);
                    return ResponseEntity.ok(Map.of("received", true));
                }

                final String finalBookingId = bookingId;
                final String finalInvoiceId = invoiceId;
                final String shortId = bookingId.substring(Math.max(0, bookingId.length() - 8)).toUpperCase();

                bookingRepo.findById(bookingId).ifPresentOrElse(b -> {

                    // 1. Record payment
                    // Idempotency: never apply the same Stripe invoice twice (webhook retries / reconcile job)
                    if (finalInvoiceId != null) {
                        if (b.getAppliedInvoiceIds().contains(finalInvoiceId)) {
                            System.out.println("[StripeWebhook] Invoice " + finalInvoiceId + " already applied — skipping");
                            return;
                        }
                        b.getAppliedInvoiceIds().add(finalInvoiceId);
                    }
                    b.setRentalCardPaid((b.getRentalCardPaid() != 0 ? b.getRentalCardPaid() : 0) + amount);
                    b.setExtensionPaymentStatus("PAID");

                    // Handle subscription payment — advance end date by 7 days and notify admin
                    if ("WEEKLY_SUBSCRIPTION".equals(b.getRentalType()) && b.getStripeSubscriptionId() != null) {
                        java.time.Instant newEnd = b.getEndDate().plus(7, java.time.temporal.ChronoUnit.DAYS);
                        b.setEndDate(newEnd);
                        b.setRentalDays(b.getRentalDays() + 7);
                        b.setOverdueNoticeSent(false);
                        b.setTripEndingNotificationSent(false);
                        b.setTripEnding4HrSent(false);
                        b.setTripEnding1HrSent(false);
                        System.out.println("[StripeWebhook] Subscription payment received for booking " + finalBookingId + " — extended to " + newEnd);
                        try {
                            String userEmail = userClient.getUserEmail(b.getUserId());
                            String userName = userClient.getUserName(b.getUserId());
                            String userPhone = userClient.getUserPhone(b.getUserId());
                            String displayName = userName != null ? userName.split(" ")[0] : "there";
                            // Email customer
                            if (userEmail != null) emailService.sendRawEmail(userEmail,
                                "Weekly Payment Received — MCR #" + shortId,
                                "<div style='font-family:Arial;padding:20px;max-width:600px;'>"
                                + "<div style='background:#1565C0;padding:20px;text-align:center;'><h1 style='color:white;margin:0;'>MCR Car Rental</h1></div>"
                                + "<div style='padding:24px;'><h2 style='color:#2e7d32;'>Weekly Payment Received</h2>"
                                + "<p>Hi " + displayName + ", your weekly rental payment of <strong>$" + String.format("%.2f", amount) + "</strong> has been received.</p>"
                                + "<p>Your rental is extended through <strong>" + newEnd.toString().substring(0,10) + "</strong>.</p>"
                                + "</div></div>");
                            // SMS customer
                            if (userPhone != null) smsService.send(userPhone,
                                "MCR Car Rental: Weekly payment of $" + String.format("%.2f", amount) + " received. Your rental is extended through " + newEnd.toString().substring(0,10) + ". Questions? (469) 215-5413");
                            // Notify admin
                            emailService.sendRawEmail("support@drivemcr.com",
                                "Weekly Subscription Payment — Booking #" + shortId + " ($" + String.format("%.2f", amount) + ")",
                                "<div style='font-family:Arial;padding:20px;'><h2>Weekly Payment Received</h2>"
                                + "<p>Customer: " + (userName != null ? userName : userEmail) + "</p>"
                                + "<p>Booking: #" + shortId + " · Amount: $" + String.format("%.2f", amount) + "</p>"
                                + "<p>Extended through: " + newEnd.toString().substring(0,10) + "</p></div>");
                        } catch (Exception notifyEx) {
                            System.err.println("[StripeWebhook] Subscription notify failed: " + notifyEx.getMessage());
                        }
                        bookingRepo.save(b);
                        return;
                    }

                    // 2. Handle balance-only payment — just record payment, don't advance date
                    if ("BALANCE_DUE".equals(b.getExtensionPaymentStatus())) {
                        b.setRentalCardPaid(b.getRentalCardPaid() + amount);
                        if (b.getRentalCardPaid() >= b.getGrandTotal() - 0.01) {
                            b.setRentalFeeCollected(true);
                        }
                        b.setExtensionPaymentStatus("PAID");
                        b.setPendingExtensionTotal(0);
                        b.setPendingExtensionCost(0);
                        bookingRepo.save(b);
                        System.out.println("[StripeWebhook] Balance payment recorded on booking " + finalBookingId + " amount=$" + amount);
                        return;
                    }

                    // 3. Partial-payment accumulation — auto-extend only when fully paid
                    String pendingDate = b.getPendingExtensionEndDate();
                    if (pendingDate != null && !pendingDate.isBlank()) {
                        // Accumulate this payment toward the extension total
                        double collected = b.getExtensionAmountCollected() + amount;
                        b.setExtensionAmountCollected(collected);
                        double totalDue = b.getPendingExtensionTotal();
                        double remaining = totalDue - collected;
                        System.out.println("[StripeWebhook] 💰 Booking " + finalBookingId
                            + " extension collected=" + collected + " totalDue=" + totalDue + " remaining=" + remaining);

                        if (collected >= totalDue - 0.01) {
                            // Fully paid — auto-extend now
                            try {
                                java.time.Instant newEnd = java.time.Instant.parse(pendingDate);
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
                                System.out.println("[StripeWebhook] ✅ Fully paid — auto-extended booking " + finalBookingId
                                    + " → endDate=" + newEnd);
                                // Clear pending extension fields
                                b.setPendingExtensionEndDate(null);
                                b.setPendingExtensionTotal(0);
                                b.setPendingExtensionCost(0);
                                b.setPendingExtensionTax(0);
                                b.setExtensionAmountDue(0);
                                b.setExtensionAmountCollected(0);
                                b.setExtensionReminder1Sent(false);
                                b.setExtensionReminder2Sent(false);
                            } catch (Exception e) {
                                System.err.println("[StripeWebhook] ❌ Failed to parse pendingExtensionEndDate: " + e.getMessage());
                            }
                        } else {
                            // Partial payment — keep pendingExtensionEndDate, update remaining balance
                            b.setExtensionAmountDue(Math.max(0, remaining));
                            b.setExtensionPaymentStatus("PARTIAL");
                            System.out.println("[StripeWebhook] ⏳ Partial payment for booking " + finalBookingId
                                + " — still owed $" + String.format("%.2f", remaining));
                        }
                    } else {
                        System.err.println("[StripeWebhook] ⚠️ Invoice paid for booking " + finalBookingId
                            + " but pendingExtensionEndDate is null — trip dates not extended");
                    }

                    // 4. Reset trip-ending notification flags (only on full extension above; kept here as safety)
                    // Already handled inside the fully-paid branch above

                    bookingRepo.save(b);
                    System.out.println("[StripeWebhook] ✅ Booking saved: " + finalBookingId);

                }, () -> System.err.println("[StripeWebhook] ❌ Booking not found: " + finalBookingId));

                // 5. Notify admin
                emailService.sendRawEmail("support@drivemcr.com",
                    "✅ Invoice Paid — Booking #" + shortId + " ($" + String.format("%.2f", amount) + ")",
                    "<div style='font-family:Arial;padding:20px;'>" +
                    "<h2 style='color:#2e7d32;'>✅ Stripe Invoice Paid</h2>" +
                    "<p>Booking <strong>#" + shortId + "</strong></p>" +
                    "<p>Amount: <strong>$" + String.format("%.2f", amount) + "</strong></p>" +
                    "<p>Invoice: " + invoiceId + "</p>" +
                    "<p>Trip has been extended automatically.</p>" +
                    "<a href='https://drivemcr.com/admin/bookings/" + bookingId + "' " +
                    "style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;" +
                    "border-radius:6px;display:inline-block;margin-top:12px;'>View Booking</a>" +
                    "</div>");

                notificationService.notifyAdmin(
                    "Invoice paid — $" + String.format("%.2f", amount),
                    "Stripe invoice paid for booking #" + shortId,
                    "PAYMENT", bookingId);

            } catch (Exception e) {
                System.err.println("[StripeWebhook] Error processing invoice.paid: " + e.getMessage());
                e.printStackTrace();
            }
        }

        return ResponseEntity.ok(Map.of("received", true));
    }
}
