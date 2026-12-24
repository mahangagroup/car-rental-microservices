package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.Host;
import com.mcr.rental.auth.repository.HostRepository;
import org.springframework.http.ResponseEntity;
import com.sendgrid.*;
import com.sendgrid.helpers.mail.*;
import com.sendgrid.helpers.mail.objects.*;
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
        Object srcRaw = body.get("src");
        if (srcRaw != null) {
            String src = srcRaw.toString().toLowerCase().replaceAll("[^a-z0-9_-]", "");
            if (!src.isBlank()) h.setSource(src.length() > 40 ? src.substring(0, 40) : src);
        }
        h.setStatus("PENDING");
        h.setActive(false);
        h.setCommissionRate(15.0); // Default 15% — admin can adjust per host after approval
        hostRepo.save(h);
        try {
            String ds = (h.getBusinessName() == null || h.getBusinessName().isBlank()) ? h.getContactName() : h.getBusinessName();
            String html = "<div style='font-family:Arial;padding:20px;max-width:560px;'>"
                + "<h2>New host application</h2>"
                + "<p><strong>" + esc(ds) + "</strong></p>"
                + "<p>Contact: " + esc(h.getContactName()) + "<br>Phone: " + esc(h.getPhone())
                + "<br>Email: " + esc(h.getEmail()) + "<br>Location: " + esc(h.getCity()) + ", " + esc(h.getState())
                + "<br>Source: " + esc(h.getSource() == null ? "direct" : h.getSource()) + "</p>"
                + "<p>Review it in the MCR admin, Hosts page.</p></div>";
            sendHostEmail("support@drivemcr.com", "MCR Admin",
                "New host application: " + ds + (h.getSource() == null ? "" : " (" + h.getSource() + ")"), html);
        } catch (Exception ignored) {
            // never block an application because the alert failed
        }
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
            // Send approval/rejection email
            if (body.containsKey("status")) {
                String newStatus = body.get("status").toString();
                String name = h.getContactName() != null ? h.getContactName() : "there";
                String biz  = h.getBusinessName() != null ? h.getBusinessName() : "your business";
                if ("APPROVED".equals(newStatus)) {
                    String html = "<div style='font-family:sans-serif;max-width:600px;margin:auto'>"
                        + "<h2 style='color:#2e7d32'>🎉 You're Approved as an MCR Host!</h2>"
                        + "<p>Hi " + name + ",</p>"
                        + "<p>Great news! Your host application for <strong>" + biz + "</strong> has been approved.</p>"
                        + "<p>You can now access your <strong>Host Dashboard</strong> to view your vehicles, bookings, and earnings.</p>"
                        + "<p style='margin:24px 0'><a href='https://drivemcr.com/host/dashboard' "
                        + "style='background:#1976d2;color:white;padding:12px 24px;border-radius:6px;text-decoration:none;font-weight:bold'>"
                        + "Go to Host Dashboard →</a></p>"
                        + "<p>Your commission rate is set at <strong>" + h.getCommissionRate() + "%</strong>. "
                        + "You keep <strong>" + (100 - h.getCommissionRate()) + "%</strong> of each booking.</p>"
                        + "<p>Questions? Reply to this email or contact support@drivemcr.com</p>"
                        + "<p>Welcome to the MCR family!<br/>— The MCR Team</p></div>";
                    sendHostEmail(h.getEmail(), name, "🎉 You're Approved as an MCR Host!", html);
                } else if ("SUSPENDED".equals(newStatus)) {
                    String html = "<div style='font-family:sans-serif;max-width:600px;margin:auto'>"
                        + "<h2 style='color:#c62828'>MCR Host Application Update</h2>"
                        + "<p>Hi " + name + ",</p>"
                        + "<p>Thank you for your interest in becoming an MCR host.</p>"
                        + "<p>Unfortunately, we are unable to approve your application for <strong>" + biz + "</strong> at this time.</p>"
                        + "<p>If you have questions or believe this was an error, please contact us at support@drivemcr.com.</p>"
                        + "<p>— The MCR Team</p></div>";
                    sendHostEmail(h.getEmail(), name, "MCR Host Application Update", html);
                }
            }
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

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void sendHostEmail(String toEmail, String toName, String subject, String html) {
        try {
            String apiKey = System.getenv("SENDGRID_API_KEY");
            if (apiKey == null || apiKey.isBlank()) return;
            Email from    = new Email("support@drivemcr.com", "MCR Car Rental");
            Email to      = new Email(toEmail, toName);
            Content content = new Content("text/html", html);
            Mail mail     = new Mail(from, subject, to, content);
            SendGrid sg   = new SendGrid(apiKey);
            Request req   = new Request();
            req.setMethod(Method.POST);
            req.setEndpoint("mail/send");
            req.setBody(mail.build());
            sg.api(req);
        } catch (Exception e) {
            System.err.println("[HostEmail] Failed to send: " + e.getMessage());
        }
    }

}