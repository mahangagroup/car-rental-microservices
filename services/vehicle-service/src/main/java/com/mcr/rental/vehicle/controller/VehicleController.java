package com.mcr.rental.vehicle.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcr.rental.vehicle.client.ReviewClient;
import com.mcr.rental.vehicle.dto.VehicleDto;
import com.mcr.rental.vehicle.model.Vehicle;
import com.mcr.rental.vehicle.repo.VehicleRepository;
import com.mcr.rental.vehicle.service.S3ImageService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleRepository repo;
    private final ReviewClient      reviewClient;
    private final ObjectMapper      objectMapper;
    private final S3ImageService    s3ImageService;

    public VehicleController(VehicleRepository repo, ReviewClient reviewClient,
                              ObjectMapper objectMapper, S3ImageService s3ImageService) {
        this.repo           = repo;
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
        dto.setDailyRate(v.getDailyRate());
        dto.setLocation(v.getLocation());
        dto.setImageUrl(v.getImageUrl());
        if (includeRating) {
            dto.setAverageRating(reviewClient.getAverageRatingForVehicle(v.getId()));
        }
        return dto;
    }

    @GetMapping
    public List<VehicleDto> list() {
        return repo.findAll().stream()
            .map(v -> toDto(v, true))
            .collect(Collectors.toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleDto> get(@PathVariable("id") String id) {
        return repo.findById(id)
            .map(v -> ResponseEntity.ok(toDto(v, true)))
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> create(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        try {
            Vehicle v = objectMapper.readValue(dataJson, Vehicle.class);
            if (v.getStatus() == null) v.setStatus("AVAILABLE");

            // Upload first image to S3
            if (images != null && !images.isEmpty() && !images.get(0).isEmpty()) {
                String imageUrl = s3ImageService.uploadImage(images.get(0));
                v.setImageUrl(imageUrl);
            }

            Vehicle saved = repo.save(v);
            return ResponseEntity.ok(toDto(saved, false));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "Failed to create vehicle: " + e.getMessage())
            );
        }
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> createJson(@RequestBody Vehicle v) {
        if (v.getStatus() == null) v.setStatus("AVAILABLE");
        Vehicle saved = repo.save(v);
        return ResponseEntity.ok(toDto(saved, false));
    }
}