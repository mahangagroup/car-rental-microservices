package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

/**
 * Admin-only booking status endpoints for customer-friendly outcomes:
 *
 *   POST /api/bookings/{id}/no-vehicle   → NO_VEHICLE   — vehicle unavailable, not the customer's fault
 *   POST /api/bookings/{id}/waitlist     → WAITLISTED   — customer placed on waitlist
 *   POST /api/bookings/{id}/reschedule   → RESCHEDULED  — customer asked to pick new dates
 *
 * None of these flag the customer's account.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingStatusController {

    private final BookingRepository   repo;
    private final BookingEmailService emailService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;

    public BookingStatusController(BookingRepository repo,
                                    BookingEmailService emailService,
                                    UserClient userClient,
                                    VehicleClient vehicleClient) {
        this.repo          = repo;
        this.emailService  = emailService;
        this.userClient    = userClient;
        this.vehicleClient = vehicleClient;
    }

    // ── POST /api/bookings/{id}/no-vehicle ────────────────────────────────
    @PostMapping("/{id}/no-vehicle")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> markNoVehicle(@PathVariable("id") String id,
                                            @RequestBody(required = false) Map<String, String> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        String note = body != null ? body.getOrDefault("note", "") : "";
        b.setStatus("NO_VEHICLE");
        repo.save(b);

        try {
            String userEmail   = userClient.getUserEmail(b.getUserId());
            String userName    = userClient.getUserName(b.getUserId());
            String vehicleName = getVehicleName(b.getVehicleId());
            emailService.sendNoVehicleAvailable(userEmail, userName, b.getId(), vehicleName,
                b.getStartDate(), b.getEndDate(), note);
            System.out.println("[BookingStatus] NO_VEHICLE set for booking " + id + " — customer notified");
        } catch (Exception e) {
            System.err.println("[BookingStatus] Failed to send no-vehicle email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of("status", "NO_VEHICLE", "message", "Customer notified."));
    }

    // ── POST /api/bookings/{id}/waitlist ──────────────────────────────────
    @PostMapping("/{id}/waitlist")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> markWaitlist(@PathVariable("id") String id,
                                           @RequestBody(required = false) Map<String, String> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        String note = body != null ? body.getOrDefault("note", "") : "";
        b.setStatus("WAITLISTED");
        repo.save(b);

        try {
            String userEmail   = userClient.getUserEmail(b.getUserId());
            String userName    = userClient.getUserName(b.getUserId());
            String vehicleName = getVehicleName(b.getVehicleId());
            emailService.sendWaitlisted(userEmail, userName, b.getId(), vehicleName,
                b.getStartDate(), b.getEndDate(), note);
            System.out.println("[BookingStatus] WAITLISTED set for booking " + id + " — customer notified");
        } catch (Exception e) {
            System.err.println("[BookingStatus] Failed to send waitlist email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of("status", "WAITLISTED", "message", "Customer added to waitlist."));
    }

    // ── POST /api/bookings/{id}/reschedule ────────────────────────────────
    @PostMapping("/{id}/reschedule")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<?> markRescheduled(@PathVariable("id") String id,
                                              @RequestBody(required = false) Map<String, String> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        String note = body != null ? body.getOrDefault("note", "") : "";
        b.setStatus("RESCHEDULED");
        repo.save(b);

        try {
            String userEmail   = userClient.getUserEmail(b.getUserId());
            String userName    = userClient.getUserName(b.getUserId());
            String vehicleName = getVehicleName(b.getVehicleId());
            emailService.sendRescheduleRequest(userEmail, userName, b.getId(), vehicleName,
                b.getStartDate(), b.getEndDate(), note);
            System.out.println("[BookingStatus] RESCHEDULED set for booking " + id + " — customer notified");
        } catch (Exception e) {
            System.err.println("[BookingStatus] Failed to send reschedule email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of("status", "RESCHEDULED", "message", "Customer notified to reschedule."));
    }

    // ── Helper ────────────────────────────────────────────────────────────
    private String getVehicleName(String vehicleId) {
        try {
            com.mcr.rental.booking.client.VehicleDto v = vehicleClient.getVehicleById(vehicleId);
            return v != null ? v.getYear() + " " + v.getMake() + " " + v.getModel() : "your vehicle";
        } catch (Exception e) {
            return "your vehicle";
        }
    }
}
