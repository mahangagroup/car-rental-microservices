package com.mcr.rental.vehicle.controller;

import com.mcr.rental.vehicle.client.ReviewClient;
import com.mcr.rental.vehicle.dto.VehicleDto;
import com.mcr.rental.vehicle.model.Vehicle;
import com.mcr.rental.vehicle.repo.VehicleRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

  private final VehicleRepository repo;
  private final ReviewClient reviewClient;

  public VehicleController(VehicleRepository repo, ReviewClient reviewClient) {
    this.repo = repo;
    this.reviewClient = reviewClient;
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
  public ResponseEntity<VehicleDto> get(@PathVariable String id) {
    return repo.findById(id)
        .map(v -> ResponseEntity.ok(toDto(v, true)))
        .orElse(ResponseEntity.notFound().build());
  }

  @PostMapping
  public Vehicle create(@RequestBody Vehicle v) {
    if (v.getStatus() == null) v.setStatus("AVAILABLE");
    return repo.save(v);
  }
}
