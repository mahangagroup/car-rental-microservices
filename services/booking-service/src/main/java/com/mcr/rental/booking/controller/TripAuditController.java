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

    public TripAuditController(TripAuditRepository auditRepo,
                                BookingRepository bookingRepo,
                                TripMessageRepository messageRepo,
                                S3UploadService s3) {
        this.auditRepo   = auditRepo;
        this.bookingRepo = bookingRepo;
        this.messageRepo = messageRepo;
        this.s3          = s3;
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

        return ResponseEntity.ok(msg);
    }

    @PostMapping("/messages/read")
    public ResponseEntity<?> markRead(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader("X-User-Id") String userId) {
        List<TripMessage> msgs = messageRepo.findByBookingIdOrderBySentAtAsc(bookingId);
        msgs.forEach(m -> { if (!m.isRead()) { m.setRead(true); messageRepo.save(m); } });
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