package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.service.S3UploadService;
import com.mcr.rental.booking.client.UserClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.beans.factory.annotation.Value;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Handles Driver License upload and approval flow.
 *
 * Flow:
 *   1. Customer picks dates → POST /api/bookings/{id}/dl-upload (multipart photo)
 *      → if user already has a valid DL on file (dlValid=true, not expired):
 *           booking status → REQUESTED (skips review — repeat customer)
 *      → otherwise: photo saved to S3, booking status → LICENSE_REVIEW
 *           → admin notified with DL photo
 *   2. Admin reviews → POST /api/bookings/{id}/dl-approve or /dl-reject
 *      → if approved: booking status → REQUESTED, dlExpiresAt set to now+1year
 *                     customer notified to pay deposit
 *      → if rejected: booking status → REJECTED, customer notified with reason
 *
 * DL approval is valid for 365 days. After that, customer must re-upload.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingDlController {

    private final BookingRepository   repo;
    private final S3UploadService     s3;
    private final BookingEmailService emailService;
    private final UserClient          userClient;
    private final WebClient           authClient;
    private final WebClient           vehicleClient;

    public BookingDlController(BookingRepository repo,
                                S3UploadService s3,
                                BookingEmailService emailService,
                                UserClient userClient,
                                @Value("${auth.service.url:http://auth-service.railway.internal:80}") String authUrl,
                                @Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}") String vehicleUrl) {
        this.repo          = repo;
        this.s3            = s3;
        this.emailService  = emailService;
        this.userClient    = userClient;
        this.authClient    = WebClient.builder().baseUrl(authUrl).build();
        this.vehicleClient = WebClient.builder().baseUrl(vehicleUrl).build();
    }

    // ── GET /api/bookings/dl-check — check if user has valid DL on file ──
    @GetMapping("/dl-check")
    public ResponseEntity<?> checkDlStatus(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null) return ResponseEntity.ok(Map.of("dlStatus", "NONE", "dlValid", false));
        try {
            Map result = authClient.get()
                .uri("/api/auth/admin/users/" + userId)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
            if (result == null) return ResponseEntity.ok(Map.of("dlStatus", "NONE", "dlValid", false));
            return ResponseEntity.ok(Map.of(
                "dlStatus",     result.getOrDefault("dlStatus", "NONE"),
                "dlValid",      result.getOrDefault("dlValid", false),
                "dlPhotoUrl",   result.getOrDefault("dlPhotoUrl", ""),
                "dlApprovedAt", result.getOrDefault("dlApprovedAt", ""),
                "dlExpiresAt",  result.getOrDefault("dlExpiresAt", "")
            ));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of("dlStatus", "NONE", "dlValid", false));
        }
    }

    // ── POST /api/bookings/{id}/dl-upload — upload DL photo for booking ──
    @PostMapping(value = "/{id}/dl-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadDl(
            @PathVariable("id") String bookingId,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestPart("file") MultipartFile file) {
        Optional<Booking> opt = repo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking booking = opt.get();

        // ── Check if user already has a valid DL on file ─────────────────
        // If so, skip LICENSE_REVIEW and go straight to REQUESTED
        try {
            Map userProfile = authClient.get()
                .uri("/api/auth/admin/users/" + userId)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

            if (userProfile != null) {
                boolean dlValid = Boolean.parseBoolean(
                    userProfile.getOrDefault("dlValid", false).toString());
                String dlExpiresAtStr = userProfile.getOrDefault("dlExpiresAt", "").toString();

                if (dlValid) {
                    // Repeat customer with valid DL — skip review
                    booking.setStatus("REQUESTED");
                    booking.setDlApprovedAt(Instant.now());
                    repo.save(booking);

                    String expiryMsg = dlExpiresAtStr.isBlank() ? "" :
                        " (DL valid until " + dlExpiresAtStr.substring(0, 10) + ")";
                    System.out.println("[DL Upload] User " + userId
                        + " has valid DL on file — skipping LICENSE_REVIEW for booking "
                        + bookingId + expiryMsg);

                    // Notify customer to proceed
                    try {
                        String userEmail = userClient.getUserEmail(booking.getUserId());
                        String userName  = userClient.getUserName(booking.getUserId());
                        emailService.sendDlApproved(userEmail, userName, bookingId,
                            booking.getStartDate(), booking.getEndDate(), booking.getDepositAmount());
                    } catch (Exception e) {
                        System.err.println("[DL Upload] Failed to send auto-approve email: " + e.getMessage());
                    }

                    return ResponseEntity.ok(Map.of(
                        "status",   "REQUESTED",
                        "dlValid",  true,
                        "message",  "Driver license on file is valid. Booking approved — proceed to deposit."
                    ));
                }
            }
        } catch (Exception e) {
            System.err.println("[DL Upload] Could not check user DL status: " + e.getMessage());
            // Fall through to normal upload flow
        }

        // ── New or expired DL — upload and queue for review ───────────────
        try {
            // Upload to S3
            String dlUrl = s3.upload(file, "driver-licenses/" + userId);

            // Update booking
            booking.setDlPhotoUrl(dlUrl);
            booking.setDlUploadedAt(Instant.now());
            booking.setStatus("LICENSE_REVIEW");
            repo.save(booking);

            // Save DL to user profile in auth-service
            try {
                authClient.post()
                    .uri("/api/auth/users/me/dl-upload")
                    .header("X-User-Id", userId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("dlPhotoUrl", dlUrl))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
            } catch (Exception e) {
                System.err.println("[DL Upload] Failed to save DL to user profile: " + e.getMessage());
            }

            // Notify admin
            String userEmail   = userClient.getUserEmail(booking.getUserId());
            String userName    = userClient.getUserName(booking.getUserId());
            String vehicleName = "Vehicle #" + booking.getVehicleId();
            try {
                java.util.Map vMap = vehicleClient.get()
                    .uri("/api/vehicles/" + booking.getVehicleId())
                    .retrieve().bodyToMono(java.util.Map.class).block();
                if (vMap != null) {
                    vehicleName = vMap.getOrDefault("year","") + " "
                        + vMap.getOrDefault("make","") + " "
                        + vMap.getOrDefault("model","");
                    vehicleName = vehicleName.trim();
                }
            } catch (Exception ve) {
                System.err.println("[DL Upload] Could not fetch vehicle name: " + ve.getMessage());
            }
            try {
                emailService.sendDlReviewRequired(userEmail, userName, bookingId, vehicleName, dlUrl,
                    booking.getStartDate(), booking.getEndDate());
            } catch (Exception e) {
                System.err.println("[DL Upload] Failed to send DL review email: " + e.getMessage());
            }

            return ResponseEntity.ok(Map.of(
                "status",   "LICENSE_REVIEW",
                "dlPhotoUrl", dlUrl,
                "message",  "Driver license submitted. An admin will review it shortly."
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "Upload failed: " + e.getMessage()));
        }
    }

    // ── POST /api/bookings/{id}/dl-approve — admin approves DL ──────────
    @PostMapping("/{id}/dl-approve")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> approveDl(@PathVariable("id") String bookingId,
                                        @RequestHeader("X-User-Id") String adminId) {
        Optional<Booking> opt = repo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking booking = opt.get();

        if (!"LICENSE_REVIEW".equals(booking.getStatus()))
            return ResponseEntity.badRequest().body(Map.of("error", "Booking is not in LICENSE_REVIEW state"));

        booking.setStatus("REQUESTED");
        booking.setDlApprovedAt(Instant.now());
        booking.setDlApprovedBy(adminId);
        repo.save(booking);

        // Approve DL in user profile — sets dlStatus=APPROVED, dlExpiresAt=now+1year
        try {
            authClient.post()
                .uri("/api/auth/admin/users/" + booking.getUserId() + "/dl-approve")
                .header("X-User-Id", adminId)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
            System.out.println("[DL Approve] User " + booking.getUserId()
                + " DL approved — will skip LICENSE_REVIEW for 365 days");
        } catch (Exception e) {
            System.err.println("[DL Approve] Failed to approve DL in user profile: " + e.getMessage());
        }

        // Notify customer to proceed with deposit
        try {
            String userEmail = userClient.getUserEmail(booking.getUserId());
            String userName  = userClient.getUserName(booking.getUserId());
            emailService.sendDlApproved(userEmail, userName, bookingId,
                booking.getStartDate(), booking.getEndDate(), booking.getDepositAmount());
        } catch (Exception e) {
            System.err.println("[DL Approve] Failed to send DL approved email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of(
            "status",  "REQUESTED",
            "message", "DL approved. Customer notified to pay deposit. DL valid for 365 days."
        ));
    }

    // ── POST /api/bookings/{id}/dl-reject — admin rejects DL ────────────
    @PostMapping("/{id}/dl-reject")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> rejectDl(@PathVariable("id") String bookingId,
                                       @RequestHeader("X-User-Id") String adminId,
                                       @RequestBody(required = false) Map<String, String> body) {
        Optional<Booking> opt = repo.findById(bookingId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking booking = opt.get();

        String reason = body != null
            ? body.getOrDefault("reason", "Driver license not accepted")
            : "Driver license not accepted";

        booking.setStatus("REJECTED");
        booking.setDlRejectionReason(reason);
        booking.setDlRejectedBy(adminId);
        booking.setDlRejectedAt(Instant.now());

        // Auto-flag user account when DL is rejected
        try {
            userClient.flagUser(booking.getUserId(), reason);
            System.out.println("[DL Reject] Flagged user: " + booking.getUserId());
        } catch (Exception e) {
            System.err.println("[DL Reject] Failed to flag user: " + e.getMessage());
        }

        // Sync dlStatus=REJECTED to auth-service so stale PENDING_REVIEW never lingers
        try {
            authClient.post()
                .uri("/api/auth/admin/users/" + booking.getUserId() + "/dl-reject")
                .header("X-User-Id", adminId)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("reason", reason))
                .retrieve()
                .bodyToMono(Map.class)
                .block();
            System.out.println("[DL Reject] Synced dlStatus=REJECTED to auth-service for user " + booking.getUserId());
        } catch (Exception e) {
            System.err.println("[DL Reject] Failed to sync dlStatus to auth-service: " + e.getMessage());
        }
        repo.save(booking);

        // Notify customer
        try {
            String userEmail = userClient.getUserEmail(booking.getUserId());
            String userName  = userClient.getUserName(booking.getUserId());
            emailService.sendDlRejected(userEmail, userName, bookingId,
                "Your application did not meet our rental requirements. " +
                "Please contact us at support@drivemcr.com if you have questions.");
        } catch (Exception e) {
            System.err.println("[DL Reject] Failed to send DL rejected email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of("status", "REJECTED", "reason", reason));
    }
}
