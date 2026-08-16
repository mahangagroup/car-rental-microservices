package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.*;
import com.mcr.rental.booking.repo.*;
import com.stripe.Stripe;
import com.stripe.model.identity.VerificationSession;
import com.stripe.param.identity.VerificationSessionCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.mcr.rental.booking.service.S3UploadService;

import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/bookings/{bookingId}/audit")
public class TripAuditController {

    @Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${app.base-url:http://localhost:5173}")
    private String baseUrl;

    private final TripAuditRepository   auditRepo;
    private final BookingRepository     bookingRepo;
    private final TripMessageRepository messageRepo;
    private final S3UploadService       s3;
    private final com.mcr.rental.booking.client.UserClient userClient;
    private final com.mcr.rental.booking.service.BookingEmailService emailService;
    private final com.mcr.rental.booking.repo.NotificationRepository notifRepo;

    public TripAuditController(TripAuditRepository auditRepo,
                                BookingRepository bookingRepo,
                                TripMessageRepository messageRepo,
                                S3UploadService s3,
                                com.mcr.rental.booking.client.UserClient userClient,
                                com.mcr.rental.booking.service.BookingEmailService emailService,
                                com.mcr.rental.booking.repo.NotificationRepository notifRepo) {
        this.auditRepo    = auditRepo;
        this.bookingRepo  = bookingRepo;
        this.messageRepo  = messageRepo;
        this.s3           = s3;
        this.userClient   = userClient;
        this.emailService = emailService;
        this.notifRepo    = notifRepo;
    }

    @PostConstruct
    public void init() { Stripe.apiKey = stripeSecretKey; }

    // ── Get or create audit ─────────────────────────────────────────────────
    @GetMapping
    public ResponseEntity<?> getAudit(@PathVariable("bookingId") String bookingId) {
        TripAudit audit = auditRepo.findByBookingId(bookingId).orElseGet(() -> {
            Optional<Booking> b = bookingRepo.findById(bookingId);
            if (b.isEmpty()) return null;
            TripAudit a = new TripAudit();
            a.setBookingId(bookingId);
            a.setUserId(b.get().getUserId());
            a.setVehicleId(b.get().getVehicleId());
            a.setIdentityStatus("PENDING");
            a.setCheckinStatus("PENDING");
            a.setCheckoutStatus("PENDING");
            return auditRepo.save(a);
        });
        if (audit == null) return ResponseEntity.notFound().build();

        // Auto-update checkin status based on booking start time
        if ("PENDING".equals(audit.getCheckinStatus())) {
            bookingRepo.findById(bookingId).ifPresent(b -> {
                if (b.getStartDate() != null && Instant.now().isAfter(b.getStartDate())) {
                    audit.setCheckinStatus("READY");
                    auditRepo.save(audit);
                }
            });
        }

        return ResponseEntity.ok(audit);
    }

    // ── Identity Verification ───────────────────────────────────────────────

    // POST /audit/identity/manual-verify — admin manually marks identity as verified
    @PostMapping("/identity/manual-verify")
    public ResponseEntity<?> manualVerifyIdentity(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        try {
            TripAudit audit = getOrCreate(bookingId, null);
            audit.setIdentityStatus("VERIFIED");
            audit.setIdentityVerifiedAt(java.time.Instant.now());
            auditRepo.save(audit);
            System.out.println("[TripAudit] Identity manually verified for booking " + bookingId);
            return ResponseEntity.ok(Map.of("status", "VERIFIED", "bookingId", bookingId));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // POST /audit/identity/start — create Stripe Identity session
    @PostMapping("/identity/start")
    public ResponseEntity<?> startIdentityVerification(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId) {
        try {
            VerificationSessionCreateParams params = VerificationSessionCreateParams.builder()
                .setType(VerificationSessionCreateParams.Type.DOCUMENT)
                .setOptions(VerificationSessionCreateParams.Options.builder()
                    .setDocument(VerificationSessionCreateParams.Options.Document.builder()
                        .addAllowedType(VerificationSessionCreateParams.Options.Document.AllowedType.DRIVING_LICENSE)
                        .setRequireMatchingSelfie(true)
                        .build())
                    .build())
                .setReturnUrl(baseUrl + "/bookings/" + bookingId + "/audit?step=identity_complete")
                .putMetadata("bookingId", bookingId)
                .putMetadata("userId", userId)
                .build();

            VerificationSession session = VerificationSession.create(params);

            TripAudit audit = getOrCreate(bookingId, userId);
            audit.setStripeVerificationId(session.getId());
            audit.setIdentityStatus("SUBMITTED");
            auditRepo.save(audit);

            return ResponseEntity.ok(Map.of(
                "verificationUrl", session.getUrl(),
                "sessionId",       session.getId()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // POST /audit/identity/confirm — called after Stripe redirects back
    @PostMapping("/identity/confirm")
    public ResponseEntity<?> confirmIdentity(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId) {
        try {
            TripAudit audit = getOrCreate(bookingId, userId);
            String sessionId = audit.getStripeVerificationId();
            if (sessionId != null) {
                VerificationSession session = VerificationSession.retrieve(sessionId);
                String stripeStatus = session.getStatus();
                if ("verified".equals(stripeStatus)) {
                    audit.setIdentityStatus("VERIFIED");
                    audit.setIdentityVerifiedAt(Instant.now());
                } else {
                    audit.setIdentityStatus("FAILED");
                }
            } else {
                // No Stripe session — manual confirm (dev/test mode)
                audit.setIdentityStatus("VERIFIED");
                audit.setIdentityVerifiedAt(Instant.now());
            }
            auditRepo.save(audit);
            return ResponseEntity.ok(Map.of("identityStatus", audit.getIdentityStatus()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Admin Pre-Trip Photos ───────────────────────────────────────────────

    @PostMapping(value = "/admin/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> uploadAdminPhotos(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String adminId,
            @RequestPart(value = "photos") List<MultipartFile> photos,
            @RequestPart(value = "captions", required = false) String captionsJson) {
        try {
            TripAudit audit = auditRepo.findByBookingId(bookingId)
                .orElseGet(() -> { TripAudit a = new TripAudit(); a.setBookingId(bookingId); return a; });

            // Ensure list is not null (can happen with older MongoDB documents)
            if (audit.getAdminPreTripPhotos() == null) audit.setAdminPreTripPhotos(new ArrayList<>());

            List<TripPhoto> uploaded = new ArrayList<>();
            for (MultipartFile f : photos) {
                if (!f.isEmpty()) {
                    String url = s3.upload(f, "audits/" + bookingId + "/admin");
                    uploaded.add(new TripPhoto(url, "", adminId, "ADMIN_PRE_TRIP"));
                }
            }
            audit.getAdminPreTripPhotos().addAll(uploaded);
            audit.setAdminPhotoPostedAt(Instant.now());
            auditRepo.save(audit);

            return ResponseEntity.ok(Map.of("uploaded", uploaded.size(), "photos", uploaded));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Check-In ────────────────────────────────────────────────────────────

    @PostMapping(value = "/checkin/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadCheckinPhotos(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId,
            @RequestPart("photos") List<MultipartFile> photos,
            @RequestPart("category") String category) {
        try {
            TripAudit audit = getOrCreate(bookingId, userId);
            audit.setCheckinStatus("IN_PROGRESS");

            List<TripPhoto> uploaded = new ArrayList<>();
            for (MultipartFile f : photos) {
                if (!f.isEmpty()) {
                    String url = s3.upload(f, "audits/" + bookingId + "/checkin");
                    uploaded.add(new TripPhoto(url, "", userId, category));
                }
            }

            switch (category.toUpperCase()) {
                case "EXTERIOR"  -> audit.getCheckinExteriorPhotos().addAll(uploaded);
                case "INTERIOR"  -> audit.getCheckinInteriorPhotos().addAll(uploaded);
                case "DASHBOARD" -> audit.getCheckinDashboardPhotos().addAll(uploaded);
            }

            auditRepo.save(audit);
            return ResponseEntity.ok(Map.of("uploaded", uploaded.size(), "category", category));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/checkin/complete")
    public ResponseEntity<?> completeCheckin(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, Object> body) {

        TripAudit audit = getOrCreate(bookingId, userId);

        // Validate minimum photos
        int extCount  = audit.getCheckinExteriorPhotos().size();
        int intCount  = audit.getCheckinInteriorPhotos().size();
        int dashCount = audit.getCheckinDashboardPhotos().size();

        if (extCount < 5) return ResponseEntity.badRequest().body(Map.of(
            "error", "At least 5 exterior photos required (recommended 20). You have " + extCount));
        if (intCount < 3) return ResponseEntity.badRequest().body(Map.of(
            "error", "At least 3 interior photos required (recommended 20). You have " + intCount));
        if (dashCount < 1) return ResponseEntity.badRequest().body(Map.of(
            "error", "At least 1 dashboard photo required"));

        Object mileage   = body.get("mileage");
        Object fuelLevel = body.get("fuelLevel");

        if (mileage == null || fuelLevel == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Mileage and fuel level required to complete check-in"));
        }

        audit.setCheckinMileage(Integer.parseInt(mileage.toString()));
        audit.setCheckinFuelLevel(fuelLevel.toString());
        audit.setCheckinStatus("COMPLETED");
        audit.setCheckinCompletedAt(Instant.now());
        auditRepo.save(audit);

        // Update booking status to CONFIRMED if still REQUESTED
        bookingRepo.findById(bookingId).ifPresent(b -> {
            if ("REQUESTED".equals(b.getStatus())) {
                b.setStatus("CONFIRMED");
                bookingRepo.save(b);
            }
        });

        return ResponseEntity.ok(Map.of("status", "checked_in", "mileage", mileage, "fuelLevel", fuelLevel));
    }

    // ── Damage Report ────────────────────────────────────────────────────────

    @PostMapping(value = "/damage", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> reportDamage(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId,
            @RequestPart("description") String description,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {
        try {
            TripAudit audit = getOrCreate(bookingId, userId);

            DamageReport report = new DamageReport();
            report.setDescription(description);
            report.setReportedBy(userId);

            List<String> urls = new ArrayList<>();
            if (photos != null) {
                for (MultipartFile f : photos) {
                    if (!f.isEmpty()) urls.add(s3.upload(f, "audits/" + bookingId + "/damage"));
                }
            }
            report.setPhotoUrls(urls);
            audit.getDamageReports().add(report);
            auditRepo.save(audit);

            return ResponseEntity.ok(report);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── Early Return ────────────────────────────────────────────────────────

    @PostMapping("/early-return")
    public ResponseEntity<?> requestEarlyReturn(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {

        String returnDateStr = body.get("returnDate");
        if (returnDateStr == null) return ResponseEntity.badRequest().body(Map.of("error", "returnDate required"));

        Instant returnDate = Instant.parse(returnDateStr);
        TripAudit audit    = getOrCreate(bookingId, userId);
        audit.setReturnedEarly(true);
        audit.setEarlyReturnDate(returnDate);
        auditRepo.save(audit);

        // Update booking end date — price only reduces, never increases
        bookingRepo.findById(bookingId).ifPresent(b -> {
            Instant current = b.getEndDate();
            if (returnDate.isBefore(current)) {
                b.setEndDate(returnDate);
                long newDays = Math.max(1, java.time.Duration.between(b.getStartDate(), returnDate).toDays());
                double newTotal = newDays * b.getDailyRate();
                double newTax   = newTotal * (8.25 / 100.0);
                b.setRentalDays((int) newDays);
                b.setTotalPrice(newTotal);
                b.setTaxAmount(newTax);
                b.setGrandTotal(newTotal + newTax);
                bookingRepo.save(b);
            }
        });

        return ResponseEntity.ok(Map.of("status", "early_return_requested", "returnDate", returnDateStr));
    }

    // ── Check-Out / Return ──────────────────────────────────────────────────

    @PostMapping(value = "/checkout/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadCheckoutPhotos(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId,
            @RequestPart("photos") List<MultipartFile> photos) {
        try {
            TripAudit audit = getOrCreate(bookingId, userId);
            audit.setCheckoutStatus("IN_PROGRESS");

            for (MultipartFile f : photos) {
                if (!f.isEmpty()) {
                    String url = s3.upload(f, "audits/" + bookingId + "/checkout");
                    audit.getCheckoutPhotos().add(new TripPhoto(url, "", userId, "RETURN"));
                }
            }
            auditRepo.save(audit);
            return ResponseEntity.ok(Map.of("uploaded", audit.getCheckoutPhotos().size()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/checkout/complete")
    public ResponseEntity<?> completeCheckout(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, Object> body) {

        TripAudit audit = getOrCreate(bookingId, userId);

        if (audit.getCheckoutPhotos().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "At least 1 return photo required"));
        }

        Object mileage   = body.get("mileage");
        Object fuelLevel = body.get("fuelLevel");

        if (mileage == null || fuelLevel == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Mileage and fuel level required"));
        }

        audit.setCheckoutMileage(Integer.parseInt(mileage.toString()));
        audit.setCheckoutFuelLevel(fuelLevel.toString());
        audit.setCheckoutStatus("COMPLETED");
        audit.setCheckoutCompletedAt(Instant.now());
        audit.setTripCompleted(true);
        auditRepo.save(audit);

        // Mark booking as COMPLETED
        bookingRepo.findById(bookingId).ifPresent(b -> {
            b.setStatus("COMPLETED");
            bookingRepo.save(b);
        });

        return ResponseEntity.ok(Map.of("status", "trip_completed"));
    }

    // ── Messages ────────────────────────────────────────────────────────────

    @GetMapping("/messages")
    public ResponseEntity<?> getMessages(@PathVariable("bookingId") String bookingId) {
        return ResponseEntity.ok(messageRepo.findByBookingIdOrderBySentAtAsc(bookingId));
    }

    @PostMapping("/messages")
    public ResponseEntity<?> sendMessage(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String senderId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader,
            @RequestBody Map<String, String> body) {

        String content = body.get("content");
        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Message content required"));
        }

        String senderRole = (rolesHeader != null && rolesHeader.contains("ADMIN")) ? "ADMIN" : "RENTER";

        TripMessage msg = new TripMessage();
        msg.setBookingId(bookingId);
        msg.setSenderId(senderId);
        msg.setSenderRole(senderRole);
        msg.setContent(content);
        messageRepo.save(msg);

        // Create in-app notification for the recipient
        try {
            com.mcr.rental.booking.model.Notification notif = new com.mcr.rental.booking.model.Notification();
            Optional<com.mcr.rental.booking.model.Booking> bOpt2 = bookingRepo.findById(bookingId);
            if (bOpt2.isPresent()) {
                String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
                if ("ADMIN".equals(senderRole)) {
                    notif.setUserId(bOpt2.get().getUserId());
                    notif.setTitle("New message — Booking #" + shortId);
                } else {
                    notif.setUserId("ADMIN");
                    notif.setTitle("Customer message — Booking #" + shortId);
                }
                notif.setBody(content.length() > 60 ? content.substring(0, 60) + "..." : content);
                notif.setType("MESSAGE");
                notif.setBookingId(bookingId);
                notifRepo.save(notif);
            }
        } catch (Exception e) {
            System.err.println("[TripAudit] Failed to create notification: " + e.getMessage());
        }

        // Send email notification to the other party
        try {
            Optional<com.mcr.rental.booking.model.Booking> bOpt = bookingRepo.findById(bookingId);
            if (bOpt.isPresent()) {
                com.mcr.rental.booking.model.Booking b = bOpt.get();
                String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
                String auditUrl = "https://drivemcr.com/bookings/" + bookingId + "/audit";

                if ("ADMIN".equals(senderRole)) {
                    // Admin sent message — notify customer
                    String customerEmail = userClient.getUserEmail(b.getUserId());
                    String customerName  = userClient.getUserName(b.getUserId());
                    String displayName   = customerName != null ? customerName.split(" ")[0] : "there";
                    if (customerEmail != null && !customerEmail.isBlank()) {
                        emailService.sendRawEmail(customerEmail,
                            "💬 New message from MCR — Booking #" + shortId,
                            "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                            "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                            "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                            "<div style='padding:32px;background:#f9f9f9;'>" +
                            "<h2 style='color:#1565C0;margin-top:0;'>💬 You have a new message</h2>" +
                            "<p>Hi " + displayName + ",</p>" +
                            "<p>MCR Car Rental sent you a message regarding your booking <strong>#" + shortId + "</strong>:</p>" +
                            "<div style='background:white;border-radius:8px;padding:20px;margin:16px 0;" +
                            "border-left:4px solid #1565C0;'>" +
                            "<p style='margin:0;font-size:16px;'>" + content + "</p>" +
                            "</div>" +
                            "<div style='margin-top:20px;text-align:center;'>" +
                            "<a href='" + auditUrl + "' style='background:#1565C0;color:white;padding:14px 28px;" +
                            "text-decoration:none;border-radius:8px;font-weight:700;font-size:16px;display:inline-block;'>" +
                            "View &amp; Reply →</a></div>" +
                            "<p style='color:#666;font-size:14px;margin-top:16px;'>Questions? " +
                            "<a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                            "</div></div>");
                    }
                } else {
                    // Customer sent message — notify admin
                    String customerName = userClient.getUserName(b.getUserId());
                    emailService.sendRawEmail("support@drivemcr.com",
                        "💬 Customer Message — Booking #" + shortId,
                        "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                        "<h2 style='color:#1976d2;'>💬 New Message from Customer</h2>" +
                        "<table style='width:100%;border-collapse:collapse;'>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (customerName != null ? customerName : "N/A") + "</td></tr>" +
                        "</table>" +
                        "<div style='background:#f5f5f5;border-radius:8px;padding:16px;margin:16px 0;" +
                        "border-left:4px solid #1976d2;'>" +
                        "<p style='margin:0;font-size:16px;'>" + content + "</p>" +
                        "</div>" +
                        "<div style='margin-top:16px;'>" +
                        "<a href='https://drivemcr.com/admin/bookings/" + bookingId + "' " +
                        "style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;" +
                        "border-radius:6px;display:inline-block;margin-right:8px;'>View Booking</a>" +
                        "<a href='https://drivemcr.com/bookings/" + bookingId + "/audit' " +
                        "style='background:#2e7d32;color:white;padding:12px 24px;text-decoration:none;" +
                        "border-radius:6px;display:inline-block;'>Reply in Audit →</a>" +
                        "</div></div>");
                }
            }
        } catch (Exception e) {
            System.err.println("[TripAudit] Failed to send message notification: " + e.getMessage());
        }

        return ResponseEntity.ok(msg);
    }

    @PostMapping("/messages/read")
    public ResponseEntity<?> markRead(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId) {
        List<TripMessage> msgs = messageRepo.findByBookingIdOrderBySentAtAsc(bookingId);
        Instant now = Instant.now();
        msgs.forEach(m -> {
            if (!m.isRead() && !userId.equals(m.getSenderId())) {
                m.setRead(true);
                m.setReadAt(now);
                messageRepo.save(m);
            }
        });
        return ResponseEntity.ok(Map.of("status", "read"));
    }

    // ── Helper ──────────────────────────────────────────────────────────────

    private TripAudit getOrCreate(String bookingId, String userId) {
        return auditRepo.findByBookingId(bookingId).orElseGet(() -> {
            TripAudit a = new TripAudit();
            a.setBookingId(bookingId);
            a.setUserId(userId);
            a.setIdentityStatus("PENDING");
            a.setCheckinStatus("PENDING");
            a.setCheckoutStatus("PENDING");
            return auditRepo.save(a);
        });
    }
}