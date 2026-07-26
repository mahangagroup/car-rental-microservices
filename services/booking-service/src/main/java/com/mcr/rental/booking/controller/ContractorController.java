package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Contractor;
import com.mcr.rental.booking.model.ContractorTask;
import com.mcr.rental.booking.repo.ContractorRepository;
import com.mcr.rental.booking.repo.ContractorTaskRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.service.S3UploadService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Public + contractor-facing endpoints:
 *
 * POST /api/contractors/apply              — submit contractor application
 * POST /api/contractors/dl-upload         — upload DL photo (authenticated)
 * GET  /api/contractors/me                — get my contractor profile
 * GET  /api/contractors/my-tasks          — get tasks assigned to me
 * PUT  /api/contractors/tasks/{id}/start  — mark task in progress
 * PUT  /api/contractors/tasks/{id}/complete — mark task complete + upload photo
 * GET  /api/contractors/approved          — list approved contractors (admin use)
 */
@RestController
@RequestMapping("/api/contractors")
public class ContractorController {

    private final ContractorRepository     contractorRepo;
    private final ContractorTaskRepository taskRepo;
    private final BookingEmailService      emailService;
    private final S3UploadService          s3;
    private final WebClient                authClient;

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    public ContractorController(ContractorRepository contractorRepo,
                                 ContractorTaskRepository taskRepo,
                                 BookingEmailService emailService,
                                 S3UploadService s3,
                                 @Value("${auth.service.url:http://auth-service.railway.internal:80}") String authUrl) {
        this.contractorRepo = contractorRepo;
        this.taskRepo       = taskRepo;
        this.emailService   = emailService;
        this.s3             = s3;
        this.authClient     = WebClient.builder().baseUrl(authUrl).build();
    }

    // ── POST /api/contractors/apply ───────────────────────────────────────
    @PostMapping("/apply")
    public ResponseEntity<?> apply(@RequestBody Map<String, Object> body) {
        String email = body.getOrDefault("email", "").toString().trim().toLowerCase();
        String name  = body.getOrDefault("name", "").toString().trim();
        String phone = body.getOrDefault("phone", "").toString().trim();

        if (email.isBlank() || name.isBlank() || phone.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Name, email and phone are required"));

        // Check for duplicate application
        if (contractorRepo.findByEmail(email).isPresent())
            return ResponseEntity.badRequest().body(Map.of("error", "An application with this email already exists"));

        // Register user account in auth-service with CONTRACTOR role
        String tempPassword = "MCR" + System.currentTimeMillis();
        String userId = null;
        try {
            Map result = authClient.post()
                .uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(
                    "email",    email,
                    "password", tempPassword,
                    "name",     name,
                    "phone",    phone,
                    "roles",    List.of("CONTRACTOR")
                ))
                .retrieve()
                .bodyToMono(Map.class)
                .block();
            if (result != null) userId = result.getOrDefault("userId", "").toString();
        } catch (Exception e) {
            System.err.println("[Contractor] Failed to register user: " + e.getMessage());
        }

        // Create contractor record
        Contractor c = new Contractor();
        c.setUserId(userId);
        c.setName(name);
        c.setEmail(email);
        c.setPhone(phone);
        c.setCashAppHandle(body.getOrDefault("cashAppHandle", "").toString());
        c.setZelleHandle(body.getOrDefault("zelleHandle", "").toString());
        c.setHasOwnVehicle(Boolean.parseBoolean(body.getOrDefault("hasOwnVehicle", "false").toString()));
        c.setVehicleDescription(body.getOrDefault("vehicleDescription", "").toString());
        c.setBackgroundNote(body.getOrDefault("backgroundNote", "").toString());
        c.setDlStatus("NONE");
        c.setStatus("PENDING_REVIEW");
        c.setAppliedAt(Instant.now());
        c.setCreatedAt(Instant.now());
        c.setUpdatedAt(Instant.now());

        // Parse services list
        try {
            @SuppressWarnings("unchecked")
            List<String> services = (List<String>) body.get("services");
            c.setServices(services);
        } catch (Exception ignored) {}

        // Parse zip codes
        try {
            @SuppressWarnings("unchecked")
            List<String> zips = (List<String>) body.get("zipCodes");
            c.setZipCodes(zips);
        } catch (Exception ignored) {}

        contractorRepo.save(c);

        // Notify admin
        try {
            emailService.sendRawEmail("support@drivemcr.com",
                "🔧 New Contractor Application — " + name,
                "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                "<h2 style='color:#1565C0;'>🔧 New Contractor Application</h2>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr><td style='padding:8px;color:#666;'>Name</td><td style='padding:8px;font-weight:bold;'>" + name + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Email</td><td style='padding:8px;'>" + email + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Phone</td><td style='padding:8px;'>" + phone + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>CashApp</td><td style='padding:8px;'>" + c.getCashAppHandle() + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Has Own Vehicle</td><td style='padding:8px;'>" + (c.isHasOwnVehicle() ? "Yes — " + c.getVehicleDescription() : "No") + "</td></tr>" +
                "</table>" +
                "<div style='margin-top:16px;'>" +
                "<a href='" + baseUrl + "/admin' style='background:#1565C0;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>Review in Admin →</a>" +
                "</div></div>");
        } catch (Exception e) {
            System.err.println("[Contractor] Failed to send admin notification: " + e.getMessage());
        }

        System.out.println("[Contractor] New application from " + name + " (" + email + ")");
        return ResponseEntity.ok(Map.of(
            "status",        "PENDING_REVIEW",
            "contractorId",  c.getId(),
            "message",       "Application submitted! Please upload your driver license to complete your application.",
            "userId",        userId != null ? userId : ""
        ));
    }

    // ── POST /api/contractors/dl-upload ───────────────────────────────────
    @PostMapping(value = "/dl-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadDl(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestPart("file") MultipartFile file) {

        Optional<Contractor> opt = contractorRepo.findByUserId(userId);
        if (opt.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "Contractor profile not found"));

        Contractor c = opt.get();
        try {
            String dlUrl = s3.upload(file, "contractor-licenses/" + userId);
            c.setDlPhotoUrl(dlUrl);
            c.setDlStatus("PENDING_REVIEW");
            c.setDlUploadedAt(Instant.now());
            c.setUpdatedAt(Instant.now());
            contractorRepo.save(c);

            // Notify admin
            emailService.sendRawEmail("support@drivemcr.com",
                "🪪 Contractor DL Uploaded — " + c.getName(),
                "<div style='font-family:Arial;padding:20px;'>" +
                "<h2 style='color:#f57c00;'>🪪 Contractor DL Ready for Review</h2>" +
                "<p><strong>" + c.getName() + "</strong> (" + c.getEmail() + ") has uploaded their driver license.</p>" +
                "<p><a href='" + dlUrl + "' target='_blank'>View DL Photo →</a></p>" +
                "<a href='" + baseUrl + "/admin' style='background:#1565C0;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;margin-top:12px;'>Review in Admin →</a>" +
                "</div>");

            return ResponseEntity.ok(Map.of("status", "PENDING_REVIEW", "dlPhotoUrl", dlUrl));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Upload failed: " + e.getMessage()));
        }
    }

    // ── GET /api/contractors/me ───────────────────────────────────────────
    @GetMapping("/me")
    public ResponseEntity<?> getMyProfile(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return contractorRepo.findByUserId(userId)
            .map(c -> ResponseEntity.ok((Object) c))
            .orElse(ResponseEntity.notFound().build());
    }

    // ── GET /api/contractors/my-tasks ─────────────────────────────────────
    @GetMapping("/my-tasks")
    public ResponseEntity<?> getMyTasks(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        Optional<Contractor> opt = contractorRepo.findByUserId(userId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        List<ContractorTask> tasks = taskRepo.findByContractorId(opt.get().getId());
        return ResponseEntity.ok(tasks);
    }

    // ── PUT /api/contractors/tasks/{id}/start ─────────────────────────────
    @PutMapping("/tasks/{id}/start")
    public ResponseEntity<?> startTask(
            @PathVariable("id") String taskId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return taskRepo.findById(taskId).map(t -> {
            t.setStatus("IN_PROGRESS");
            t.setStartedAt(Instant.now());
            t.setUpdatedAt(Instant.now());
            taskRepo.save(t);
            return ResponseEntity.ok(Map.of("status", "IN_PROGRESS"));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── PUT /api/contractors/tasks/{id}/complete ──────────────────────────
    @PutMapping(value = "/tasks/{id}/complete", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> completeTask(
            @PathVariable("id") String taskId,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            @RequestPart(value = "notes", required = false) String notes) {

        return taskRepo.findById(taskId).map(t -> {
            try {
                if (photo != null && !photo.isEmpty()) {
                    String photoUrl = s3.upload(photo, "contractor-tasks/" + taskId);
                    t.setCompletionPhotoUrl(photoUrl);
                }
                t.setStatus("COMPLETE");
                t.setCompletedAt(Instant.now());
                t.setUpdatedAt(Instant.now());
                if (notes != null) t.setCompletionNotes(notes);
                taskRepo.save(t);

                // Notify admin
                try {
                    emailService.sendRawEmail("support@drivemcr.com",
                        "✅ Task Completed — " + t.getTaskType(),
                        "<div style='font-family:Arial;padding:20px;'>" +
                        "<h2 style='color:#2e7d32;'>✅ Contractor Task Completed</h2>" +
                        "<p>Task <strong>" + t.getTaskType() + "</strong> has been marked complete.</p>" +
                        (t.getCompletionPhotoUrl() != null ? "<p><a href='" + t.getCompletionPhotoUrl() + "'>View completion photo →</a></p>" : "") +
                        (notes != null ? "<p>Notes: " + notes + "</p>" : "") +
                        "</div>");
                } catch (Exception ignored) {}

                return ResponseEntity.ok(Map.of("status", "COMPLETE"));
            } catch (Exception e) {
                return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
            }
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── GET /api/contractors/approved ─────────────────────────────────────
    @GetMapping("/approved")
    public ResponseEntity<?> getApproved() {
        List<Contractor> approved = contractorRepo.findByStatus("APPROVED");
        return ResponseEntity.ok(approved.stream().map(c -> Map.of(
            "id",            c.getId(),
            "name",          c.getName() != null ? c.getName() : "",
            "phone",         c.getPhone() != null ? c.getPhone() : "",
            "cashAppHandle", c.getCashAppHandle() != null ? c.getCashAppHandle() : "",
            "zelleHandle",   c.getZelleHandle() != null ? c.getZelleHandle() : "",
            "services",      c.getServices() != null ? c.getServices() : List.of()
        )).toList());
    }
}
