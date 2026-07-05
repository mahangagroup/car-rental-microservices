package com.mcr.rental.vehicle.controller;

import com.mcr.rental.vehicle.model.MaintenanceLog;
import com.mcr.rental.vehicle.model.Vehicle;
import com.mcr.rental.vehicle.repo.MaintenanceLogRepository;
import com.mcr.rental.vehicle.repo.VehicleRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/vehicles")
public class MaintenanceController {

    private final MaintenanceLogRepository maintenanceRepo;
    private final VehicleRepository        vehicleRepo;

    public MaintenanceController(MaintenanceLogRepository maintenanceRepo,
                                  VehicleRepository vehicleRepo) {
        this.maintenanceRepo = maintenanceRepo;
        this.vehicleRepo     = vehicleRepo;
    }

    // GET /api/vehicles/{id}/maintenance
    @GetMapping("/{id}/maintenance")
    public ResponseEntity<?> getLogs(@PathVariable("id") String vehicleId) {
        List<MaintenanceLog> logs = maintenanceRepo
            .findByVehicleIdOrderByServiceDateDesc(vehicleId);
        return ResponseEntity.ok(logs);
    }

    // POST /api/vehicles/{id}/maintenance
    @PostMapping("/{id}/maintenance")
    public ResponseEntity<?> addLog(@PathVariable("id") String vehicleId,
                                     @RequestBody Map<String, Object> body,
                                     @RequestHeader(value = "X-User-Id", required = false) String userId) {
        Optional<Vehicle> vOpt = vehicleRepo.findById(vehicleId);
        if (vOpt.isEmpty()) return ResponseEntity.notFound().build();

        MaintenanceLog log = new MaintenanceLog();
        log.setVehicleId(vehicleId);
        log.setServiceType(body.getOrDefault("serviceType", "OTHER").toString());
        log.setDescription(body.getOrDefault("description", "").toString());
        log.setMileageAtService(Integer.parseInt(body.getOrDefault("mileageAtService", "0").toString()));
        log.setNextServiceMileage(Integer.parseInt(body.getOrDefault("nextServiceMileage", "0").toString()));
        log.setCost(Double.parseDouble(body.getOrDefault("cost", "0").toString()));
        log.setServiceProvider(body.getOrDefault("serviceProvider", "").toString());
        log.setNotes(body.getOrDefault("notes", "").toString());
        log.setPerformedBy(userId != null ? userId : "ADMIN");

        String serviceDateStr = body.getOrDefault("serviceDate", "").toString();
        log.setServiceDate(serviceDateStr.isBlank() ? Instant.now() : Instant.parse(serviceDateStr));

        String nextDateStr = body.getOrDefault("nextServiceDate", "").toString();
        if (!nextDateStr.isBlank()) log.setNextServiceDate(Instant.parse(nextDateStr));

        // Update vehicle's current mileage
        Vehicle v = vOpt.get();
        if (log.getMileageAtService() > 0) {
            v.setCurrentMileage(log.getMileageAtService());
            vehicleRepo.save(v);
        }

        maintenanceRepo.save(log);
        return ResponseEntity.ok(log);
    }

    // DELETE /api/vehicles/{id}/maintenance/{logId}
    @DeleteMapping("/{id}/maintenance/{logId}")
    public ResponseEntity<?> deleteLog(@PathVariable("id") String vehicleId,
                                        @PathVariable("logId") String logId) {
        maintenanceRepo.deleteById(logId);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }
}
