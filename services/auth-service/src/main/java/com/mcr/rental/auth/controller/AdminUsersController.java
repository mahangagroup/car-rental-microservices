package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth/admin/users")
public class AdminUsersController {

    private final UserRepository userRepository;

    public AdminUsersController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // GET /api/auth/admin/users — list all users
    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<User> listUsers() {
        return userRepository.findAll();
    }

    // GET /api/auth/admin/users/{id} — get single user
    // Also used internally by booking-service UserClient (no auth required internally)
    @GetMapping("/{id}")
    public ResponseEntity<?> getUser(@PathVariable("id") String id) {
        return userRepository.findById(id).map(u -> {
            HashMap<String, Object> m = new HashMap<>();
            m.put("id",           u.getId());
            m.put("email",        u.getEmail()     != null ? u.getEmail()     : "");
            m.put("name",         u.getName()      != null ? u.getName()      : "");
            m.put("phone",        u.getPhone()     != null ? u.getPhone()     : "");
            m.put("dlStatus",     u.getDlStatus()   != null ? u.getDlStatus()   : "NONE");
            m.put("dlPhotoUrl",   u.getDlPhotoUrl() != null ? u.getDlPhotoUrl() : "");
            m.put("dlApprovedAt", u.getDlApprovedAt() != null ? u.getDlApprovedAt().toString() : "");
            m.put("dlExpiresAt",  u.getDlExpiresAt()  != null ? u.getDlExpiresAt().toString()  : "");
            m.put("dlValid",      u.isDlValid());
            m.put("emailVerified", u.isEmailVerified());
            m.put("bookingRestricted", u.isBookingRestricted());
            m.put("flagged",      u.isFlagged());
            return ResponseEntity.ok(m);
        }).orElse(ResponseEntity.notFound().build());
    }

    // PUT /api/auth/admin/users/{id}/roles — update roles
    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> updateRoles(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        Optional<User> opt = userRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        @SuppressWarnings("unchecked")
        List<String> roles = (List<String>) body.get("roles");
        if (roles == null)
            return ResponseEntity.badRequest().body(Map.of("error", "roles list required"));

        User user = opt.get();
        user.setRoles(new ArrayList<>(roles));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("status", "ok", "userId", id, "roles", user.getRoles()));
    }

    // PATCH /api/auth/admin/users/{id}/restriction — toggle booking restriction
    @PatchMapping("/{id}/restriction")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> updateRestriction(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        Optional<User> opt = userRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        boolean restricted = Boolean.parseBoolean(
            body.getOrDefault("bookingRestricted", "false").toString());
        User user = opt.get();
        user.setBookingRestricted(restricted);
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("status", "ok", "bookingRestricted", restricted));
    }

    // DELETE /api/auth/admin/users/{id} — delete user
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> deleteUser(@PathVariable("id") String id) {
        if (userRepository.findById(id).isEmpty())
            return ResponseEntity.notFound().build();
        userRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }

    // ── POST /api/auth/admin/users/{id}/dl-approve ────────────────────────
    @PostMapping("/{id}/dl-approve")
    public ResponseEntity<?> approveDl(
            @PathVariable("id") String userId,
            @RequestHeader(value = "X-User-Id", required = false) String adminId) {
        return userRepository.findById(userId).map(u -> {
            u.setDlStatus("APPROVED");
            u.setDlApprovedBy(adminId);
            u.setDlApprovedAt(Instant.now());
            u.setDlRejectionReason(null);
            userRepository.save(u);
            return ResponseEntity.ok(Map.of("status", "APPROVED"));
        }).orElse(ResponseEntity.notFound().build());
    }

    /**
     * POST /api/auth/admin/users/dl-cleanup
     * One-time fix: sets all PENDING_REVIEW users with old uploads to APPROVED.
     * Safe to call multiple times.
     */
    @PostMapping("/dl-cleanup")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> dlCleanup(
            @RequestHeader(value = "X-User-Id", required = false) String adminId) {
        // Safety: only reset users stuck in PENDING_REVIEW back to NONE
        // so they are prompted to re-upload. Never auto-approve.
        List<User> stale = userRepository.findByDlStatus("PENDING_REVIEW").stream()
            .filter(u -> u.getDlUploadedAt() != null &&
                u.getDlUploadedAt().isBefore(java.time.Instant.now().minus(72, java.time.temporal.ChronoUnit.HOURS)))
            .collect(java.util.stream.Collectors.toList());
        int fixed = 0;
        for (User u : stale) {
            u.setDlStatus("NONE");  // reset to NONE — admin must manually approve
            userRepository.save(u);
            fixed++;
        }
        return ResponseEntity.ok(java.util.Map.of("fixed", fixed,
            "message", fixed + " stale PENDING_REVIEW user(s) reset to NONE (not auto-approved)"));
    }

    // ── POST /api/auth/admin/users/{id}/dl-reject ─────────────────────────
    @PostMapping("/{id}/dl-reject")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> rejectDl(
            @PathVariable("id") String userId,
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null
            ? body.getOrDefault("reason", "DL not accepted")
            : "DL not accepted";
        return userRepository.findById(userId).map(u -> {
            u.setDlStatus("REJECTED");
            u.setDlRejectionReason(reason);
            u.setDlApprovedAt(null);
            userRepository.save(u);
            return ResponseEntity.ok(Map.of("status", "REJECTED", "reason", reason));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/flag")
    public ResponseEntity<?> flagUser(@PathVariable("id") String id,
            @RequestBody java.util.Map<String, Object> body) {
        return userRepository.findById(id).map(u -> {
            if (body.containsKey("flagged"))
                u.setFlagged(Boolean.parseBoolean(body.get("flagged").toString()));
            if (body.containsKey("bookingRestricted"))
                u.setBookingRestricted(Boolean.parseBoolean(body.get("bookingRestricted").toString()));
            if (body.containsKey("flagReason") && u instanceof Object) {
                System.out.println("[Flag] User " + id + " flagged: " + body.get("flagReason"));
            }
            userRepository.save(u);
            return ResponseEntity.ok(java.util.Map.of("flagged", u.isFlagged(),
                "bookingRestricted", u.isBookingRestricted()));
        }).orElse(ResponseEntity.notFound().build());
    }

}