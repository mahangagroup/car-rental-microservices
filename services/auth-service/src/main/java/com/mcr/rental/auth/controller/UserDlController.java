package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * Customer-facing DL endpoints.
 * GET  /api/auth/users/me/dl-status  — check own DL status
 * POST /api/auth/users/me/dl-upload  — save DL photo URL (uploaded via booking-service S3)
 */
@RestController
@RequestMapping("/api/auth/users/me")
public class UserDlController {

    private final UserRepository userRepository;

    public UserDlController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // GET /api/auth/users/me/dl-status
    @GetMapping("/dl-status")
    public ResponseEntity<?> getMyDlStatus(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "X-User-Id header required"));
        return userRepository.findById(userId).map(u -> ResponseEntity.ok(Map.of(
            "dlStatus",     u.getDlStatus()   != null ? u.getDlStatus()   : "NONE",
            "dlPhotoUrl",   u.getDlPhotoUrl() != null ? u.getDlPhotoUrl() : "",
            "dlExpiresAt",  u.getDlExpiresAt()  != null ? u.getDlExpiresAt().toString()  : "",
            "dlApprovedAt", u.getDlApprovedAt() != null ? u.getDlApprovedAt().toString() : "",
            "dlValid",      u.isDlValid()
        ))).orElse(ResponseEntity.notFound().build());
    }

    // POST /api/auth/users/me/dl-upload
    @PostMapping("/dl-upload")
    public ResponseEntity<?> saveDlUrl(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody Map<String, String> body) {
        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "X-User-Id header required"));

        String photoUrl   = body.get("dlPhotoUrl");
        String expiresStr = body.get("dlExpiresAt");

        if (photoUrl == null || photoUrl.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "dlPhotoUrl required"));

        return userRepository.findById(userId).map(u -> {
            u.setDlPhotoUrl(photoUrl);
            u.setDlStatus("PENDING_REVIEW");
            u.setDlUploadedAt(Instant.now());
            u.setDlApprovedAt(null);
            u.setDlApprovedBy(null);
            u.setDlRejectionReason(null);
            if (expiresStr != null && !expiresStr.isBlank()) {
                try { u.setDlExpiresAt(Instant.parse(expiresStr)); }
                catch (Exception ignored) {}
            }
            userRepository.save(u);
            return ResponseEntity.ok(Map.of(
                "status", "PENDING_REVIEW",
                "message", "DL submitted for review"
            ));
        }).orElse(ResponseEntity.notFound().build());
    }
}
