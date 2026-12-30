package com.mcr.rental.booking.controller; // v2

import com.mcr.rental.booking.model.AdditionalCharge;
import com.mcr.rental.booking.repo.AdditionalChargeRepository;
import com.stripe.model.PaymentLink;
import com.stripe.model.Price;
import com.stripe.model.Product;
import com.stripe.param.PaymentLinkCreateParams;
import com.stripe.param.PriceCreateParams;
import com.stripe.param.ProductCreateParams;
import com.stripe.Stripe;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.TripAudit;
import com.mcr.rental.booking.repo.TripAuditRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.service.SmsService;
import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.RentalContract;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.RentalContractRepository;
import com.mcr.rental.booking.service.RentalContractService;
import com.mcr.rental.booking.service.S3UploadService;
import org.springframework.beans.factory.annotation.Value;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;

/**
 * AdminBookingController
 *
 * Endpoints for admin booking management:
 *
 * Manual booking:
 *   POST /api/admin/bookings/manual           — create booking on behalf of customer
 *
 * Contract:
 *   POST /api/admin/bookings/{id}/contract/generate  — generate contract + send signing link
 *   GET  /api/admin/bookings/{id}/contract           — get contract for a booking
 *   GET  /api/contracts/sign/{token}                 — public: get contract for signing
 *   POST /api/contracts/sign/{token}                 — public: submit signature
 *
 * Payments:
 *   POST /api/admin/bookings/{id}/payments/record    — record manual payment
 *   POST /api/admin/bookings/{id}/invoice/send       — generate + email invoice
 *
 * Pre-trip photos:
 *   POST /api/admin/bookings/{id}/photos             — upload pre-trip photos
 *   GET  /api/admin/bookings/{id}/photos             — get pre-trip photos
 *
 * ID Verification:
 *   POST /api/admin/bookings/{id}/id-verify          — link Stripe Identity session
 */
@RestController
public class AdminBookingController {

    private final BookingRepository         bookingRepo;
    private final RentalContractRepository  contractRepo;
    private final RentalContractService     contractService;
    private final S3UploadService           s3;
    private final BookingEmailService       emailService;
    private final SmsService               smsService;
    private final TripAuditRepository       tripAuditRepo;
    private final UserClient                userClient;
    private final VehicleClient             vehicleClient;

    @org.springframework.beans.factory.annotation.Autowired
    private com.mcr.rental.booking.repo.AdditionalChargeRepository additionalChargeRepo;

    @org.springframework.beans.factory.annotation.Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    public AdminBookingController(
            BookingRepository bookingRepo,
            RentalContractRepository contractRepo,
            RentalContractService contractService,
            S3UploadService s3,
            BookingEmailService emailService,
            SmsService smsService,
            TripAuditRepository tripAuditRepo,
            UserClient userClient,
            VehicleClient vehicleClient) {
        this.bookingRepo     = bookingRepo;
        this.contractRepo    = contractRepo;
        this.contractService = contractService;
        this.s3              = s3;
        this.emailService    = emailService;
        this.smsService      = smsService;
        this.tripAuditRepo   = tripAuditRepo;
        this.userClient      = userClient;
        this.vehicleClient   = vehicleClient;
    }

    /**
     * POST /api/admin/bookings/{id}/send-ending-notification
     */
    @PostMapping("/api/admin/bookings/{id}/send-ending-notification")
    public ResponseEntity<?> sendEndingNotification(@PathVariable("id") String id,
                                                      @RequestHeader(value = "X-User-Role", required = false) String role,
                                                      @RequestBody(required = false) Map<String, Object> body) {
        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail = userClient.getUserEmail(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));

            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";

            String dropoffLocation = (body != null && body.containsKey("dropoffLocation"))
                ? body.get("dropoffLocation").toString()
                : "900 S Preston Rd Ste 50-331, Prosper, TX 75078";
            String dropoffTime = (body != null && body.containsKey("dropoffTime"))
                ? body.get("dropoffTime").toString()
                : (b.getDropoffTime() != null ? b.getDropoffTime() : "End of day");

            emailService.sendTripEndingSoon(
                userEmail, b.getId(), vehicleName, b.getEndDate(),
                dropoffLocation, dropoffTime);

            b.setTripEndingNotificationSent(true);
            bookingRepo.save(b);

            return ResponseEntity.ok(Map.of("status", "sent", "to", userEmail));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/generate-invoice
     * Creates and sends a Stripe invoice to the customer.
     * Always sets pendingExtensionEndDate before creating the invoice so the
     * invoice.payment_succeeded webhook can auto-extend the booking on payment.
     * If nextEndDate is not provided, defaults to current endDate + 1 day at 6pm CST.
     */
    @PostMapping("/api/admin/bookings/{id}/generate-invoice")
    public ResponseEntity<?> generateInvoice(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail = userClient.getUserEmail(b.getUserId());
            String userName  = userClient.getUserName(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));

            String description = body.getOrDefault("description", "").toString();
            double amount      = Double.parseDouble(body.getOrDefault("amount", "0").toString());
            long daysUntilDue  = Long.parseLong(body.getOrDefault("daysUntilDue", "1").toString());
            String shortId     = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();

            if (amount <= 0)
                return ResponseEntity.badRequest().body(Map.of("error", "Amount must be greater than 0"));

            // Find or create Stripe customer
            String stripeCustomerId = b.getStripeCustomerId();
            if (stripeCustomerId == null || stripeCustomerId.isBlank()) {
                com.stripe.param.CustomerSearchParams searchParams =
                    com.stripe.param.CustomerSearchParams.builder()
                        .setQuery("email:'" + userEmail + "'")
                        .build();
                com.stripe.model.CustomerSearchResult searchResult =
                    com.stripe.model.Customer.search(searchParams);

                if (!searchResult.getData().isEmpty()) {
                    stripeCustomerId = searchResult.getData().get(0).getId();
                } else {
                    com.stripe.param.CustomerCreateParams customerParams =
                        com.stripe.param.CustomerCreateParams.builder()
                            .setEmail(userEmail)
                            .setName(userName != null ? userName : userEmail)
                            .putMetadata("userId", b.getUserId())
                            .build();
                    stripeCustomerId = com.stripe.model.Customer.create(customerParams).getId();
                }
                b.setStripeCustomerId(stripeCustomerId);
                bookingRepo.save(b);
            }

            // Check for existing open invoice for this booking
            com.stripe.param.InvoiceListParams listParams =
                com.stripe.param.InvoiceListParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setStatus(com.stripe.param.InvoiceListParams.Status.OPEN)
                    .build();
            com.stripe.model.InvoiceCollection existingInvoices =
                com.stripe.model.Invoice.list(listParams);

            for (com.stripe.model.Invoice existing : existingInvoices.getData()) {
                if (bookingId.equals(existing.getMetadata().get("bookingId"))) {
                    return ResponseEntity.ok(Map.of(
                        "status",     "existing",
                        "invoiceId",  existing.getId(),
                        "invoiceUrl", existing.getHostedInvoiceUrl() != null ? existing.getHostedInvoiceUrl() : "",
                        "to",         userEmail,
                        "amount",     amount,
                        "message",    "An open invoice already exists for this booking. Returning existing invoice."
                    ));
                }
            }

            // ── Set pending extension on booking so webhook can auto-extend ──────
            // If balanceOnly=true — just collect payment, don't advance end date
            boolean balanceOnly = Boolean.parseBoolean(body.getOrDefault("balanceOnly", "false").toString());
            String nextDateStr = body.getOrDefault("nextEndDate", "").toString();
            java.time.Instant nextEnd = null;

            if (balanceOnly) {
                // Balance payment — keep current end date, just record payment
                nextEnd = b.getEndDate();
                b.setPendingExtensionEndDate(null); // don't advance date
                b.setPendingExtensionTotal(amount);
                b.setPendingExtensionCost(amount);
                b.setPendingExtensionTax(0.0);
                b.setExtensionPaymentStatus("BALANCE_DUE");
                System.out.println("[GenerateInvoice] Balance-only invoice for $" + amount + " booking=" + bookingId);
            } else if (!nextDateStr.isBlank()) {
                try {
                    nextEnd = java.time.Instant.parse(nextDateStr);
                } catch (Exception e) {
                    System.err.println("[GenerateInvoice] Could not parse nextEndDate '"
                        + nextDateStr + "': " + e.getMessage() + " — falling back to endDate+1day");
                    nextEnd = b.getEndDate()
                        .atZone(java.time.ZoneId.of("America/Chicago"))
                        .toLocalDate().plusDays(1)
                        .atTime(18, 0)
                        .atZone(java.time.ZoneId.of("America/Chicago"))
                        .toInstant();
                }
                b.setPendingExtensionEndDate(nextEnd.toString());
                b.setPendingExtensionTotal(amount);
                b.setPendingExtensionCost(amount / 1.0825);
                b.setPendingExtensionTax(amount - (amount / 1.0825));
                b.setExtensionPaymentStatus("PENDING_PAYMENT");
            } else {
                // No date provided — default to current endDate + 1 day at 6pm CST
                nextEnd = b.getEndDate()
                    .atZone(java.time.ZoneId.of("America/Chicago"))
                    .toLocalDate().plusDays(1)
                    .atTime(18, 0)
                    .atZone(java.time.ZoneId.of("America/Chicago"))
                    .toInstant();
                b.setPendingExtensionEndDate(nextEnd.toString());
                b.setPendingExtensionTotal(amount);
                b.setPendingExtensionCost(amount / 1.0825);
                b.setPendingExtensionTax(amount - (amount / 1.0825));
                b.setExtensionPaymentStatus("PENDING_PAYMENT");
                System.out.println("[GenerateInvoice] No nextEndDate provided — defaulting to " + nextEnd
                    + " for booking " + bookingId);
            }
            b.setExtensionReminder1Sent(false);
            b.setExtensionReminder2Sent(false);
            bookingRepo.save(b);
            System.out.println("[GenerateInvoice] pendingExtensionEndDate=" + nextEnd
                + " amount=$" + amount + " booking=" + bookingId);

            // ── Create Stripe invoice ─────────────────────────────────────────────
            com.stripe.param.InvoiceCreateParams invoiceParams =
                com.stripe.param.InvoiceCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setCollectionMethod(com.stripe.param.InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
                    .setDaysUntilDue(Math.max(1L, daysUntilDue))
                    .putMetadata("bookingId", bookingId)
                    .setDescription("MCR Car Rental — Booking #" + shortId)
                    .build();

            com.stripe.model.Invoice invoice =
                com.stripe.model.Invoice.create(invoiceParams);

            // Add line item
            com.stripe.param.InvoiceItemCreateParams itemParams =
                com.stripe.param.InvoiceItemCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setInvoice(invoice.getId())
                    .setAmount(Math.round(amount * 100.0))
                    .setCurrency("usd")
                    .setDescription(description.isBlank()
                        ? "MCR Car Rental — Booking #" + shortId
                        : description)
                    .build();
            com.stripe.model.InvoiceItem.create(itemParams);

            // Send the invoice
            invoice = invoice.sendInvoice();

            String invoiceUrl = invoice.getHostedInvoiceUrl() != null ? invoice.getHostedInvoiceUrl() : "";

            // Notify admin
            emailService.sendRawEmail("support@drivemcr.com",
                "📄 Invoice Sent — Booking #" + shortId + " ($" + String.format("%.2f", amount) + ")",
                "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                "<h2 style='color:#1976d2;'>📄 Stripe Invoice Sent</h2>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (userName != null ? userName : "N/A") + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Email</td><td style='padding:8px;'>" + userEmail + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Amount</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", amount) + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Due In</td><td style='padding:8px;'>" + daysUntilDue + " day(s)</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Auto-Extends To</td><td style='padding:8px;font-weight:bold;color:#1976d2;'>" + nextEnd.toString().substring(0,10) + " 6pm CST</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Description</td><td style='padding:8px;'>" + description + "</td></tr>" +
                "</table>" +
                (invoiceUrl.isBlank() ? "" :
                "<div style='margin-top:16px;'><a href='" + invoiceUrl + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Invoice →</a></div>") +
                "</div>");

            return ResponseEntity.ok(Map.of(
                "status",     "sent",
                "invoiceId",  invoice.getId(),
                "invoiceUrl", invoiceUrl,
                "to",         userEmail,
                "amount",     amount,
                "autoExtendsTo", nextEnd.toString()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/send-itemized-receipt")
    public ResponseEntity<?> sendItemizedReceipt(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail = userClient.getUserEmail(b.getUserId());
            String userName  = userClient.getUserName(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));

            String shortId     = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
            String displayName = userName != null ? userName.split(" ")[0] : "there";
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";

            // Build payment rows
            StringBuilder paymentRows = new StringBuilder();
            double totalPaid = 0.0;

            if (b.getRentalCardPaid() > 0) {
                paymentRows.append("<tr><td style='padding:8px;color:#666;'>Card Payments</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$").append(String.format("%.2f", b.getRentalCardPaid())).append("</td></tr>");
                totalPaid += b.getRentalCardPaid();
            }
            if (b.getRentalCashPaid() > 0) {
                paymentRows.append("<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Cash Payments</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$").append(String.format("%.2f", b.getRentalCashPaid())).append("</td></tr>");
                totalPaid += b.getRentalCashPaid();
            }
            if (b.getDepositCardPaid() > 0) {
                paymentRows.append("<tr><td style='padding:8px;color:#666;'>Security Deposit (Card)</td><td style='padding:8px;'>$").append(String.format("%.2f", b.getDepositCardPaid())).append("</td></tr>");
            }
            if (b.getDepositCashPaid() > 0) {
                paymentRows.append("<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Security Deposit (Cash)</td><td style='padding:8px;'>$").append(String.format("%.2f", b.getDepositCashPaid())).append("</td></tr>");
            }

            // Build extension rows
            StringBuilder extensionRows = new StringBuilder();
            if (b.getExtensions() != null && !b.getExtensions().isEmpty()) {
                extensionRows.append("<tr><td colspan='2' style='padding:8px;font-weight:bold;color:#1565C0;background:#e3f2fd;'>Extensions</td></tr>");
                for (com.mcr.rental.booking.model.BookingExtension ext : b.getExtensions()) {
                    String extFrom = ext.getOriginalEndDate() != null ? ext.getOriginalEndDate().toString().substring(0,10) : "";
                    String extTo   = ext.getNewEndDate() != null ? ext.getNewEndDate().toString().substring(0,10) : "";
                    extensionRows.append("<tr><td style='padding:8px;color:#666;'>Extension ").append(extFrom).append(" → ").append(extTo).append("</td><td style='padding:8px;'>$").append(String.format("%.2f", ext.getTotalCost())).append("</td></tr>");
                }
            }

            double balance = Math.max(0, b.getGrandTotal() - totalPaid);
            String balanceRow = balance > 0.01
                ? "<tr style='background:#ffebee;'><td style='padding:8px;color:#c62828;font-weight:bold;'>Outstanding Balance</td><td style='padding:8px;color:#c62828;font-weight:bold;'>$" + String.format("%.2f", balance) + "</td></tr>"
                : "<tr style='background:#e8f5e9;'><td style='padding:8px;color:#2e7d32;font-weight:bold;'>Balance</td><td style='padding:8px;color:#2e7d32;font-weight:bold;'>✅ Paid in Full</td></tr>";

            // Fetch linked bookings (renewals) to build full stay receipt
            StringBuilder priorBookingRows = new StringBuilder();
            double priorTotal = 0.0;
            try {
                java.util.List<Booking> allBookings = bookingRepo.findAll().stream()
                    .filter(bk -> bk.getUserId().equals(b.getUserId()))
                    .filter(bk -> !bk.getId().equals(bookingId))
                    .filter(bk -> bk.getVehicleId().equals(b.getVehicleId()))
                    .filter(bk -> "COMPLETED".equals(bk.getStatus()) || "CONFIRMED".equals(bk.getStatus()))
                    .sorted(java.util.Comparator.comparing(Booking::getStartDate))
                    .collect(java.util.stream.Collectors.toList());

                for (Booking prior : allBookings) {
                    double priorPaid = prior.getRentalCardPaid() + prior.getRentalCashPaid();
                    double priorDeposit = prior.getDepositCardPaid() + prior.getDepositCashPaid();
                    if (priorPaid > 0 || priorDeposit > 0) {
                        String priorShortId = prior.getId().substring(Math.max(0, prior.getId().length()-8)).toUpperCase();
                        String priorFrom = prior.getStartDate().toString().substring(0,10);
                        String priorTo = prior.getEndDate().toString().substring(0,10);
                        if (priorPaid > 0) {
                            priorBookingRows.append("<tr><td style='padding:8px;color:#666;'>Booking #").append(priorShortId).append(" (").append(priorFrom).append(" → ").append(priorTo).append(")</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$").append(String.format("%.2f", priorPaid)).append("</td></tr>");
                            priorTotal += priorPaid;
                        }
                        if (priorDeposit > 0) {
                            priorBookingRows.append("<tr style='background:#fff3e0;'><td style='padding:8px;color:#e65100;'>Security Deposit (Booking #").append(priorShortId).append(")</td><td style='padding:8px;color:#e65100;'>$").append(String.format("%.2f", priorDeposit)).append(" — held</td></tr>");
                        }
                    }
                }
            } catch (Exception ignored) {}

            String priorSection = priorBookingRows.length() > 0
                ? "<tr><td colspan='2' style='padding:8px;font-weight:bold;color:#1565C0;background:#e3f2fd;'>Previous Bookings (Same Stay)</td></tr>" + priorBookingRows
                : "";

            String html = "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'><h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#1565C0;margin-top:0;'>🧾 Itemized Receipt</h2>" +
                "<p>Hi " + displayName + ", here is your full itemized receipt:</p>" +
                "<div style='background:white;border-radius:8px;padding:20px;margin:16px 0;border:1px solid #e0e0e0;'>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Rental Period</td><td style='padding:8px;'>" + b.getStartDate().toString().substring(0,10) + " → " + b.getEndDate().toString().substring(0,10) + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Rental Days</td><td style='padding:8px;'>" + b.getRentalDays() + " days</td></tr>" +
                (b.getCustomWeeklyRate() != null ? "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Custom Weekly Rate</td><td style='padding:8px;'>$" + String.format("%.2f", b.getCustomWeeklyRate()) + "/week</td></tr>" : "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Daily Rate</td><td style='padding:8px;'>$" + String.format("%.2f", b.getDailyRate()) + "/day</td></tr>") +
                "<tr><td style='padding:8px;color:#666;'>Rental Total</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", b.getGrandTotal()) + "</td></tr>" +
                extensionRows +
                priorSection +
                "<tr><td colspan='2' style='padding:8px;font-weight:bold;color:#1565C0;background:#e3f2fd;'>This Booking Payments</td></tr>" +
                paymentRows +
                balanceRow +
                "</table></div>" +
                "<p>Questions? Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> or (469) 215-5413.</p>" +
                "<p>Thank you for choosing MCR Car Rental!</p>" +
                "</div>" +
                "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental · <a href='https://drivemcr.com' style='color:#aaa;'>drivemcr.com</a></div>" +
                "</div>";

            emailService.sendRawEmail(userEmail, "Itemized Receipt — MCR Car Rental #" + shortId, html);
            return ResponseEntity.ok(Map.of("status", "sent", "to", userEmail));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/send-custom-receipt")
    public ResponseEntity<?> sendCustomReceipt(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail = userClient.getUserEmail(b.getUserId());
            String userName  = userClient.getUserName(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));

            double amount  = Double.parseDouble(body.getOrDefault("amount", "0").toString());
            String method  = body.getOrDefault("method", "CashApp").toString();
            String note    = body.getOrDefault("note", "").toString();
            String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
            String displayName = userName != null ? userName.split(" ")[0] : "there";

            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";

            emailService.sendRawEmail(userEmail,
                "Payment Receipt — MCR Car Rental #" + shortId,
                "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#1565C0;margin-top:0;'>🧾 Payment Receipt</h2>" +
                "<p>Hi " + displayName + ",</p>" +
                "<p>This is your receipt for the following transaction:</p>" +
                "<div style='background:white;border-radius:8px;padding:20px;margin:16px 0;border:1px solid #e0e0e0;'>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Amount</td><td style='padding:8px;font-weight:bold;color:#2e7d32;font-size:18px;'>$" + String.format("%.2f", amount) + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Method</td><td style='padding:8px;'>" + method + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Date</td><td style='padding:8px;'>" + java.time.LocalDate.now().toString() + "</td></tr>" +
                (note.isBlank() ? "" : "<tr><td style='padding:8px;color:#666;'>Note</td><td style='padding:8px;'>" + note + "</td></tr>") +
                "</table></div>" +
                "<p>Please keep this email as your receipt. Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> with any questions.</p>" +
                "<p>Thank you for choosing MCR Car Rental!</p>" +
                "</div>" +
                "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental · <a href='https://drivemcr.com' style='color:#aaa;'>drivemcr.com</a></div>" +
                "</div>");

            return ResponseEntity.ok(Map.of("status", "sent", "to", userEmail));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/send-checkout-receipt")
    public ResponseEntity<?> sendCheckoutReceipt(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail = userClient.getUserEmail(b.getUserId());
            String userName  = userClient.getUserName(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));

            String depositAction        = body.getOrDefault("depositAction", "release").toString();
            double partialRefund        = Double.parseDouble(body.getOrDefault("partialRefundAmount", "0").toString());
            double additionalCharge     = Double.parseDouble(body.getOrDefault("additionalCharge", "0").toString());
            String additionalChargeDesc = body.getOrDefault("additionalChargeDesc", "").toString();
            String notes                = body.getOrDefault("notes", "").toString();

            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";

            String shortId     = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
            String displayName = userName != null ? userName.split(" ")[0] : "there";

            String depositSummary, depositColor;
            if ("release".equals(depositAction)) {
                depositSummary = "✅ Released — $" + String.format("%.2f", b.getDepositAmount()) + " returned to your payment method";
                depositColor   = "#2e7d32";
            } else if ("partial".equals(depositAction)) {
                double kept  = b.getDepositAmount() - partialRefund;
                depositSummary = "⚡ Partial — $" + String.format("%.2f", partialRefund) + " returned · $" + String.format("%.2f", kept) + " retained for damages";
                depositColor   = "#e65100";
            } else {
                depositSummary = "🔒 Retained — $" + String.format("%.2f", b.getDepositAmount()) + " retained for damages";
                depositColor   = "#c62828";
            }

            String additionalSection = additionalCharge > 0
                ? "<tr><td style='padding:8px;color:#666;'>Additional Charge</td><td style='padding:8px;color:#c62828;font-weight:bold;'>$" +
                  String.format("%.2f", additionalCharge) + " — " + additionalChargeDesc +
                  "<br><small>A payment link has been sent separately.</small></td></tr>"
                : "";

            String html =
                "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#1565C0;margin-top:0;'>🚗 Trip Complete — Thank You!</h2>" +
                "<p>Hi " + displayName + ",</p>" +
                "<p>Your rental has been successfully checked out. Here's a summary:</p>" +
                "<div style='background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #e0e0e0;'>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Rental Period</td><td style='padding:8px;'>" + b.getStartDate().toString().substring(0,10) + " → " + b.getEndDate().toString().substring(0,10) + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Rental Days</td><td style='padding:8px;'>" + b.getRentalDays() + " days</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Rental Total</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", b.getGrandTotal()) + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Security Deposit</td><td style='padding:8px;color:" + depositColor + ";'>" + depositSummary + "</td></tr>" +
                additionalSection +
                "</table></div>" +
                (notes.isBlank() ? "" :
                "<div style='background:#fff8e1;border-radius:8px;padding:16px;margin:16px 0;border:1px solid #ffe082;'>" +
                "<p style='margin:0;color:#666;font-size:14px;'><strong>Note from MCR:</strong> " + notes + "</p></div>") +
                "<p>We hope you enjoyed your rental! Questions? <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> · <a href='tel:+14692155413'>(469) 215-5413</a></p>" +
                "</div>" +
                "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental · <a href='https://drivemcr.com' style='color:#aaa;'>drivemcr.com</a></div>" +
                "</div>";

            emailService.sendRawEmail(userEmail,
                "🚗 Trip Receipt — Booking #" + shortId + " | MCR Car Rental", html);

            return ResponseEntity.ok(Map.of("status", "sent", "to", userEmail));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/notify-vehicle-swap
     */
    @PostMapping("/api/admin/bookings/{id}/notify-vehicle-swap")
    public ResponseEntity<?> notifyVehicleSwap(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String newVehicleId = body.getOrDefault("newVehicleId", "").toString();
            String reason       = body.getOrDefault("reason", "").toString();
            double priceDiff    = body.containsKey("priceDiff") ? Double.parseDouble(body.get("priceDiff").toString()) : 0.0;
            String shortId      = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();

            String userEmail = userClient.getUserEmail(b.getUserId());
            String userName  = userClient.getUserName(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));

            VehicleDto newVehicle = vehicleClient.getVehicleById(newVehicleId);
            String newVehicleName = newVehicle != null
                ? newVehicle.getYear() + " " + newVehicle.getMake() + " " + newVehicle.getModel()
                : "a replacement vehicle";
            String displayName = userName != null ? userName.split(" ")[0] : "there";

            // Save new vehicleId and price diff to booking
            if (!newVehicleId.isBlank()) {
                b.setVehicleId(newVehicleId);
                if (priceDiff > 0.01) {
                    // Additional charge — add to grand total and mark as balance due
                    b.setGrandTotal(b.getGrandTotal() + priceDiff);
                    b.setExtensionPaymentStatus("BALANCE_DUE");
                    b.setExtensionAmountDue(priceDiff);
                } else if (priceDiff < -0.01) {
                    // Refund — reduce grand total
                    b.setGrandTotal(Math.max(0, b.getGrandTotal() + priceDiff));
                }
                bookingRepo.save(b);
                System.out.println("[VehicleSwap] Booking " + bookingId + " vehicleId updated to " + newVehicleId);
            }

            emailService.sendRawEmail(userEmail,
                "Vehicle Update — Your booking #" + shortId + " | MCR Car Rental",
                "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#1565C0;margin-top:0;'>🔄 Vehicle Update for Your Booking</h2>" +
                "<p>Hi " + displayName + ",</p>" +
                "<p>We're reaching out to let you know that the vehicle for your booking has been updated.</p>" +
                "<div style='background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #e0e0e0;'>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>New Vehicle</td><td style='padding:8px;font-weight:bold;color:#1565C0;'>" + newVehicleName + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Dates</td><td style='padding:8px;'>" + b.getStartDate().toString().substring(0,10) + " → " + b.getEndDate().toString().substring(0,10) + "</td></tr>" +
                (reason.isBlank() ? "" : "<tr><td style='padding:8px;color:#666;'>Reason</td><td style='padding:8px;'>" + reason + "</td></tr>") +
                "</table></div>" +
                "<p>All other booking details remain the same. We apologize for any inconvenience.</p>" +
                (priceDiff > 0.01 ? "<p style='color:#e65100;'>Note: There is a price difference of <strong>$" + String.format("%.2f", priceDiff) + "</strong>. Our team will contact you to arrange payment.</p>" :
                 priceDiff < -0.01 ? "<p style='color:#2e7d32;'>Note: The new vehicle is less expensive. We will process a refund of <strong>$" + String.format("%.2f", Math.abs(priceDiff)) + "</strong>.</p>" : "") +
                "<p>Questions? <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                "</div>" +
                "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental</div>" +
                "</div>");

            emailService.sendRawEmail("support@drivemcr.com",
                "🔄 Vehicle Swapped — Booking #" + shortId,
                "<div style='font-family:Arial;padding:20px;'>" +
                "<h2 style='color:#e65100;'>🔄 Vehicle Swap Completed</h2>" +
                "<p>Booking <strong>#" + shortId + "</strong> reassigned to <strong>" + newVehicleName + "</strong>.</p>" +
                (reason.isBlank() ? "" : "<p>Reason: " + reason + "</p>") +
                "<p>Customer has been notified by email.</p>" +
                "</div>");

            return ResponseEntity.ok(Map.of("status", "notified"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/approve-extension
     * Admin approves a pending extension — advances end date
     */
    /**
     * POST /api/admin/bookings/{id}/send-sms
     * Sends a manual SMS to the customer from admin
     */
    /**
     * POST /api/admin/bookings/{id}/create-subscription
     * Creates a weekly Stripe subscription for the customer
     */
    @PostMapping("/api/admin/bookings/{id}/create-subscription")
    public ResponseEntity<?> createSubscription(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role)) return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            com.stripe.Stripe.apiKey = stripeSecretKey;
            double weeklyPrice = Double.parseDouble(body.getOrDefault("weeklyPrice", "0").toString());
            if (weeklyPrice <= 0) return ResponseEntity.badRequest().body(Map.of("error", "Invalid price"));

            String stripeCustomerId = b.getStripeCustomerId();
            if (stripeCustomerId == null || stripeCustomerId.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "No Stripe customer on file"));

            String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel() : "vehicle";

            // Create Stripe product and price
            com.stripe.model.Product product = com.stripe.model.Product.create(
                com.stripe.param.ProductCreateParams.builder()
                    .setName("MCR Weekly Rental — " + vehicleName + " #" + shortId)
                    .build());

            com.stripe.model.Price price = com.stripe.model.Price.create(
                com.stripe.param.PriceCreateParams.builder()
                    .setProduct(product.getId())
                    .setUnitAmount(Math.round(weeklyPrice * 100.0))
                    .setCurrency("usd")
                    .setRecurring(com.stripe.param.PriceCreateParams.Recurring.builder()
                        .setInterval(com.stripe.param.PriceCreateParams.Recurring.Interval.WEEK)
                        .build())
                    .build());

            // Create subscription
            com.stripe.model.Subscription subscription = com.stripe.model.Subscription.create(
                com.stripe.param.SubscriptionCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .addItem(com.stripe.param.SubscriptionCreateParams.Item.builder()
                        .setPrice(price.getId())
                        .build())
                    .putMetadata("bookingId", bookingId)
                    .setCollectionMethod(com.stripe.param.SubscriptionCreateParams.CollectionMethod.CHARGE_AUTOMATICALLY)
                    .build());

            // Save subscription ID on booking
            b.setStripeSubscriptionId(subscription.getId());
            b.setAutoExtend(false); // disable auto-extend since subscription handles it
            b.setRentalType("WEEKLY_SUBSCRIPTION");
            bookingRepo.save(b);

            // Notify customer
            String userEmail = userClient.getUserEmail(b.getUserId());
            String userName  = userClient.getUserName(b.getUserId());
            String userPhone = userClient.getUserPhone(b.getUserId());
            String displayName = userName != null ? userName.split(" ")[0] : "there";

            if (userEmail != null) {
                emailService.sendRawEmail(userEmail,
                    "Weekly Rental Subscription Active — MCR #" + shortId,
                    "<div style='font-family:Arial;padding:20px;max-width:600px;'>"
                    + "<div style='background:#1565C0;padding:20px;text-align:center;'><h1 style='color:white;margin:0;'>MCR Car Rental</h1></div>"
                    + "<div style='padding:24px;'>"
                    + "<h2 style='color:#1565C0;'>🔁 Weekly Subscription Active</h2>"
                    + "<p>Hi " + displayName + ", your weekly rental subscription is now active!</p>"
                    + "<p>You will be automatically charged <strong>$" + String.format("%.2f", weeklyPrice) + "/week</strong> every week.</p>"
                    + "<p>Vehicle: <strong>" + vehicleName + "</strong></p>"
                    + "<p>No more daily invoices — just keep driving!</p>"
                    + "<p>To cancel, contact us at support@drivemcr.com or (469) 215-5413.</p>"
                    + "</div></div>");
            }
            if (userPhone != null && !userPhone.isBlank()) {
                smsService.send(userPhone, "Hi " + displayName + "! Your MCR weekly rental subscription is active — $"
                    + String.format("%.2f", weeklyPrice) + "/week auto-charged. No more daily invoices! Questions? (469) 215-5413");
            }

            return ResponseEntity.ok(Map.of("status", "created", "subscriptionId", subscription.getId(), "weeklyPrice", weeklyPrice));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/cancel-subscription
     */
    @PostMapping("/api/admin/bookings/{id}/cancel-subscription")
    public ResponseEntity<?> cancelSubscription(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdmin(role)) return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            com.stripe.Stripe.apiKey = stripeSecretKey;
            String subId = b.getStripeSubscriptionId();
            if (subId == null || subId.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "No subscription on file"));

            com.stripe.model.Subscription sub = com.stripe.model.Subscription.retrieve(subId);
            sub.cancel();

            b.setStripeSubscriptionId(null);
            b.setRentalType("DAILY");
            b.setAutoExtend(true);
            bookingRepo.save(b);

            return ResponseEntity.ok(Map.of("status", "cancelled"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/send-sms")
    public ResponseEntity<?> sendSmsToCustomer(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String message = body.getOrDefault("message", "").toString().trim();
            if (message.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty"));

            String phone = userClient.getUserPhone(b.getUserId());
            if (phone == null || phone.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "No phone number on file for this customer"));

            boolean sent = smsService.send(phone, message);
            if (!sent)
                return ResponseEntity.status(500).body(Map.of("error", "Failed to send SMS"));

            System.out.println("[AdminBooking] Manual SMS sent to " + phone + " for booking " + bookingId);
            return ResponseEntity.ok(Map.of("status", "sent", "phone", phone));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/trigger-auto-extend")
    public ResponseEntity<?> triggerAutoExtend(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();
        if (!b.isAutoExtend()) return ResponseEntity.badRequest().body(Map.of("error", "autoExtend not enabled"));
        if ("PENDING_PAYMENT".equals(b.getExtensionPaymentStatus())) return ResponseEntity.badRequest().body(Map.of("error", "Extension invoice already pending"));
        if (b.getStripeCustomerId() == null || b.getStripeCustomerId().isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "No Stripe customer on file"));
        try {
            com.stripe.Stripe.apiKey = stripeSecretKey;
            // Use customWeeklyRate if set, otherwise fall back to dailyRate
            double dailyRate;
            double taxAmount;
            double extensionTotal;
            if (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) {
                dailyRate = Math.round((b.getCustomWeeklyRate() / 7.0) * 100.0) / 100.0;
                taxAmount = 0.0;
                extensionTotal = dailyRate;
            } else {
                dailyRate = b.getDailyRate();
                taxAmount = Math.round(dailyRate * (b.getTaxRate() / 100.0) * 100.0) / 100.0;
                extensionTotal = Math.round((dailyRate + taxAmount) * 100.0) / 100.0;
            }
            java.time.Instant newEndDate = b.getEndDate().plus(1, java.time.temporal.ChronoUnit.DAYS);
            String newEndDateStr = newEndDate.toString();
            String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel() : "vehicle";
            java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("MMM d 'at' h:mma z").withZone(java.time.ZoneId.of("America/Chicago"));
            com.stripe.model.Invoice invoice = com.stripe.model.Invoice.create(
                com.stripe.param.InvoiceCreateParams.builder()
                    .setCustomer(b.getStripeCustomerId())
                    .setCollectionMethod(com.stripe.param.InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
                    .setDaysUntilDue(0L)
                    .putMetadata("bookingId", bookingId)
                    .putMetadata("extensionDays", "1")
                    .putMetadata("newEndDate", newEndDateStr)
                    .build());
            com.stripe.model.InvoiceItem.create(
                com.stripe.param.InvoiceItemCreateParams.builder()
                    .setCustomer(b.getStripeCustomerId())
                    .setInvoice(invoice.getId())
                    .setAmount(Math.round(extensionTotal * 100.0))
                    .setCurrency("usd")
                    .setDescription("MCR Car Rental Daily Extension #" + shortId + " (" + vehicleName + ") to " + fmt.format(newEndDate))
                    .build());
            invoice = invoice.finalizeInvoice();
            String invoiceUrl = invoice.getHostedInvoiceUrl();
            b.setPendingExtensionEndDate(newEndDateStr);
            b.setPendingExtensionCost(dailyRate);
            b.setPendingExtensionTax(taxAmount);
            b.setPendingExtensionTotal(extensionTotal);
            b.setExtensionPaymentStatus("PENDING_PAYMENT");
            bookingRepo.save(b);
            String customerPhone = userClient.getUserPhone(b.getUserId());
            String customerName = userClient.getUserName(b.getUserId());
            String firstName = customerName != null ? customerName.split(" ")[0] : "there";
            if (customerPhone != null && !customerPhone.isBlank()) {
                smsService.send(customerPhone, "Hi " + firstName + ", your MCR daily rental invoice of $" + String.format("%.2f", extensionTotal) + " is ready. Tap to pay: " + invoiceUrl);
            }
            emailService.sendRawEmail("support@drivemcr.com",
                "Auto-Extend Triggered Booking #" + shortId + " ($" + String.format("%.2f", extensionTotal) + ")",
                "<div style='font-family:Arial;padding:20px;'><h2>Auto-Extend Invoice Generated</h2><p>Booking #" + shortId + " Customer: " + (customerName != null ? customerName : "") + "</p><p>Amount: $" + String.format("%.2f", extensionTotal) + "</p><p>New end: " + fmt.format(newEndDate) + "</p><p><a href='" + invoiceUrl + "'>Invoice Link</a></p></div>");
            return ResponseEntity.ok(Map.of("status", "triggered", "amount", extensionTotal, "invoiceUrl", invoiceUrl, "newEndDate", newEndDateStr));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/approve-extension")
    public ResponseEntity<?> approveExtension(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        String pendingDate = b.getPendingExtensionEndDate();
        if (pendingDate == null || pendingDate.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "No pending extension to approve"));

        try {
            java.time.Instant newEnd = java.time.Instant.parse(pendingDate);
            b.setEndDate(newEnd);
            if (b.getDailyRate() > 0) {
                int additionalDays = (int) Math.round(b.getPendingExtensionTotal() / b.getDailyRate());
                b.setRentalDays(b.getRentalDays() + additionalDays);
            } else {
                b.setRentalDays(b.getRentalDays() + 1);
            }
            b.setGrandTotal(b.getGrandTotal() + b.getPendingExtensionTotal());
            b.setExtensionPaymentStatus("PAID");
            b.setPendingExtensionEndDate(null);
            b.setPendingExtensionTotal(0);
            b.setPendingExtensionCost(0);
            b.setPendingExtensionTax(0);
            b.setOverdueNoticeSent(false);
            b.setTripEndingNotificationSent(false);
            b.setTripEnding4HrSent(false);
            b.setTripEnding1HrSent(false);
            bookingRepo.save(b);

            // Notify customer
            try {
                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                String userPhone = userClient.getUserPhone(b.getUserId());
                String shortId   = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
                String displayName = userName != null ? userName.split(" ")[0] : "there";
                if (userEmail != null && !userEmail.isBlank()) {
                    emailService.sendRawEmail(userEmail,
                        "Your extension has been approved — Booking #" + shortId,
                        "<div style='font-family:Arial;padding:20px;max-width:600px;'>"
                        + "<div style='background:#1565C0;padding:20px;text-align:center;'><h1 style='color:white;margin:0;'>MCR Car Rental</h1></div>"
                        + "<div style='padding:24px;'>"
                        + "<h2 style='color:#2e7d32;'>✅ Extension Approved!</h2>"
                        + "<p>Hi " + displayName + ", your trip extension has been approved.</p>"
                        + "<p>Your new return date is: <strong>" + java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a z").withZone(java.time.ZoneId.of("America/Chicago")).format(newEnd) + "</strong></p>"
                        + "</div></div>");
                }
                if (userPhone != null && !userPhone.isBlank()) {
                    smsService.send(userPhone, "MCR Car Rental: Your extension has been approved! New return date: "
                        + newEnd.toString().substring(0,10) + ". Questions? (469) 215-5413");
                }
            } catch (Exception notifyEx) {
                System.err.println("[AdminBooking] Failed to notify customer of approval: " + notifyEx.getMessage());
            }

            return ResponseEntity.ok(Map.of("status", "approved", "newEndDate", newEnd.toString()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/admin/bookings/{id}/send-review-request")
    public ResponseEntity<?> sendReviewRequest(@PathVariable("id") String id,
                                                 @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail = userClient.getUserEmail(b.getUserId());
            if (userEmail == null || userEmail.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "Customer email not found"));
            String userName = userClient.getUserName(b.getUserId());
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";
            emailService.sendReviewRequest(userEmail, userName, b.getId(), vehicleName, b.getVehicleId());
            return ResponseEntity.ok(Map.of("status", "sent", "to", userEmail));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    private String shortId(String id) {
        if (id == null || id.length() < 8) return id;
        return id.substring(id.length() - 8).toUpperCase();
    }

    /**
     * GET /api/admin/bookings/{id}/contracts/debug
     */
    @GetMapping("/api/admin/bookings/{id}/contracts/debug")
    public ResponseEntity<?> debugContracts(@PathVariable("id") String bookingId) {
        List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
        List<Map<String, Object>> result = contracts.stream().map(c -> {
            Map<String, Object> m = new java.util.HashMap<>();
            m.put("contractId",  c.getId());
            m.put("status",      c.getStatus());
            m.put("signingToken", c.getSigningToken());
            m.put("signingUrl",  c.getSigningToken() != null ? baseUrl + "/sign-contract/" + c.getSigningToken() : null);
            m.put("sentAt",      c.getSentAt());
            m.put("renterEmail", c.getRenterEmail());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    /**
     * POST /api/admin/bookings/manual
     */
    @PostMapping("/api/admin/bookings/manual")
    public ResponseEntity<?> createManualBooking(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestHeader(value = "X-User-Id",   required = false) String adminId,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        try {
            Booking b = new Booking();
            b.setUserId(body.getOrDefault("userId", "").toString());
            b.setVehicleId(body.getOrDefault("vehicleId", "").toString());
            String startStr   = body.get("startDate").toString();
            String endStr     = body.get("endDate").toString();
            String pickupTime = body.getOrDefault("pickupTime", "10:00").toString();
            String dropoffTime2 = body.getOrDefault("dropoffTime", "18:00").toString();

            // Incorporate pickup/dropoff times into start/end dates
            if (!startStr.contains("T")) {
                try {
                    String[] pt = pickupTime.split(":");
                    int ph = Integer.parseInt(pt[0]), pm = Integer.parseInt(pt[1]);
                    // Convert CST to UTC (CST = UTC-6, CDT = UTC-5; use UTC-5 for CDT)
                    int utcH = (ph + 5) % 24;
                    startStr = startStr + String.format("T%02d:%02d:00Z", utcH, pm);
                } catch (Exception ex) { startStr = startStr + "T17:00:00Z"; }
            }
            if (!endStr.contains("T")) {
                try {
                    String[] dt = dropoffTime2.split(":");
                    int dh = Integer.parseInt(dt[0]), dm = Integer.parseInt(dt[1]);
                    int utcH = (dh + 5) % 24;
                    // If dropoff is midnight or after, it spills to next day
                    boolean nextDay = (dh + 5) >= 24;
                    if (nextDay) {
                        java.time.LocalDate endD = java.time.LocalDate.parse(endStr).plusDays(1);
                        endStr = endD.toString() + String.format("T%02d:%02d:00Z", utcH, dm);
                    } else {
                        endStr = endStr + String.format("T%02d:%02d:00Z", utcH, dm);
                    }
                } catch (Exception ex) { endStr = endStr + "T23:00:00Z"; }
            }
            b.setStartDate(Instant.parse(startStr));
            b.setEndDate(Instant.parse(endStr));
            b.setPickupTime(pickupTime);
            b.setDropoffTime(dropoffTime2);
            b.setRentalType(body.getOrDefault("rentalType", "DAILY").toString());
            b.setMileageOption(body.getOrDefault("mileageOption", "UNLIMITED").toString());
            b.setRideshareBooking(Boolean.parseBoolean(body.getOrDefault("rideshareBooking","false").toString()));
            b.setStatus("CONFIRMED");
            b.setRiskScore(0);
            b.setRiskBucket("LOW");

            if (body.containsKey("dailyRate"))    b.setDailyRate(Double.parseDouble(body.get("dailyRate").toString()));
            if (body.containsKey("totalPrice"))   b.setTotalPrice(Double.parseDouble(body.get("totalPrice").toString()));
            if (body.containsKey("depositAmount")) b.setDepositAmount(Double.parseDouble(body.get("depositAmount").toString()));

            long days = java.time.Duration.between(b.getStartDate(), b.getEndDate()).toDays();
            b.setRentalDays((int) Math.max(1, days));

            if (b.getDailyRate() > 0 && b.getTotalPrice() == 0)
                b.setTotalPrice(b.getDailyRate() * b.getRentalDays());

            double tax = Math.round((b.getTotalPrice() * 0.0825) * 100.0) / 100.0;
            b.setTaxAmount(tax);
            b.setTaxRate(8.25);
            b.setGrandTotal(b.getTotalPrice() + tax);

            if (b.getDepositAmount() == 0)
                b.setDepositAmount(Math.max(100.0, b.getGrandTotal() * 0.20));

            b.setInsuranceCheckInStatus("INSURANCE_PENDING");
            bookingRepo.save(b);
            System.out.println("[AdminBooking] Manual booking created by " + adminId + " for user " + b.getUserId());

            // Send booking confirmation email to customer
            try {
                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                if (userEmail != null && !userEmail.isBlank()) {
                    String shortId     = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
                    String displayName = userName != null ? userName.split(" ")[0] : "there";
                    VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                    String vehicleName = vehicle != null
                        ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                        : "your vehicle";
                    emailService.sendRawEmail(userEmail,
                        "Your MCR Car Rental Booking is Confirmed! #" + shortId,
                        "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                        "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                        "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                        "<div style='padding:32px;background:#f9f9f9;'>" +
                        "<h2 style='color:#1565C0;margin-top:0;'>Booking Confirmed!</h2>" +
                        "<p>Hi " + displayName + ",</p>" +
                        "<p>Your booking has been created. Please log in to your dashboard to complete your booking by paying your security deposit.</p>" +
                        "<div style='background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #e0e0e0;'>" +
                        "<table style='width:100%;border-collapse:collapse;'>" +
                        "<tr><td style='padding:8px;color:#666;'>Booking ID</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Pickup</td><td style='padding:8px;'>" + (b.getPickupTime() != null ? b.getPickupTime() : "") + " · 900 S Preston Rd, Prosper TX</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Total</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", b.getGrandTotal()) + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Deposit Due</td><td style='padding:8px;font-weight:bold;color:#e65100;'>$" + String.format("%.2f", b.getDepositAmount()) + "</td></tr>" +
                        "</table></div>" +
                        "<div style='text-align:center;margin:24px 0;'>" +
                        "<a href='https://drivemcr.com/dashboard' style='background:#1565C0;color:white;padding:14px 32px;text-decoration:none;border-radius:8px;font-weight:bold;font-size:15px;display:inline-block;'>Pay Deposit & View Booking →</a>" +
                        "</div>" +
                        "<p style='color:#666;font-size:13px;'>Questions? Call <a href='tel:+14692155413'>(469) 215-5413</a> or email <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                        "</div></div>");
                    System.out.println("[AdminBooking] Confirmation email sent to " + userEmail);
                    try {
                        String cp = userClient.getUserPhone(b.getUserId());
                        if (cp != null && !cp.isBlank())
                            smsService.send(cp, "Hi " + displayName + ", your MCR booking #" + shortId + " is confirmed! " + vehicleName + " pickup " + (b.getStartDate() != null ? b.getStartDate().toString().substring(0,10) : "") + " at " + (b.getPickupTime() != null ? b.getPickupTime() : "") + ". Pay deposit: drivemcr.com/dashboard. Questions? (469) 215-5413");
                    } catch (Exception sx) { System.err.println("[AdminBooking] SMS failed: " + sx.getMessage()); }
                }
            } catch (Exception emailEx) {
                System.err.println("[AdminBooking] Failed to send confirmation email: " + emailEx.getMessage());
            }

            return ResponseEntity.ok(Map.of(
                "bookingId", b.getId(),
                "status",    "CONFIRMED",
                "message",   "Manual booking created successfully"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/contract/generate
     */
    @PostMapping("/api/admin/bookings/{id}/contract/generate")
    public ResponseEntity<?> generateContract(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestHeader(value = "X-User-Id",   required = false) String adminId,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> bookingOpt = bookingRepo.findById(bookingId);
        if (bookingOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bookingOpt.get();

        RentalContract c = new RentalContract();
        c.setBookingId(bookingId);
        c.setUserId(b.getUserId());
        c.setVehicleId(b.getVehicleId());
        c.setVehicleName(body.getOrDefault("vehicleName", "").toString());
        c.setRenterName(body.getOrDefault("renterName", "").toString());
        c.setRenterEmail(body.getOrDefault("renterEmail", "").toString());
        c.setRenterPhone(body.getOrDefault("renterPhone", "").toString());
        c.setRenterLicenseNumber(body.getOrDefault("renterLicenseNumber", "").toString());
        c.setRenterLicenseState(body.getOrDefault("renterLicenseState", "").toString());
        c.setStartDate(b.getStartDate().toString());
        c.setEndDate(b.getEndDate().toString());
        c.setPickupTime(b.getPickupTime());
        c.setDropoffTime(b.getDropoffTime());
        c.setDailyRate(b.getDailyRate());

        double customTotal = body.containsKey("customTotal") && Double.parseDouble(body.get("customTotal").toString()) > 0
            ? Double.parseDouble(body.get("customTotal").toString())
            : b.getGrandTotal();
        c.setTotalAmount(customTotal);

        double syncCash = body.containsKey("cashPaid") ? Double.parseDouble(body.getOrDefault("cashPaid","0").toString()) : 0;
        double syncCard = body.containsKey("cardPaid") ? Double.parseDouble(body.getOrDefault("cardPaid","0").toString()) : 0;
        if (body.containsKey("customTotal") && Double.parseDouble(body.get("customTotal").toString()) > 0) {
            b.setGrandTotal(customTotal);
            b.setRentalCashPaid(syncCash);
            b.setRentalCardPaid(syncCard);
            bookingRepo.save(b);
        }

        c.setDepositAmount(b.getDepositAmount());
        c.setMileageOption(b.getMileageOption());
        c.setMilesPerDay(b.getMilesPerDay());
        c.setExtraMileRate(b.getExtraMileRate() != null ? b.getExtraMileRate() : 0);
        c.setRideshareAllowed(b.isRideshareBooking());
        c.setSpecialTerms(body.getOrDefault("specialTerms", "").toString());
        c.setGeneratedBy(adminId);

        double cashPaid = body.containsKey("cashPaid") ? Double.parseDouble(body.get("cashPaid").toString()) : 0;
        double cardPaid = body.containsKey("cardPaid") ? Double.parseDouble(body.get("cardPaid").toString()) : 0;
        c.setCashPaid(cashPaid);
        c.setCardPaid(cardPaid);
        c.setBalanceDue(Math.max(0, customTotal - cashPaid - cardPaid));

        contractRepo.save(c);
        String signingUrl = contractService.generateSigningToken(c);

        return ResponseEntity.ok(Map.of(
            "contractId", c.getId(),
            "signingUrl", signingUrl,
            "status",     "PENDING_SIGNATURE",
            "message",    "Contract generated. Send the signing URL to the customer."
        ));
    }

    /**
     * GET /api/admin/bookings/{id}/contract
     */
    @GetMapping("/api/admin/bookings/{id}/contract")
    public ResponseEntity<?> getContract(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        List<RentalContract> contractsForView = contractRepo.findByBookingId(bookingId);
        contractsForView.forEach(this::refreshContractMoney);
        return ResponseEntity.ok(contractsForView);
    }

    // CONTRACT_MONEY_REFRESH: show money from the booking (display only, not saved)
    private void refreshContractMoney(RentalContract c) {
        if (c == null || c.getBookingId() == null) return;
        bookingRepo.findById(c.getBookingId()).ifPresent(b -> {
            c.setTotalAmount(b.getGrandTotal());
            c.setCashPaid(b.getRentalCashPaid());
            c.setCardPaid(b.getRentalCardPaid());
            c.setBalanceDue(Math.max(0, b.getGrandTotal() - b.getRentalCashPaid() - b.getRentalCardPaid()));
        });
    }

    /**
     * GET /api/contracts/sign/{token} — PUBLIC
     */
    @GetMapping("/api/contracts/sign/{token}")
    public ResponseEntity<?> getContractForSigning(@PathVariable("token") String token) {
        return contractRepo.findBySigningToken(token)
            .map(c -> {
                refreshContractMoney(c);
                if ("SIGNED".equals(c.getStatus()))
                    return ResponseEntity.ok(Map.of("status", "already_signed", "contract", c));
                String html = contractService.generateContractHtml(c);
                return ResponseEntity.ok(Map.of("status", "pending", "contract", c, "html", html));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * POST /api/contracts/sign/{token} — PUBLIC
     */
    @PostMapping("/api/contracts/sign/{token}")
    public ResponseEntity<?> submitSignature(
            @PathVariable("token") String token,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {

        return contractRepo.findBySigningToken(token)
            .map(c -> {
                if ("SIGNED".equals(c.getStatus()))
                    return ResponseEntity.badRequest().body(Map.of("error", "Already signed"));

                c.setSignedName(body.getOrDefault("signedName", "").toString());
                c.setSignatureData(body.getOrDefault("signatureData", "").toString());
                c.setSignerIp(request.getRemoteAddr());
                c.setSignerUserAgent(request.getHeader("User-Agent"));
                c.setSignedAt(Instant.now());
                c.setStatus("SIGNED");
                c.setUpdatedAt(Instant.now());
                contractRepo.save(c);

                System.out.println("[Contract] Signed by " + c.getSignedName() + " for booking " + c.getBookingId());

                try {
                    String shortId  = c.getBookingId().substring(Math.max(0, c.getBookingId().length()-8)).toUpperCase();
                    String signedAt = c.getSignedAt().toString().substring(0, 19).replace("T", " ") + " UTC";

                    emailService.sendRawEmail("support@drivemcr.com",
                        "✅ Contract Signed — Booking #" + shortId,
                        "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                        "<h2 style='color:#2e7d32;'>✅ Contract Signed</h2>" +
                        "<table style='width:100%;border-collapse:collapse;'>" +
                        "<tr><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Renter</td><td style='padding:8px;'>" + c.getSignedName() + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + c.getVehicleName() + "</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Signed At</td><td style='padding:8px;'>" + signedAt + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Signer IP</td><td style='padding:8px;'>" + c.getSignerIp() + "</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Total</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", c.getTotalAmount()) + "</td></tr>" +
                        "</table>" +
                        "<div style='margin-top:20px;'>" +
                        "<a href='https://drivemcr.com/admin/bookings/" + c.getBookingId() + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Booking</a>" +
                        "</div></div>");

                    String customerEmail = userClient.getUserEmail(c.getUserId());
                    if (customerEmail != null) {
                        emailService.sendRawEmail(customerEmail,
                            "Your Signed Rental Agreement — MCR Car Rental",
                            "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                            "<h2 style='color:#1976d2;'>Your Rental Agreement is Complete</h2>" +
                            "<p>Dear " + c.getRenterName() + ",</p>" +
                            "<p>Thank you for signing your rental agreement for <strong>" + c.getVehicleName() + "</strong>.</p>" +
                            "<table style='width:100%;border-collapse:collapse;margin:16px 0;'>" +
                            "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                            "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + c.getVehicleName() + "</td></tr>" +
                            "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Rental Period</td><td style='padding:8px;'>" + c.getStartDate() + " → " + c.getEndDate() + "</td></tr>" +
                            "<tr><td style='padding:8px;color:#666;'>Total</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", c.getTotalAmount()) + "</td></tr>" +
                            "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Signed At</td><td style='padding:8px;'>" + signedAt + "</td></tr>" +
                            "</table>" +
                            "<p>Please keep this email as confirmation of your signed agreement. Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> with any questions.</p>" +
                            "<p>Thank you for choosing MCR Car Rental!</p>" +
                            "</div>");
                    }
                } catch (Exception e) {
                    System.err.println("[Contract] Email error after signing: " + e.getMessage());
                }

                return ResponseEntity.ok(Map.of(
                    "status",   "signed",
                    "message",  "Contract signed successfully. You will receive a copy by email.",
                    "signedAt", c.getSignedAt().toString()
                ));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * POST /api/admin/bookings/{id}/payments/record
     */
    @PostMapping("/api/admin/bookings/{id}/payments/record")
    public ResponseEntity<?> recordPayment(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
        String type   = body.getOrDefault("type", "CASH").toString();
        double amount = Double.parseDouble(body.getOrDefault("amount", "0").toString());

        if (!contracts.isEmpty()) {
            RentalContract c = contracts.get(contracts.size() - 1);
            // CONTRACT_SYNC_FROM_BOOKING: take the totals from the booking so the summary matches the ledger
            var bkForContract = bookingRepo.findById(bookingId).orElse(null);
            if (bkForContract != null) {
                boolean isCashPay = "CASH".equalsIgnoreCase(type);
                double newCash = bkForContract.getRentalCashPaid() + (isCashPay ? amount : 0);
                double newCard = bkForContract.getRentalCardPaid() + (isCashPay ? 0 : amount);
                c.setTotalAmount(bkForContract.getGrandTotal());
                c.setCashPaid(newCash);
                c.setCardPaid(newCard);
                c.setBalanceDue(Math.max(0, bkForContract.getGrandTotal() - newCash - newCard));
            } else {
                if ("CASH".equals(type)) c.setCashPaid(c.getCashPaid() + amount);
                else                      c.setCardPaid(c.getCardPaid() + amount);
                c.setBalanceDue(Math.max(0, c.getTotalAmount() - c.getCashPaid() - c.getCardPaid()));
            }
            List<String> notes = c.getPaymentNotes() != null ? new ArrayList<>(c.getPaymentNotes()) : new ArrayList<>();
            notes.add(type + " $" + amount
                + (body.containsKey("reference") ? " ref:" + body.get("reference") : "")
                + (body.containsKey("notes") ? " — " + body.get("notes") : "")
                + " [" + Instant.now() + "]");
            c.setPaymentNotes(notes);
            c.setUpdatedAt(Instant.now());
            contractRepo.save(c);
        }

        // Also update booking payment fields so Payment Ledger reflects correctly
        bookingRepo.findById(bookingId).ifPresent(b -> {
            if ("CASH".equalsIgnoreCase(type)) {
                b.setRentalCashPaid(b.getRentalCashPaid() + amount);
            } else {
                b.setRentalCardPaid(b.getRentalCardPaid() + amount);
            }
            double totalPaid = b.getRentalCardPaid() + b.getRentalCashPaid();
            if (totalPaid >= b.getGrandTotal() - 0.01) {
                b.setRentalFeeCollected(true);
            }
            bookingRepo.save(b);
            System.out.println("[AdminBooking] Payment recorded on booking " + bookingId + " type=" + type + " amount=" + amount);
        });

        return ResponseEntity.ok(Map.of("status", "recorded", "message", "Payment recorded successfully"));
    }

    /**
     * POST /api/admin/bookings/{id}/photos
     */
    @PostMapping(value = "/api/admin/bookings/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadPhotos(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "notes", required = false) String notes) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        try {
            List<String> urls = new ArrayList<>();
            for (MultipartFile f : files) {
                String url = s3.upload(f, "pretrip/" + bookingId);
                urls.add(url);
            }

            List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
            if (!contracts.isEmpty()) {
                RentalContract c = contracts.get(contracts.size() - 1);
                List<String> existing = c.getPreTripPhotoUrls() != null
                    ? new ArrayList<>(c.getPreTripPhotoUrls()) : new ArrayList<>();
                existing.addAll(urls);
                c.setPreTripPhotoUrls(existing);
                if (notes != null) c.setPreTripNotes(notes);
                c.setPreTripCompletedAt(Instant.now());
                c.setUpdatedAt(Instant.now());
                contractRepo.save(c);
            }

            return ResponseEntity.ok(Map.of("uploaded", urls.size(), "urls", urls));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /api/admin/bookings/{id}/photos
     */
    @GetMapping("/api/admin/bookings/{id}/photos")
    public ResponseEntity<?> getPhotos(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
        if (contracts.isEmpty()) return ResponseEntity.ok(Map.of("photos", List.of()));

        RentalContract c = contracts.get(contracts.size() - 1);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("photos",      c.getPreTripPhotoUrls() != null ? c.getPreTripPhotoUrls() : List.of());
        result.put("notes",       c.getPreTripNotes() != null ? c.getPreTripNotes() : "");
        result.put("completedAt", c.getPreTripCompletedAt() != null ? c.getPreTripCompletedAt().toString() : "");
        return ResponseEntity.ok(result);
    }

    /**
     * POST /api/admin/bookings/{id}/id-verify
     */
    @PostMapping("/api/admin/bookings/{id}/id-verify")
    public ResponseEntity<?> linkIdVerification(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
        if (contracts.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "No contract found for this booking"));

        RentalContract c = contracts.get(contracts.size() - 1);
        c.setStripeVerificationSessionId(body.getOrDefault("sessionId", "").toString());
        c.setStripeVerificationStatus(body.getOrDefault("status", "verified").toString());
        c.setStripeVerifiedAt(Instant.now());
        c.setUpdatedAt(Instant.now());
        contractRepo.save(c);

        String verifStatus = body.getOrDefault("status", "verified").toString().toUpperCase();
        TripAudit audit = tripAuditRepo.findByBookingId(bookingId).orElseGet(() -> {
            TripAudit a = new TripAudit();
            a.setBookingId(bookingId);
            return a;
        });
        audit.setIdentityStatus("VERIFIED".equals(verifStatus) ? "VERIFIED" : verifStatus);
        audit.setStripeVerificationId(body.getOrDefault("sessionId", "").toString());
        tripAuditRepo.save(audit);

        return ResponseEntity.ok(Map.of("status", "linked", "verificationStatus", c.getStripeVerificationStatus()));
    }

    @GetMapping(value = "/api/admin/bookings/{id}/contract/html", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> getContractHtml(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body("<p>Admin required</p>");

        List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
        if (contracts.isEmpty()) return ResponseEntity.notFound().build();

        RentalContract c = contracts.get(contracts.size() - 1);
        refreshContractMoney(c);
        return ResponseEntity.ok(contractService.generateContractHtml(c));
    }

    /**
     * POST /api/admin/bookings/{id}/contract/send
     */
    @PostMapping("/api/admin/bookings/{id}/contract/send")
    public ResponseEntity<?> sendContract(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        List<RentalContract> contracts = contractRepo.findByBookingId(bookingId);
        if (contracts.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "No contract found"));

        RentalContract c    = contracts.get(contracts.size() - 1);
        boolean alreadySigned = Boolean.parseBoolean(body.getOrDefault("alreadySigned", "false").toString());
        String email          = body.getOrDefault("renterEmail", c.getRenterEmail()).toString();
        String contractHtml   = contractService.generateContractHtml(c);
        String signingLink    = c.getSigningToken() != null ? baseUrl + "/sign-contract/" + c.getSigningToken() : "";
        String subject        = alreadySigned
            ? "MCR Car Rental — Your Rental Agreement (Receipt)"
            : "MCR Car Rental — Please Sign Your Rental Agreement";

        String customerBody = alreadySigned
            ? "<p>Dear " + c.getRenterName() + ",</p><p>Please find your rental agreement for <strong>" + c.getVehicleName() + "</strong> for informational reference. You have already signed this agreement.</p><p>Total: $" + String.format("%.2f", c.getTotalAmount()) + " | Deposit: $" + String.format("%.2f", c.getDepositAmount()) + "</p><p>Thank you for choosing MCR Car Rental!</p><hr/>" + contractHtml
            : "<p>Dear " + c.getRenterName() + ",</p><p>Please review and sign your rental agreement for <strong>" + c.getVehicleName() + "</strong>.</p><p><a href='" + signingLink + "' style='background:#1976d2;color:white;padding:12px 24px;border-radius:6px;text-decoration:none;font-weight:bold;'>Click Here to Sign</a></p><p>Or copy: " + signingLink + "</p><hr/>" + contractHtml;

        String adminBody = "<p>Contract " + (alreadySigned ? "receipt" : "signing link") + " sent to: " + email + "</p><p>Booking: #" + shortId(bookingId) + " | Vehicle: " + c.getVehicleName() + " | Renter: " + c.getRenterName() + " | Total: $" + String.format("%.2f", c.getTotalAmount()) + "</p>" + (alreadySigned ? "<p>Customer signed offline.</p>" : "<p>Signing link: " + signingLink + "</p>");

        if (alreadySigned) {
            c.setStatus("SIGNED_OFFLINE");
            c.setSignedName(c.getRenterName());
            c.setSignedAt(Instant.now());
            c.setUpdatedAt(Instant.now());
            contractRepo.save(c);
            contractHtml  = contractService.generateContractHtml(c);
            customerBody  = "<p>Dear " + c.getRenterName() + ",</p><p>Please find your rental agreement for <strong>" + c.getVehicleName() + "</strong> for informational reference. You have already signed this agreement.</p><p>Total: $" + String.format("%.2f", c.getTotalAmount()) + " | Deposit: $" + String.format("%.2f", c.getDepositAmount()) + "</p><p>Thank you for choosing MCR Car Rental!</p><hr/>" + contractHtml;
            adminBody     = "<p>Contract receipt sent to: " + email + "</p><p>Booking: #" + shortId(bookingId) + " | Vehicle: " + c.getVehicleName() + " | Renter: " + c.getRenterName() + " | Total: $" + String.format("%.2f", c.getTotalAmount()) + "</p><p>Customer signed offline (DocuSign).</p><hr/>" + contractHtml;
        }

        try {
            emailService.sendRawEmail(email, subject, customerBody);
            emailService.sendRawEmail(null, "[MCR Admin] " + subject, adminBody);
            c.setSentAt(Instant.now());
            contractRepo.save(c);
            return ResponseEntity.ok(Map.of("status", "sent", "email", email, "message", "Contract emailed to customer and admin."));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of("status", "email_failed", "signingUrl", signingLink, "message", "Email failed: " + e.getMessage()));
        }
    }

    /**
     * PUT /api/admin/bookings/{id}/dates
     */
    @PutMapping("/api/admin/bookings/{id}/dates")
    public ResponseEntity<?> updateBookingDates(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        return bookingRepo.findById(bookingId).map(b -> {
            try {
                if (body.containsKey("startDate")) {
                    String s = body.get("startDate").toString();
                    if (!s.contains("T")) s = s + "T17:00:00Z";
                    b.setStartDate(Instant.parse(s));
                }
                if (body.containsKey("endDate")) {
                    String e = body.get("endDate").toString();
                    if (!e.contains("T")) e = e + "T17:00:00Z";
                    b.setEndDate(Instant.parse(e));
                }
                if (body.containsKey("pickupTime"))  b.setPickupTime(body.get("pickupTime").toString());
                if (body.containsKey("dropoffTime")) b.setDropoffTime(body.get("dropoffTime").toString());
                long days = java.time.Duration.between(b.getStartDate(), b.getEndDate()).toDays();
                b.setRentalDays((int) Math.max(1, days));
                bookingRepo.save(b);
                return ResponseEntity.ok(Map.of("status", "updated",
                    "startDate", b.getStartDate().toString(),
                    "endDate",   b.getEndDate().toString()));
            } catch (Exception e) {
                return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
            }
        }).orElse(ResponseEntity.notFound().build());
    }

    /**
     * POST /api/bookings/{id}/cash-payment
     */
    @PostMapping("/api/bookings/{id}/cash-payment")
    public ResponseEntity<?> cashPaymentIntent(
            @PathVariable("id") String bookingId,
            @RequestBody Map<String, Object> body) {
        double amount = Double.parseDouble(body.getOrDefault("amount", "0").toString());
        String method = body.getOrDefault("method", "CASH").toString();
        System.out.println("[Booking] Cash payment intent: $" + amount + " method=" + method + " booking=" + bookingId);
        return ResponseEntity.ok(Map.of("status", "recorded", "amount", amount, "method", method,
            "message", "Cash payment intent recorded. Admin will confirm receipt."));
    }

    /**
     * POST /api/admin/bookings/{id}/additional-charges
     */
    @PostMapping("/api/admin/bookings/{id}/additional-charges")
    public ResponseEntity<?> addAdditionalCharge(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestHeader(value = "X-User-Id",   required = false) String adminId,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        String chargeType  = body.getOrDefault("chargeType", "OTHER").toString();
        String description = body.getOrDefault("description", "").toString();
        double amount;
        try {
            amount = Double.parseDouble(body.getOrDefault("amount", "0").toString());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid amount"));
        }
        if (amount <= 0)
            return ResponseEntity.badRequest().body(Map.of("error", "Amount must be greater than 0"));

        String notes = body.getOrDefault("notes", "").toString();

        try {
            com.stripe.Stripe.apiKey = stripeSecretKey;

            AdditionalCharge charge = new AdditionalCharge();
            charge.setBookingId(id);
            charge.setVehicleId(b.getVehicleId());
            charge.setUserId(b.getUserId());
            charge.setChargeType(chargeType);
            charge.setDescription(description);
            charge.setAmount(amount);
            charge.setNotes(notes);
            charge.setCreatedBy(adminId);
            charge.setCreatedAt(java.time.Instant.now());

            String userEmail   = userClient.getUserEmail(b.getUserId());
            String userName    = userClient.getUserName(b.getUserId());
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";

            String paymentMethodId = b.getStripePaymentMethodId();
            String customerId      = b.getStripeCustomerId();

            if (paymentMethodId != null && !paymentMethodId.isBlank()
                    && customerId != null && !customerId.isBlank()) {
                com.stripe.param.PaymentIntentCreateParams params =
                    com.stripe.param.PaymentIntentCreateParams.builder()
                        .setAmount(Math.round(amount * 100.0))
                        .setCurrency("usd")
                        .setCustomer(customerId)
                        .setPaymentMethod(paymentMethodId)
                        .setConfirm(true)
                        .setOffSession(true)
                        .putMetadata("bookingId", id)
                        .putMetadata("chargeType", chargeType)
                        .build();

                com.stripe.model.PaymentIntent intent =
                    com.stripe.model.PaymentIntent.create(params);
                charge.setStatus("AUTO_CHARGED");
                charge.setPaymentIntentId(intent.getId());
                charge.setPaidAt(java.time.Instant.now());
                additionalChargeRepo.save(charge);

                if (userEmail != null)
                    emailService.sendAdditionalCharge(
                        userEmail, userName, id, vehicleName, chargeType, description, amount, null);

                return ResponseEntity.ok(Map.of(
                    "status",          "auto_charged",
                    "paymentIntentId", intent.getId(),
                    "amount",          amount));
            } else {
                Product product = Product.create(
                    ProductCreateParams.builder()
                        .setName("MCR Rental Charge — " + chargeType.replace("_", " ") +
                                 " (Booking #" + id.substring(Math.max(0, id.length()-8)).toUpperCase() + ")")
                        .build());
                Price price = Price.create(
                    PriceCreateParams.builder()
                        .setProduct(product.getId())
                        .setUnitAmount(Math.round(amount * 100.0))
                        .setCurrency("usd")
                        .build());
                PaymentLink link = PaymentLink.create(
                    PaymentLinkCreateParams.builder()
                        .addLineItem(PaymentLinkCreateParams.LineItem.builder()
                            .setPrice(price.getId()).setQuantity(1L).build())
                        .putMetadata("bookingId", id)
                        .putMetadata("chargeType", chargeType)
                        .build());

                charge.setStatus("PENDING");
                charge.setPaymentLinkUrl(link.getUrl());
                charge.setPaymentLinkId(link.getId());
                additionalChargeRepo.save(charge);

                if (userEmail != null)
                    emailService.sendAdditionalCharge(
                        userEmail, userName, id, vehicleName, chargeType, description, amount, link.getUrl());

                return ResponseEntity.ok(Map.of(
                    "status",         "payment_link_sent",
                    "paymentLinkUrl", link.getUrl(),
                    "amount",         amount));
            }
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * GET /api/admin/bookings/{id}/additional-charges
     */
    @GetMapping("/api/admin/bookings/{id}/additional-charges")
    public ResponseEntity<?> getAdditionalCharges(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        return ResponseEntity.ok(additionalChargeRepo.findByBookingId(id));
    }

    /**
     * PATCH /api/admin/bookings/{id}/deposit
     */
    @PatchMapping("/api/admin/bookings/{id}/deposit")
    public ResponseEntity<?> updateDeposit(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            double newDeposit = Double.parseDouble(body.getOrDefault("depositAmount", "100").toString());
            b.setDepositAmount(newDeposit);
            bookingRepo.save(b);
            return ResponseEntity.ok(Map.of("status", "updated", "bookingId", id, "depositAmount", newDeposit));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid deposit amount"));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/resend-confirmation
     */
    @PostMapping("/api/admin/bookings/{id}/resend-confirmation")
    public ResponseEntity<?> resendConfirmation(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdmin(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));

        Optional<Booking> opt = bookingRepo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        try {
            String userEmail   = userClient.getUserEmail(b.getUserId());
            String userName    = userClient.getUserName(b.getUserId());
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";
            String vehicleMake  = vehicle != null ? vehicle.getMake()  : "";
            String vehicleModel = vehicle != null ? vehicle.getModel() : "";
            int    vehicleYear  = vehicle != null ? vehicle.getYear()  : 0;

            emailService.sendBookingConfirmed(
                userEmail, id, vehicleName,
                b.getStartDate(), b.getEndDate(),
                b.getGrandTotal(), b.getDepositAmount(),
                userName, "", vehicleMake, vehicleModel, vehicleYear, b);

            return ResponseEntity.ok(Map.of("status", "sent", "email", userEmail));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/admin/bookings/{id}/resend-extension-email
     */
    @PostMapping("/{id}/resend-extension-email")
    public ResponseEntity<?> resendExtensionEmail(@PathVariable("id") String id) {
        return bookingRepo.findById(id).map(b -> {
            if (!"PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()))
                return ResponseEntity.badRequest().body(Map.of("error", "No pending payment extension"));
            try {
                String userEmail   = userClient.getUserEmail(b.getUserId());
                String userName    = userClient.getUserName(b.getUserId());
                String userPhone   = userClient.getUserPhone(b.getUserId());
                VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
                int    vehicleYear = vehicle != null ? vehicle.getYear() : 0;
                java.time.Instant newEnd = java.time.Instant.parse(b.getPendingExtensionEndDate());
                emailService.sendExtensionPaymentRequest(
                    userEmail, b.getId(), vehicleName, newEnd,
                    b.getPendingExtensionTotal(), b.getPendingExtensionCost(), b.getPendingExtensionTax(),
                    userName, userPhone,
                    vehicle != null ? vehicle.getMake()  : "",
                    vehicle != null ? vehicle.getModel() : "",
                    vehicleYear, b);
                return ResponseEntity.ok(Map.of("status", "sent"));
            } catch (Exception e) {
                return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
            }
        }).orElse(ResponseEntity.notFound().build());
    }

    private boolean isAdmin(String role) {
        return "ADMIN".equals(role) || "DELEGATE_MANAGER".equals(role) || "DELEGATE_FINANCIAL".equals(role);
    }
}
