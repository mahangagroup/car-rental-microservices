package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.RentalSettings;
import com.mcr.rental.booking.repo.RentalSettingsRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rental-settings")
public class RentalSettingsController {

    private final RentalSettingsRepository repo;

    public RentalSettingsController(RentalSettingsRepository repo) {
        this.repo = repo;
    }

    // GET /api/rental-settings — public (frontend needs pickup times)
    @GetMapping
    public ResponseEntity<RentalSettings> getSettings() {
        return ResponseEntity.ok(getOrCreate());
    }

    // PUT /api/rental-settings — admin only
    @PutMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER')")
    public ResponseEntity<RentalSettings> updateSettings(
            @RequestBody RentalSettings incoming,
            @RequestHeader(value = "X-User-Id", required = false) String adminId) {

        RentalSettings current = getOrCreate();

        if (incoming.getMinLeadTimeHours() >= 0)
            current.setMinLeadTimeHours(incoming.getMinLeadTimeHours());
        if (incoming.getAllowedPickupTimes() != null && !incoming.getAllowedPickupTimes().isEmpty())
            current.setAllowedPickupTimes(incoming.getAllowedPickupTimes());
        if (incoming.getDayCalculationMethod() != null)
            current.setDayCalculationMethod(incoming.getDayCalculationMethod());
        if (incoming.getDropoffBufferHours() >= 0)
            current.setDropoffBufferHours(incoming.getDropoffBufferHours());
        current.setSameDayBookingAllowed(incoming.isSameDayBookingAllowed());
        current.setDefaultHostCommission(incoming.getDefaultHostCommission());
        current.setUpdatedBy(adminId);
        current.setUpdatedAt(Instant.now());

        return ResponseEntity.ok(repo.save(current));
    }

    // GET /api/rental-settings/pickup-times — convenience endpoint for frontend
    @GetMapping("/pickup-times")
    public ResponseEntity<?> getPickupTimes() {
        return ResponseEntity.ok(Map.of(
            "times",           getOrCreate().getAllowedPickupTimes(),
            "minLeadTimeHours", getOrCreate().getMinLeadTimeHours()
        ));
    }

    private RentalSettings getOrCreate() {
        return repo.findById("global").orElseGet(() -> {
            RentalSettings defaults = new RentalSettings();
            defaults.setId("global");
            return repo.save(defaults);
        });
    }
}
