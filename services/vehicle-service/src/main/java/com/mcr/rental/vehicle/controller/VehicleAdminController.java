package com.mcr.rental.vehicle.controller;

import com.mcr.rental.vehicle.model.Vehicle;
import com.mcr.rental.vehicle.model.VehicleBlockedDate;
import com.mcr.rental.vehicle.model.VehiclePriceOverride;
import com.mcr.rental.vehicle.repo.VehicleBlockedDateRepository;
import com.mcr.rental.vehicle.repo.VehiclePriceOverrideRepository;
import com.mcr.rental.vehicle.repo.VehicleRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleAdminController {

    private final VehicleRepository vehicleRepo;
    private final VehicleBlockedDateRepository blockedRepo;
    private final VehiclePriceOverrideRepository priceRepo;

    public VehicleAdminController(VehicleRepository vehicleRepo,
                                   VehicleBlockedDateRepository blockedRepo,
                                   VehiclePriceOverrideRepository priceRepo) {
        this.vehicleRepo = vehicleRepo;
        this.blockedRepo = blockedRepo;
        this.priceRepo   = priceRepo;
    }

    // -----------------------------------------------------------------------
    // BLOCKED DATES
    // -----------------------------------------------------------------------

    @GetMapping("/{id}/blocked-dates")
    
    public ResponseEntity<?> getBlockedDates(@PathVariable("id") String id) {
        return ResponseEntity.ok(blockedRepo.findByVehicleId(id));
    }

    @PostMapping("/{id}/blocked-dates")
    public ResponseEntity<?> blockDates(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Id",   required = false) String adminId,
            @RequestHeader(value = "X-User-Role",  required = false) String userRole,
            @RequestBody Map<String, String> body) {
        // Allow ADMIN users or internal service calls (turo-sync)
        System.out.println(">>> blockDates called: adminId=" + adminId + " userRole=" + userRole);
        boolean isAdmin    = "ADMIN".equals(userRole);
        boolean isInternal = "turo-sync".equals(adminId) || "ADMIN".equals(adminId);
        System.out.println(">>> isAdmin=" + isAdmin + " isInternal=" + isInternal);
        if (!isAdmin && !isInternal) {
            System.out.println(">>> BLOCKED: returning 403");
            return ResponseEntity.status(403).body(Map.of("error", "Forbidden"));
        }

        String start  = body.get("startDate");
        String end    = body.get("endDate");
        String reason = body.getOrDefault("reason", "MAINTENANCE");

        if (start == null || end == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "startDate and endDate required"));
        }

        Instant startInst, endInst;
        try {
            startInst = Instant.parse(start);
            endInst   = Instant.parse(end);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Dates must be ISO-8601, e.g. 2026-04-01T00:00:00Z"));
        }

        if (!endInst.isAfter(startInst)) {
            return ResponseEntity.badRequest().body(Map.of("error", "endDate must be after startDate"));
        }

        if (vehicleRepo.findById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        VehicleBlockedDate blocked = new VehicleBlockedDate(id, startInst, endInst, reason, adminId);
        blockedRepo.save(blocked);

        if (reason.equalsIgnoreCase("UNAVAILABLE")) {
            vehicleRepo.findById(id).ifPresent(v -> {
                v.setStatus("UNAVAILABLE");
                vehicleRepo.save(v);
            });
        }

        return ResponseEntity.ok(blocked);
    }

    @DeleteMapping("/{id}/blocked-dates/{blockedId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> removeBlock(
            @PathVariable("id") String id,
            @PathVariable("blockedId") String blockedId) {

        Optional<VehicleBlockedDate> opt = blockedRepo.findById(blockedId);
        if (opt.isEmpty() || !opt.get().getVehicleId().equals(id)) {
            return ResponseEntity.notFound().build();
        }
        blockedRepo.deleteById(blockedId);

        List<VehicleBlockedDate> remaining = blockedRepo.findByVehicleId(id);
        if (remaining.isEmpty()) {
            vehicleRepo.findById(id).ifPresent(v -> {
                v.setStatus("AVAILABLE");
                vehicleRepo.save(v);
            });
        }

        return ResponseEntity.ok(Map.of("status", "removed"));
    }

    // -----------------------------------------------------------------------
    // PRICE OVERRIDES
    // -----------------------------------------------------------------------

    @GetMapping("/{id}/price-overrides")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> getPriceOverrides(@PathVariable("id") String id) {
        return ResponseEntity.ok(priceRepo.findByVehicleId(id));
    }

    @PostMapping("/{id}/price-overrides")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> addPriceOverride(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody Map<String, Object> body) {

        if (vehicleRepo.findById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        double newRate = 0;
        Double newWeeklyRate = null;
        Double newMonthlyRate = null;
        if (body.containsKey("newDailyRate") && !body.get("newDailyRate").toString().isBlank()) {
            try { newRate = Double.parseDouble(body.get("newDailyRate").toString()); }
            catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "newDailyRate must be a number")); }
        }
        if (body.containsKey("newWeeklyRate") && !body.get("newWeeklyRate").toString().isBlank()) {
            try { newWeeklyRate = Double.parseDouble(body.get("newWeeklyRate").toString()); }
            catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "newWeeklyRate must be a number")); }
        }
        if (body.containsKey("newMonthlyRate") && !body.get("newMonthlyRate").toString().isBlank()) {
            try { newMonthlyRate = Double.parseDouble(body.get("newMonthlyRate").toString()); }
            catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "newMonthlyRate must be a number")); }
        }
        if (newRate == 0 && newWeeklyRate == null && newMonthlyRate == null)
            return ResponseEntity.badRequest().body(Map.of("error", "At least one rate is required"));

        boolean permanent = Boolean.parseBoolean(body.getOrDefault("permanent", "false").toString());
        String  note      = body.getOrDefault("note", "").toString();

        final double finalNewRate = newRate;
        final Double finalWeeklyRate = newWeeklyRate;
        final Double finalMonthlyRate = newMonthlyRate;

        VehiclePriceOverride override = new VehiclePriceOverride();
        override.setVehicleId(id);
        override.setNewDailyRate(finalNewRate);
        override.setNewWeeklyRate(finalWeeklyRate);
        override.setNewMonthlyRate(finalMonthlyRate);
        override.setPermanent(permanent);
        override.setNote(note);
        override.setCreatedBy(adminId);
        override.setCreatedAt(Instant.now());

        if (permanent) {
            vehicleRepo.findById(id).ifPresent(v -> {
                if (finalNewRate > 0) v.setDailyRate(java.math.BigDecimal.valueOf(finalNewRate));
                if (finalWeeklyRate != null) v.setWeeklyRate(java.math.BigDecimal.valueOf(finalWeeklyRate));
                if (finalMonthlyRate != null) v.setMonthlyRate(java.math.BigDecimal.valueOf(finalMonthlyRate));
                vehicleRepo.save(v);
            });
            priceRepo.findByVehicleIdAndPermanentTrue(id).ifPresent(priceRepo::delete);
        } else {
            String start = body.getOrDefault("startDate", "").toString();
            String end   = body.getOrDefault("endDate", "").toString();
            if (start.isBlank() || end.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "startDate and endDate required for temporary override"));
            }
            try {
                override.setStartDate(Instant.parse(start));
                override.setEndDate(Instant.parse(end));
            } catch (Exception e) {
                return ResponseEntity.badRequest().body(Map.of("error", "Dates must be ISO-8601"));
            }
        }

        priceRepo.save(override);
        return ResponseEntity.ok(override);
    }

    @DeleteMapping("/{id}/price-overrides/{overrideId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> removeOverride(
            @PathVariable("id") String id,
            @PathVariable("overrideId") String overrideId) {

        Optional<VehiclePriceOverride> opt = priceRepo.findById(overrideId);
        if (opt.isEmpty() || !opt.get().getVehicleId().equals(id)) {
            return ResponseEntity.notFound().build();
        }
        priceRepo.deleteById(overrideId);
        return ResponseEntity.ok(Map.of("status", "removed"));
    }
}