package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.Host;
import com.mcr.rental.auth.repository.HostRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/auth")
public class HostController {

    private final HostRepository hostRepo;

    public HostController(HostRepository hostRepo) {
        this.hostRepo = hostRepo;
    }

    // ── Public: apply to become a host ───────────────────────────────────
    @PostMapping("/hosts/apply")
    public ResponseEntity<?> apply(@RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null) return ResponseEntity.status(401).body(Map.of("error", "Login required"));
        if (hostRepo.findByUserId(userId).isPresent())
            return ResponseEntity.badRequest().body(Map.of("error", "You already have a host application"));

        Host h = new Host();
        h.setUserId(userId);
        h.setBusinessName(body.getOrDefault("businessName", "").toString());
        h.setContactName(body.getOrDefault("contactName", "").toString());
        h.setEmail(body.getOrDefault("email", "").toString());
        h.setPhone(body.getOrDefault("phone", "").toString());
        h.setState(body.getOrDefault("state", "").toString());
        h.setCity(body.getOrDefault("city", "").toString());
        h.setAddress(body.getOrDefault("address", "").toString());
        h.setStatus("PENDING");
        h.setActive(false);
        // Fetch default commission from booking-service settings
        try {
            org.springframework.web.reactive.function.client.WebClient wc =
                org.springframework.web.reactive.function.client.WebClient.create(
                    System.getenv().getOrDefault("BOOKING_SERVICE_URL",
                    "http://booking-service.railway.internal:80"));
            java.util.Map settings = wc.get().uri("/api/admin/settings")
                .retrieve().bodyToMono(java.util.Map.class).block();
            if (settings != null && settings.containsKey("defaultHostCommission")) {
                double rate = Double.parseDouble(settings.get("defaultHostCommission").toString());
                h.setCommissionRate(rate);
            }
        } catch (Exception e) {
            System.err.println("[Host] Could not fetch default commission: " + e.getMessage());
        }
        hostRepo.save(h);
        return ResponseEntity.ok(Map.of("status", "PENDING",
            "message", "Application received! We'll review and contact you within 24 hours."));
    }

    // ── Host: get own profile ─────────────────────────────────────────────
    @GetMapping("/hosts/me")
    public ResponseEntity<?> getMe(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return hostRepo.findByUserId(userId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    // ── Admin: list all hosts ─────────────────────────────────────────────
    @GetMapping("/admin/hosts")
    public ResponseEntity<?> listHosts(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestParam(required = false) String status) {
        if (!"ADMIN".equals(role)) return ResponseEntity.status(403).build();
        List<Host> hosts = status != null ? hostRepo.findByStatus(status) : hostRepo.findAll();
        return ResponseEntity.ok(hosts);
    }

    // ── Admin: approve/reject/suspend host ───────────────────────────────
    @PatchMapping("/admin/hosts/{id}")
    public ResponseEntity<?> updateHost(
            @PathVariable String id,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody Map<String, Object> body) {
        if (!"ADMIN".equals(role)) return ResponseEntity.status(403).build();
        return hostRepo.findById(id).map(h -> {
            if (body.containsKey("status")) {
                h.setStatus(body.get("status").toString());
                h.setActive("APPROVED".equals(body.get("status")));
            }
            if (body.containsKey("commissionRate"))
                h.setCommissionRate(Double.parseDouble(body.get("commissionRate").toString()));
            if (body.containsKey("notes"))
                h.setNotes(body.get("notes").toString());
            hostRepo.save(h);
            return ResponseEntity.ok(h);
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── Public: get host info by hostId (for vehicle listings) ───────────
    @GetMapping("/hosts/{id}/public")
    public ResponseEntity<?> getPublicHost(@PathVariable String id) {
        return hostRepo.findById(id).map(h -> ResponseEntity.ok(Map.of(
            "id", h.getId(),
            "businessName", h.getBusinessName() != null ? h.getBusinessName() : "",
            "city", h.getCity() != null ? h.getCity() : "",
            "state", h.getState() != null ? h.getState() : "",
            "active", h.isActive()
        ))).orElse(ResponseEntity.notFound().build());
    }
}
