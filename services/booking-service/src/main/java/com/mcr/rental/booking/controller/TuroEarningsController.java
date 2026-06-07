package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.TuroEarnings;
import com.mcr.rental.booking.repo.TuroEarningsRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/turo-earnings")
public class TuroEarningsController {

    private final TuroEarningsRepository repo;

    public TuroEarningsController(TuroEarningsRepository repo) {
        this.repo = repo;
    }

    // POST /api/turo-earnings/vehicle-costs — save vehicle cost data
    @PostMapping("/vehicle-costs")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> saveVehicleCosts(@RequestBody Map<String, Object> body) {
        repo.findTopByOrderByUploadedAtDesc().ifPresent(t -> {
            Object costs = body.get("costs");
            if (costs instanceof Map) {
                t.setVehicleCosts((Map<String, Object>) costs);
                repo.save(t);
            }
        });
        return ResponseEntity.ok(Map.of("status", "saved"));
    }
}

    // GET /api/turo-earnings — load latest saved Turo data
    @GetMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> getLatest() {
        return repo.findTopByOrderByUploadedAtDesc()
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.ok(null));
    }

    // POST /api/turo-earnings — save/overwrite Turo earnings data
    @PostMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> save(@RequestBody TuroEarnings data,
                                   @RequestHeader(value = "X-User-Id", required = false) String userId) {
        // Delete old data and save new — only keep latest upload
        repo.deleteAll();
        data.setUploadedBy(userId != null ? userId : "admin");
        data.setUploadedAt(Instant.now());
        TuroEarnings saved = repo.save(data);
        return ResponseEntity.ok(Map.of(
            "status", "saved",
            "tripCount", saved.getTripCount(),
            "totalEarnings", saved.getTotalEarnings(),
            "uploadedAt", saved.getUploadedAt().toString()
        ));
    }
}
