package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.FlaggedUser;
import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.FlaggedUserRepository;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth/flagged-users")
public class FlaggedUserController {

    private final FlaggedUserRepository flagRepo;
    private final UserRepository        userRepo;

    public FlaggedUserController(FlaggedUserRepository flagRepo, UserRepository userRepo) {
        this.flagRepo = flagRepo;
        this.userRepo = userRepo;
    }

    // ── GET /api/auth/flagged-users — list all flags (admin) ──────────────
    @GetMapping
    public List<FlaggedUser> listAll(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "severity", required = false) String severity) {
        if (status   != null) return flagRepo.findByStatus(status);
        if (severity != null) return flagRepo.findBySeverity(severity);
        return flagRepo.findAll();
    }

    // ── GET /api/auth/flagged-users/{id} ─────────────────────────────────
    @GetMapping("/{id}")
    public ResponseEntity<FlaggedUser> getById(@PathVariable("id") String id) {
        return flagRepo.findById(id).map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    // ── GET /api/auth/flagged-users/user/{userId} — flags for a user ──────
    @GetMapping("/user/{userId}")
    public List<FlaggedUser> getByUser(@PathVariable String userId) {
        return flagRepo.findByUserId(userId);
    }

    // ── POST /api/auth/flagged-users — create flag ────────────────────────
    @PostMapping
    public ResponseEntity<?> createFlag(
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody Map<String, Object> body) {

        FlaggedUser flag = new FlaggedUser();

        // Identity
        flag.setUserId(str(body, "userId"));
        flag.setEmail(str(body, "email").toLowerCase().trim());
        flag.setPhone(str(body, "phone"));
        flag.setName(str(body, "name"));
        flag.setDlNumber(str(body, "dlNumber"));

        // Flag details
        flag.setFlagType(str(body, "flagType"));
        flag.setSeverity(str(body, "severity", "HIGH"));
        flag.setReason(str(body, "reason"));
        flag.setNotes(str(body, "notes"));
        flag.setBookingBlocked(Boolean.parseBoolean(body.getOrDefault("bookingBlocked", "true").toString()));
        flag.setRequiresReview(Boolean.parseBoolean(body.getOrDefault("requiresReview", "false").toString()));

        // Incident
        try { flag.setIncidentDate(Instant.parse(str(body, "incidentDate"))); } catch (Exception ignored) {}
        flag.setIncidentLocation(str(body, "incidentLocation"));
        flag.setVehicleId(str(body, "vehicleId"));
        flag.setVehicleDescription(str(body, "vehicleDescription"));
        flag.setPoliceReportNumber(str(body, "policeReportNumber"));
        flag.setEvidenceUrl(str(body, "evidenceUrl"));
        flag.setSource(str(body, "source", "INTERNAL"));

        try {
            flag.setDamageAmount(Double.parseDouble(body.getOrDefault("damageAmount", "0").toString()));
        } catch (Exception ignored) {}

        // Reporter
        flag.setReportedBy(adminId);
        flag.setStatus("ACTIVE");

        // Enrich reporter name from admin user
        if (adminId != null) {
            userRepo.findById(adminId).ifPresent(a -> flag.setReportedByName(a.getName()));
        }

        FlaggedUser saved = flagRepo.save(flag);

        // If userId given — also set bookingRestricted on the user account
        if (flag.getUserId() != null && !flag.getUserId().isBlank()) {
            userRepo.findById(flag.getUserId()).ifPresent(u -> {
                if (flag.isBookingBlocked()) u.setBookingRestricted(true);
                userRepo.save(u);
            });
        }

        // If email/phone given — find matching user and restrict
        if (!flag.getEmail().isBlank()) {
            userRepo.findByEmail(flag.getEmail()).ifPresent(u -> {
                if (flag.isBookingBlocked()) u.setBookingRestricted(true);
                userRepo.save(u);
            });
        }

        return ResponseEntity.ok(saved);
    }

    // ── PATCH /api/auth/flagged-users/{id}/resolve ────────────────────────
    @PatchMapping("/{id}/resolve")
    public ResponseEntity<?> resolve(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody(required = false) Map<String, String> body) {

        return flagRepo.findById(id).map(flag -> {
            flag.setStatus("RESOLVED");
            flag.setResolvedAt(Instant.now());
            flag.setResolvedBy(adminId);
            if (body != null) flag.setResolutionNotes(body.getOrDefault("notes", ""));
            flag.setUpdatedAt(Instant.now());
            flagRepo.save(flag);

            // Lift booking restriction if this was the only active flag
            if (flag.getUserId() != null) {
                List<FlaggedUser> activeFlags = flagRepo.findByUserId(flag.getUserId())
                    .stream().filter(f -> "ACTIVE".equals(f.getStatus()) && !f.getId().equals(id))
                    .toList();
                if (activeFlags.isEmpty()) {
                    userRepo.findById(flag.getUserId()).ifPresent(u -> {
                        u.setBookingRestricted(false);
                        userRepo.save(u);
                    });
                }
            }
            return ResponseEntity.ok(Map.of("status", "RESOLVED"));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── DELETE /api/auth/flagged-users/{id} ───────────────────────────────
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable("id") String id) {
        if (flagRepo.findById(id).isEmpty()) return ResponseEntity.notFound().build();
        flagRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }


    // ── PATCH /api/auth/flagged-users/{id} — update flag ─────────────────
    @PatchMapping("/{id}")
    public ResponseEntity<?> update(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        return flagRepo.findById(id).map(flag -> {
            if (body.containsKey("name"))              flag.setName(str(body, "name"));
            if (body.containsKey("email"))             flag.setEmail(str(body, "email").toLowerCase().trim());
            if (body.containsKey("phone"))             flag.setPhone(str(body, "phone"));
            if (body.containsKey("dlNumber"))          flag.setDlNumber(str(body, "dlNumber"));
            if (body.containsKey("flagType"))          flag.setFlagType(str(body, "flagType"));
            if (body.containsKey("severity"))          flag.setSeverity(str(body, "severity"));
            if (body.containsKey("reason"))            flag.setReason(str(body, "reason"));
            if (body.containsKey("notes"))             flag.setNotes(str(body, "notes"));
            if (body.containsKey("incidentLocation"))  flag.setIncidentLocation(str(body, "incidentLocation"));
            if (body.containsKey("vehicleDescription"))flag.setVehicleDescription(str(body, "vehicleDescription"));
            if (body.containsKey("policeReportNumber"))flag.setPoliceReportNumber(str(body, "policeReportNumber"));
            if (body.containsKey("evidenceUrl"))       flag.setEvidenceUrl(str(body, "evidenceUrl"));
            if (body.containsKey("source"))            flag.setSource(str(body, "source"));
            if (body.containsKey("bookingBlocked"))
                flag.setBookingBlocked(Boolean.parseBoolean(body.get("bookingBlocked").toString()));
            try {
                if (body.containsKey("incidentDate"))
                    flag.setIncidentDate(java.time.Instant.parse(str(body, "incidentDate")));
                if (body.containsKey("damageAmount"))
                    flag.setDamageAmount(Double.parseDouble(body.get("damageAmount").toString()));
            } catch (Exception ignored) {}
            flag.setUpdatedAt(java.time.Instant.now());
            flagRepo.save(flag);
            return ResponseEntity.ok(flag);
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── GET /api/auth/flagged-users/check?email=X&phone=Y — booking check ─
    // Called by booking-service before allowing a booking
    @GetMapping("/check")
    public ResponseEntity<?> checkForBooking(
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "userId", required = false) String userId) {

        // Check by userId
        if (userId != null && !userId.isBlank()) {
            List<FlaggedUser> flags = flagRepo.findByUserId(userId)
                .stream().filter(f -> "ACTIVE".equals(f.getStatus())).toList();
            if (!flags.isEmpty()) {
                FlaggedUser worst = flags.stream()
                    .filter(FlaggedUser::isBookingBlocked).findFirst().orElse(null);
                if (worst != null) return ResponseEntity.ok(Map.of(
                    "blocked", true,
                    "reason",  worst.getReason(),
                    "flagType",worst.getFlagType(),
                    "severity",worst.getSeverity()
                ));
            }
        }

        // Check by email
        if (email != null && !email.isBlank()) {
            Optional<FlaggedUser> flag = flagRepo.findByEmailAndStatus(email.toLowerCase(), "ACTIVE");
            if (flag.isPresent() && flag.get().isBookingBlocked()) {
                return ResponseEntity.ok(Map.of(
                    "blocked", true,
                    "reason",  flag.get().getReason(),
                    "flagType",flag.get().getFlagType(),
                    "severity",flag.get().getSeverity()
                ));
            }
        }

        // Check by phone
        if (phone != null && !phone.isBlank()) {
            Optional<FlaggedUser> flag = flagRepo.findByPhoneAndStatus(phone, "ACTIVE");
            if (flag.isPresent() && flag.get().isBookingBlocked()) {
                return ResponseEntity.ok(Map.of(
                    "blocked", true,
                    "reason",  flag.get().getReason(),
                    "flagType",flag.get().getFlagType(),
                    "severity",flag.get().getSeverity()
                ));
            }
        }

        return ResponseEntity.ok(Map.of("blocked", false));
    }

    private String str(Map<String, Object> m, String key) {
        return str(m, key, "");
    }

    private String str(Map<String, Object> m, String key, String def) {
        Object v = m.get(key);
        return v != null ? v.toString() : def;
    }
}
