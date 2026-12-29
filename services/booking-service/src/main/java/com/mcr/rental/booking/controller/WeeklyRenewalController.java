package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.WeeklyRenewalService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class WeeklyRenewalController {

    private final WeeklyRenewalService service;

    public WeeklyRenewalController(WeeklyRenewalService service) { this.service = service; }

    private boolean isAdmin(String role) { return role != null && role.toUpperCase().contains("ADMIN"); }

    /** POST /api/admin/bookings/{id}/weekly-renewal   body {"total":400}  (0 turns it off) */
    @PostMapping("/api/admin/bookings/{id}/weekly-renewal")
    public ResponseEntity<?> enable(@PathVariable("id") String bookingId,
                                    @RequestHeader(value = "X-User-Role", required = false) String role,
                                    @RequestBody Map<String, Object> body) {
        if (!isAdmin(role)) return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        double total;
        try { total = Double.parseDouble(String.valueOf(body.getOrDefault("total", "0"))); }
        catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "total must be a number")); }
        Map<String, Object> r = service.setEnabled(bookingId, total);
        return r.containsKey("error") ? ResponseEntity.status(404).body(r) : ResponseEntity.ok(r);
    }

    /** POST /api/admin/bookings/weekly-renewal-run  — run the renewal cycle now */
    @PostMapping("/api/admin/bookings/weekly-renewal-run")
    public ResponseEntity<?> run(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        return ResponseEntity.ok(service.runCycle());
    }

    /** Public pay page data: GET /api/bookings/weekly-pay/{id} */
    @GetMapping("/api/bookings/weekly-pay/{id}")
    public ResponseEntity<?> payInfo(@PathVariable("id") String bookingId) {
        return ResponseEntity.ok(service.payInfo(bookingId));
    }

    /** Public: POST /api/bookings/weekly-pay/{id}  body {"mode":"full|half|custom","amount":150} -> {"url":...} */
    @PostMapping("/api/bookings/weekly-pay/{id}")
    public ResponseEntity<?> startPayment(@PathVariable("id") String bookingId,
                                          @RequestBody Map<String, Object> body) {
        String mode = String.valueOf(body.getOrDefault("mode", ""));
        Double amount = null;
        try { if (body.get("amount") != null) amount = Double.parseDouble(String.valueOf(body.get("amount"))); }
        catch (Exception ignored) { }
        Map<String, Object> r = service.startPayment(bookingId, mode, amount);
        return r.containsKey("error") ? ResponseEntity.badRequest().body(r) : ResponseEntity.ok(r);
    }

    /** POST /api/admin/bookings/{id}/weekly-call  — phone the renter now about the unpaid week */
    @PostMapping("/api/admin/bookings/{id}/weekly-call")
    public ResponseEntity<?> callNow(@PathVariable("id") String bookingId,
                                     @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!isAdmin(role)) return ResponseEntity.status(403).body(Map.of("error", "Admin required"));
        Map<String, Object> r = service.callNow(bookingId);
        return r.containsKey("error") ? ResponseEntity.badRequest().body(r) : ResponseEntity.ok(r);
    }
}
