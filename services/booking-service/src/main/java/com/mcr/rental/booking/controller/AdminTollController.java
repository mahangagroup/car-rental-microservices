package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Toll;
import com.mcr.rental.booking.repo.TollRepository;
import com.mcr.rental.booking.service.TollService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Toll tracker (admin only)
 *   POST /api/admin/tolls/upload         - NTTA transaction history (.xlsx)
 *   GET  /api/admin/tolls[?status=]      - list tolls, newest first
 *   POST /api/admin/tolls/rematch        - retry matching for UNMATCHED tolls
 *   POST /api/admin/tolls/invoice        - { bookingId, tollIds[], adminFee }
 *   POST /api/admin/tolls/status         - { tollIds[], status }
 *   POST /api/admin/tolls/sync-payments  - pull paid status from Stripe
 */
@RestController
@RequestMapping("/api/admin/tolls")
public class AdminTollController {

    private final TollService tollService;
    private final TollRepository tollRepo;

    public AdminTollController(TollService tollService, TollRepository tollRepo) {
        this.tollService = tollService;
        this.tollRepo = tollRepo;
    }

    private static boolean isAdmin(String role) {
        return role != null && role.toUpperCase().contains("ADMIN");
    }

    private static ResponseEntity<?> err(int code, String msg) {
        return ResponseEntity.status(code).body(Map.of("error", msg == null ? "Unexpected error" : msg));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(@RequestPart("file") MultipartFile file,
                                    @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).build();
        try {
            return ResponseEntity.ok(tollService.importFile(file.getInputStream()));
        } catch (IllegalArgumentException e) {
            return err(400, e.getMessage());
        } catch (Exception e) {
            return err(500, "Could not read the file: " + e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<?> list(@RequestParam(required = false) String status,
                                  @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).build();
        List<Toll> list = status != null && !status.isBlank() ? tollRepo.findByStatus(status) : tollRepo.findAll();
        list = list.stream()
            .sorted(Comparator.comparing((Toll t) -> t.entryTime == null ? Instant.EPOCH : t.entryTime).reversed())
            .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @PostMapping("/rematch")
    public ResponseEntity<?> rematch(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).build();
        try { return ResponseEntity.ok(tollService.rematch()); }
        catch (Exception e) { return err(500, e.getMessage()); }
    }

    @PostMapping("/invoice")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> invoice(@RequestBody Map<String, Object> body,
                                     @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).build();
        try {
            String bookingId = String.valueOf(body.get("bookingId"));
            List<String> ids = (List<String>) body.getOrDefault("tollIds", List.of());
            double fee = body.get("adminFee") == null ? 0 : Double.parseDouble(body.get("adminFee").toString());
            return ResponseEntity.ok(tollService.invoiceBooking(bookingId, ids, fee));
        } catch (IllegalArgumentException e) {
            return err(400, e.getMessage());
        } catch (Exception e) {
            return err(500, e.getMessage());
        }
    }

    @PostMapping("/status")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> status(@RequestBody Map<String, Object> body,
                                    @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).build();
        try {
            List<String> ids = (List<String>) body.getOrDefault("tollIds", List.of());
            String status = String.valueOf(body.get("status"));
            return ResponseEntity.ok(Map.of("updated", tollService.setStatus(ids, status)));
        } catch (IllegalArgumentException e) {
            return err(400, e.getMessage());
        } catch (Exception e) {
            return err(500, e.getMessage());
        }
    }

    @PostMapping("/sync-payments")
    public ResponseEntity<?> sync(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).build();
        try { return ResponseEntity.ok(tollService.syncPayments()); }
        catch (Exception e) { return err(500, e.getMessage()); }
    }
}
