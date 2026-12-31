package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.CollectionsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** PAYMENT_PLAN: POST /api/admin/collections/{bookingId}/plan  { items: [{date, time, amount}], note } */
@RestController
@RequestMapping("/api/admin/collections")
public class AdminCollectionsPlanController {

    private final CollectionsService service;

    public AdminCollectionsPlanController(CollectionsService service) {
        this.service = service;
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/{bookingId}/plan")
    public ResponseEntity<?> setPlan(@PathVariable("bookingId") String bookingId,
                                     @RequestHeader(value = "X-User-Role", required = false) String role,
                                     @RequestHeader(value = "X-User-Id", required = false) String adminId,
                                     @RequestBody Map<String, Object> body) {
        if (role == null || !role.contains("ADMIN"))
            return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        try {
            List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
            String note = body.get("note") == null ? "" : body.get("note").toString();
            service.setPlan(bookingId, items, note, adminId);
            return ResponseEntity.ok(Map.of("status", "saved"));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
