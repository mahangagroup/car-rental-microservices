package com.mcr.rental.vehicle.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcr.rental.vehicle.client.ReviewClient;
import com.mcr.rental.vehicle.dto.VehicleDto;
import com.mcr.rental.vehicle.model.Vehicle;
import com.mcr.rental.vehicle.repo.VehicleRepository;
import com.mcr.rental.vehicle.service.S3ImageService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.mcr.rental.vehicle.repo.VehiclePriceOverrideRepository;
import com.mcr.rental.vehicle.model.VehiclePriceOverride;
import java.time.Instant;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleRepository         repo;
    private final VehiclePriceOverrideRepository priceRepo;
    private final ReviewClient              reviewClient;
    private final ObjectMapper              objectMapper;
    private final S3ImageService            s3ImageService;

    public VehicleController(VehicleRepository repo,
                              VehiclePriceOverrideRepository priceRepo,
                              ReviewClient reviewClient,
                              ObjectMapper objectMapper,
                              S3ImageService s3ImageService) {
        this.repo           = repo;
        this.priceRepo      = priceRepo;
        this.reviewClient   = reviewClient;
        this.objectMapper   = objectMapper;
        this.s3ImageService = s3ImageService;
    }

    private VehicleDto toDto(Vehicle v, boolean includeRating) {
        VehicleDto dto = new VehicleDto();
        dto.setId(v.getId());
        dto.setMake(v.getMake());
        dto.setModel(v.getModel());
        dto.setYear(v.getYear());
        dto.setPlate(v.getPlate());
        dto.setStatus(v.getStatus());
        dto.setLocation(v.getLocation());
        dto.setDescription(v.getDescription());
        dto.setTransmission(v.getTransmission());
        dto.setFuelType(v.getFuelType());
        dto.setMpg(v.getMpg());
        dto.setSeats(v.getSeats());
        dto.setMinAge(v.getMinAge());
        dto.setImageUrl(v.getImageUrl());
        dto.setPhotoUrls(v.getPhotoUrls());
        dto.setDailyRate(v.getDailyRate());
        dto.setWeeklyRate(v.getWeeklyRate());
        dto.setMonthlyRate(v.getMonthlyRate());
        dto.setMileageType(v.getMileageType());
        dto.setMilesPerDay(v.getMilesPerDay());
        dto.setExtraMileRate(v.getExtraMileRate());
        dto.setRideshareEligible(v.isRideshareEligible());
        dto.setRideshareUnlimitedMiles(v.isRideshareUnlimitedMiles());
        dto.setFeatures(v.getFeatures());
        dto.setNoSmoking(v.isNoSmoking());
        dto.setPetFriendly(v.isPetFriendly());
        dto.setNoOffRoading(v.isNoOffRoading());
        dto.setCustomRules(v.getCustomRules());
        dto.setPickupLocationIds(v.getPickupLocationIds());
        dto.setHostId(v.getHostId());
        dto.setDeliveryAvailable(v.isDeliveryAvailable());
        dto.setDeliveryFee(v.getDeliveryFee() != null ? v.getDeliveryFee().doubleValue() : null);
        dto.setDeliveryRadiusMiles(v.getDeliveryRadiusMiles());
        if (includeRating) {
            dto.setAverageRating(reviewClient.getAverageRatingForVehicle(v.getId()));
        }
        return dto;
    }

    // ── GET /api/vehicles — public list ───────────────────────────────────
    @GetMapping
    public List<VehicleDto> list() {
        Instant now = Instant.now();
        return repo.findAll().stream()
            .map(v -> {
                priceRepo.findActiveOverride(v.getId(), now).ifPresent(o -> {
                    if (o.getNewDailyRate() > 0)
                        v.setDailyRate(java.math.BigDecimal.valueOf(o.getNewDailyRate()));
                    if (o.getNewWeeklyRate() != null)
                        v.setWeeklyRate(java.math.BigDecimal.valueOf(o.getNewWeeklyRate()));
                    if (o.getNewMonthlyRate() != null)
                        v.setMonthlyRate(java.math.BigDecimal.valueOf(o.getNewMonthlyRate()));
                });
                return toDto(v, true);
            })
            .collect(Collectors.toList());
    }

    // ── GET /api/vehicles/{id} — public ───────────────────────────────────
    @GetMapping("/{id}")
    public ResponseEntity<VehicleDto> get(@PathVariable("id") String id) {
        return repo.findById(id)
            .map(v -> {
                // Apply active temporary price override if exists
                priceRepo.findActiveOverride(id, Instant.now()).ifPresent(o -> {
                    if (o.getNewDailyRate() > 0)
                        v.setDailyRate(java.math.BigDecimal.valueOf(o.getNewDailyRate()));
                    if (o.getNewWeeklyRate() != null)
                        v.setWeeklyRate(java.math.BigDecimal.valueOf(o.getNewWeeklyRate()));
                    if (o.getNewMonthlyRate() != null)
                        v.setMonthlyRate(java.math.BigDecimal.valueOf(o.getNewMonthlyRate()));
                });
                return ResponseEntity.ok(toDto(v, true));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    // ── POST /api/vehicles — create with multipart ────────────────────────
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> create(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "mainImage", required = false) MultipartFile mainImage,
            @RequestPart(value = "images",    required = false) List<MultipartFile> images) {
        try {
            Vehicle v = objectMapper.readValue(dataJson, Vehicle.class);
            if (v.getStatus() == null) v.setStatus("AVAILABLE");
            if (mainImage != null && !mainImage.isEmpty())
                v.setImageUrl(s3ImageService.uploadImage(mainImage));
            if (images != null && !images.isEmpty()) {
                List<String> urls = new ArrayList<>();
                for (MultipartFile f : images) if (!f.isEmpty()) urls.add(s3ImageService.uploadImage(f));
                v.setPhotoUrls(urls);
            }
            return ResponseEntity.ok(toDto(repo.save(v), false));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to create vehicle: " + e.getMessage()));
        }
    }

    // ── POST /api/vehicles — JSON fallback ────────────────────────────────
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> createJson(@RequestBody Vehicle v) {
        if (v.getStatus() == null) v.setStatus("AVAILABLE");
        return ResponseEntity.ok(toDto(repo.save(v), false));
    }

    // ── PUT /api/vehicles/{id} — update ───────────────────────────────────
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> update(
            @PathVariable("id") String id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "mainImage", required = false) MultipartFile mainImage,
            @RequestPart(value = "images",    required = false) List<MultipartFile> images) {
        try {
            Optional<Vehicle> opt = repo.findById(id);
            if (opt.isEmpty()) return ResponseEntity.notFound().build();
            Vehicle updated  = objectMapper.readValue(dataJson, Vehicle.class);
            Vehicle existing = opt.get();

            if (mainImage != null && !mainImage.isEmpty())
                existing.setImageUrl(s3ImageService.uploadImage(mainImage));
            else if (updated.getImageUrl() != null)
                existing.setImageUrl(updated.getImageUrl());

            if (images != null && !images.isEmpty()) {
                List<String> urls = new ArrayList<>();
                for (MultipartFile f : images) if (!f.isEmpty()) urls.add(s3ImageService.uploadImage(f));
                existing.setPhotoUrls(urls);
            } else if (updated.getPhotoUrls() != null) {
                existing.setPhotoUrls(updated.getPhotoUrls());
            }

            existing.setMake(updated.getMake());
            existing.setModel(updated.getModel());
            existing.setYear(updated.getYear());
            existing.setPlate(updated.getPlate());
            existing.setStatus(updated.getStatus());
            existing.setLocation(updated.getLocation());
            existing.setDescription(updated.getDescription());
            existing.setTransmission(updated.getTransmission());
            existing.setFuelType(updated.getFuelType());
            existing.setMpg(updated.getMpg());
            existing.setSeats(updated.getSeats());
            existing.setMinAge(updated.getMinAge());
            existing.setDailyRate(updated.getDailyRate());
            existing.setWeeklyRate(updated.getWeeklyRate());
            existing.setMonthlyRate(updated.getMonthlyRate());
            existing.setMileageType(updated.getMileageType());
            existing.setMilesPerDay(updated.getMilesPerDay());
            existing.setExtraMileRate(updated.getExtraMileRate());
            existing.setRideshareEligible(updated.isRideshareEligible());
            existing.setRideshareUnlimitedMiles(updated.isRideshareUnlimitedMiles());
            existing.setFeatures(updated.getFeatures());
            existing.setNoSmoking(updated.isNoSmoking());
            existing.setPetFriendly(updated.isPetFriendly());
            existing.setNoOffRoading(updated.isNoOffRoading());
            existing.setCustomRules(updated.getCustomRules());
            existing.setPickupLocationIds(updated.getPickupLocationIds());
            existing.setDeliveryAvailable(updated.isDeliveryAvailable());
            existing.setDeliveryRadiusMiles(updated.getDeliveryRadiusMiles());
            existing.setDeliveryFee(updated.getDeliveryFee());

            return ResponseEntity.ok(toDto(repo.save(existing), false));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to update vehicle: " + e.getMessage()));
        }
    }

    // ── DELETE /api/vehicles/{id} ─────────────────────────────────────────
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> delete(@PathVariable("id") String id) {
        if (repo.findById(id).isEmpty()) return ResponseEntity.notFound().build();
        repo.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }
}
