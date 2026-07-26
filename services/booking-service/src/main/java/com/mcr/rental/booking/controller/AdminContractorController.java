package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Contractor;
import com.mcr.rental.booking.model.ContractorTask;
import com.mcr.rental.booking.repo.ContractorRepository;
import com.mcr.rental.booking.repo.ContractorTaskRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Admin endpoints for contractor management:
 *
 * GET  /api/admin/contractors              — list all contractors
 * GET  /api/admin/contractors/pending      — list pending applications
 * POST /api/admin/contractors/{id}/approve — approve contractor
 * POST /api/admin/contractors/{id}/reject  — reject contractor
 * GET  /api/admin/contractors/tasks        — list all tasks
 * POST /api/admin/contractors/tasks        — create task
 * PUT  /api/admin/contractors/tasks/{id}/pay — mark task paid
 * DELETE /api/admin/contractors/tasks/{id}  — delete task
 */
@RestController
@RequestMapping("/api/admin/contractors")
public class AdminContractorController {

    private final ContractorRepository     contractorRepo;
    private final ContractorTaskRepository taskRepo;
    private final BookingEmailService      emailService;
    private final WebClient                authClient;

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    public AdminContractorController(ContractorRepository contractorRepo,
                                      ContractorTaskRepository taskRepo,
                                      BookingEmailService emailService,
                                      @Value("${auth.service.url:http://auth-service.railway.internal:80}") String authUrl) {
        this.contractorRepo = contractorRepo;
        this.taskRepo       = taskRepo;
        this.emailService   = emailService;
        this.authClient     = WebClient.builder().baseUrl(authUrl).build();
    }

    // ── GET /api/admin/contractors ────────────────────────────────────────
    @GetMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> listAll() {
        return ResponseEntity.ok(contractorRepo.findAll());
    }

    // ── GET /api/admin/contractors/pending ────────────────────────────────
    @GetMapping("/pending")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> listPending() {
        return ResponseEntity.ok(contractorRepo.findByStatus("PENDING_REVIEW"));
    }

    // ── POST /api/admin/contractors/{id}/approve ──────────────────────────
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> approve(
            @PathVariable("id") String contractorId,
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody(required = false) Map<String, String> body) {

        Optional<Contractor> opt = contractorRepo.findById(contractorId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Contractor c = opt.get();

        // Approve DL as well
        c.setDlStatus("APPROVED");
        c.setDlApprovedAt(Instant.now());
        c.setDlApprovedBy(adminId);
        c.setStatus("APPROVED");
        c.setApprovedAt(Instant.now());
        c.setApprovedBy(adminId);
        c.setUpdatedAt(Instant.now());
        if (body != null && body.containsKey("notes"))
            c.setAdminNotes(body.get("notes"));
        contractorRepo.save(c);

        // Update user role to CONTRACTOR in auth-service
        if (c.getUserId() != null) {
            try {
                authClient.put()
                    .uri("/api/auth/admin/users/" + c.getUserId() + "/roles")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("roles", List.of("CONTRACTOR")))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
            } catch (Exception e) {
                System.err.println("[AdminContractor] Failed to update user role: " + e.getMessage());
            }
        }

        // Email contractor with login details
        try {
            emailService.sendRawEmail(c.getEmail(),
                "✅ Your MCR Contractor Application Has Been Approved!",
                "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#2e7d32;margin-top:0;'>✅ Application Approved!</h2>" +
                "<p>Hi " + c.getName() + ",</p>" +
                "<p>Congratulations! Your contractor application has been approved. You can now log in to the MCR Contractor Portal to view your assigned tasks.</p>" +
                "<div style='background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #e0e0e0;text-align:center;'>" +
                "<a href='" + baseUrl + "/contractor/portal' " +
                "style='background:#1565C0;color:white;padding:14px 32px;text-decoration:none;border-radius:8px;font-weight:bold;font-size:15px;display:inline-block;'>" +
                "Access Contractor Portal →</a></div>" +
                "<p style='color:#666;font-size:13px;'>Use your email and the password you set during registration to log in.</p>" +
                "<p style='color:#666;font-size:13px;'>Questions? Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> or <a href='tel:+14692155413'>(469) 215-5413</a></p>" +
                "</div></div>");
        } catch (Exception e) {
            System.err.println("[AdminContractor] Failed to send approval email: " + e.getMessage());
        }

        System.out.println("[AdminContractor] Approved contractor: " + c.getName() + " (" + c.getEmail() + ")");
        return ResponseEntity.ok(Map.of("status", "APPROVED", "contractorId", contractorId));
    }

    // ── POST /api/admin/contractors/{id}/reject ───────────────────────────
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> reject(
            @PathVariable("id") String contractorId,
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody(required = false) Map<String, String> body) {

        Optional<Contractor> opt = contractorRepo.findById(contractorId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Contractor c = opt.get();

        String reason = body != null ? body.getOrDefault("reason", "Application not accepted") : "Application not accepted";
        c.setStatus("REJECTED");
        c.setRejectionReason(reason);
        c.setUpdatedAt(Instant.now());
        contractorRepo.save(c);

        // Notify contractor
        try {
            emailService.sendRawEmail(c.getEmail(),
                "MCR Contractor Application Update",
                "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                "<div style='padding:32px;background:#f9f9f9;'>" +
                "<h2 style='color:#c62828;margin-top:0;'>Application Update</h2>" +
                "<p>Hi " + c.getName() + ",</p>" +
                "<p>Thank you for your interest in becoming an MCR contractor. Unfortunately, we are unable to approve your application at this time.</p>" +
                "<p style='color:#666;font-size:13px;'>Questions? Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                "</div></div>");
        } catch (Exception e) {
            System.err.println("[AdminContractor] Failed to send rejection email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of("status", "REJECTED", "reason", reason));
    }

    // ── GET /api/admin/contractors/tasks ──────────────────────────────────
    @GetMapping("/tasks")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> listTasks(
            @RequestParam(value = "status", required = false) String status) {
        if (status != null && !status.isBlank())
            return ResponseEntity.ok(taskRepo.findByStatus(status));
        return ResponseEntity.ok(taskRepo.findAll());
    }

    // ── POST /api/admin/contractors/tasks ─────────────────────────────────
    @PostMapping("/tasks")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> createTask(
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody Map<String, Object> body) {

        String contractorId = body.getOrDefault("contractorId", "").toString();

        ContractorTask t = new ContractorTask();
        t.setContractorId(contractorId);

        // Get contractor name
        if (!contractorId.isBlank()) {
            contractorRepo.findById(contractorId).ifPresent(c ->
                t.setContractorName(c.getName()));
        } else {
            t.setContractorName(body.getOrDefault("contractorName", "").toString());
        }

        t.setBookingId(body.getOrDefault("bookingId", "").toString().isBlank() ? null
            : body.get("bookingId").toString());
        t.setVehicleName(body.getOrDefault("vehicleName", "").toString());
        t.setPlatform(body.getOrDefault("platform", "MCR").toString());
        t.setPlatformRef(body.getOrDefault("platformRef", "").toString());
        t.setTaskType(body.getOrDefault("taskType", "FULL_TURNOVER").toString());
        t.setPickupAddress(body.getOrDefault("pickupAddress", "").toString());
        t.setDeliveryAddress(body.getOrDefault("deliveryAddress", "").toString());
        t.setPayAmount(Double.parseDouble(body.getOrDefault("payAmount", "45").toString()));
        t.setNotes(body.getOrDefault("notes", "").toString());
        t.setStatus("PENDING");
        t.setPaymentStatus("UNPAID");
        t.setCreatedAt(Instant.now());
        t.setUpdatedAt(Instant.now());
        t.setCreatedBy(adminId);
        taskRepo.save(t);

        // Notify contractor by email
        if (!contractorId.isBlank()) {
            contractorRepo.findById(contractorId).ifPresent(c -> {
                try {
                    emailService.sendRawEmail(c.getEmail(),
                        "🔧 New Task Assigned — MCR Car Rental",
                        "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                        "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                        "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                        "<div style='padding:32px;background:#f9f9f9;'>" +
                        "<h2 style='color:#1565C0;margin-top:0;'>🔧 New Task Assigned</h2>" +
                        "<p>Hi " + c.getName() + ", you have a new task:</p>" +
                        "<div style='background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #e0e0e0;'>" +
                        "<table style='width:100%;border-collapse:collapse;'>" +
                        "<tr><td style='padding:8px;color:#666;'>Task</td><td style='padding:8px;font-weight:bold;'>" + t.getTaskType().replace("_", " ") + "</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + t.getVehicleName() + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Pickup</td><td style='padding:8px;'>" + t.getPickupAddress() + "</td></tr>" +
                        "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Delivery</td><td style='padding:8px;'>" + t.getDeliveryAddress() + "</td></tr>" +
                        "<tr><td style='padding:8px;color:#666;'>Pay</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", t.getPayAmount()) + "</td></tr>" +
                        (t.getNotes() != null && !t.getNotes().isBlank() ? "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Notes</td><td style='padding:8px;'>" + t.getNotes() + "</td></tr>" : "") +
                        "</table></div>" +
                        "<div style='text-align:center;margin:20px 0;'>" +
                        "<a href='" + baseUrl + "/contractor/portal' style='background:#1565C0;color:white;padding:14px 32px;text-decoration:none;border-radius:8px;font-weight:bold;display:inline-block;'>View in Portal →</a>" +
                        "</div></div></div>");
                } catch (Exception e) {
                    System.err.println("[AdminContractor] Failed to notify contractor: " + e.getMessage());
                }
            });
        }

        return ResponseEntity.ok(Map.of("status", "created", "taskId", t.getId()));
    }

    // ── PUT /api/admin/contractors/tasks/{id}/pay ─────────────────────────
    @PutMapping("/tasks/{id}/pay")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> markPaid(
            @PathVariable("id") String taskId,
            @RequestBody(required = false) Map<String, String> body) {
        return taskRepo.findById(taskId).map(t -> {
            t.setPaymentStatus("PAID");
            t.setPaidAt(Instant.now());
            t.setUpdatedAt(Instant.now());
            if (body != null && body.containsKey("method"))
                t.setPaymentMethod(body.get("method"));
            taskRepo.save(t);
            return ResponseEntity.ok(Map.of("status", "PAID"));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── PUT /api/admin/contractors/tasks/{id}/status ──────────────────────
    @PutMapping("/tasks/{id}/status")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> updateStatus(
            @PathVariable("id") String taskId,
            @RequestBody Map<String, String> body) {
        return taskRepo.findById(taskId).map(t -> {
            t.setStatus(body.getOrDefault("status", t.getStatus()));
            if ("COMPLETE".equals(t.getStatus()))
                t.setCompletedAt(Instant.now());
            t.setUpdatedAt(Instant.now());
            taskRepo.save(t);
            return ResponseEntity.ok(Map.of("status", t.getStatus()));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── DELETE /api/admin/contractors/tasks/{id} ──────────────────────────
    @DeleteMapping("/tasks/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> deleteTask(@PathVariable("id") String taskId) {
        if (!taskRepo.existsById(taskId)) return ResponseEntity.notFound().build();
        taskRepo.deleteById(taskId);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }
}
