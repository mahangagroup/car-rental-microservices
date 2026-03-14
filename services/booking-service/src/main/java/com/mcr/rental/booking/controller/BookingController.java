package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import org.springframework.http.ResponseEntity;

import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.List;

import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

  private final BookingRepository repo;
  private final VehicleClient vehicleClient;

  public BookingController(BookingRepository repo, VehicleClient vehicleClient) {
  this.repo = repo;
  this.vehicleClient = vehicleClient;
}

  @PostMapping
public ResponseEntity<?> create(@RequestBody Map<String, String> body) {
  String userId = body.get("userId");
  String vehicleId = body.get("vehicleId");
  String start = body.get("startDate");
  String end = body.get("endDate");
  if (userId == null || vehicleId == null || start == null || end == null) {
    return ResponseEntity.badRequest().body(Map.of("error", "userId, vehicleId, startDate, endDate required"));
  }

  Instant startDate;
  Instant endDate;
  try {
    startDate = Instant.parse(start);
    endDate = Instant.parse(end);
  } catch (Exception e) {
    return ResponseEntity.badRequest().body(Map.of("error", "startDate/endDate must be ISO-8601, e.g. 2026-01-26T10:00:00Z"));
  }

  if (!endDate.isAfter(startDate)) {
    return ResponseEntity.badRequest().body(Map.of("error", "endDate must be after startDate"));
  }

  VehicleDto vehicle = vehicleClient.getVehicleById(vehicleId);
  if (vehicle == null) {
    return ResponseEntity.badRequest().body(Map.of("error", "vehicle not found"));
  }

  long days = Math.max(1, java.time.Duration.between(startDate, endDate).toDays());
  double dailyRate = vehicle.getDailyRate();
  double basePrice = dailyRate * days;

  double discountPercent = 0.0;
  if (days >= 30) {
    discountPercent = 20.0;
  } else if (days >= 7) {
    discountPercent = 10.0;
  }
  double discountAmount = basePrice * (discountPercent / 100.0);
  double totalPrice = basePrice - discountAmount;
  String riskFlag = body.getOrDefault("riskFlag", "NORMAL");

  int riskScore = calculateRiskScore((int) days, riskFlag);
  String riskBucket = bucketForScore(riskScore);
  double depositMultiplier = depositMultiplierForBucket(riskBucket);
  double depositAmount = basePrice * depositMultiplier;


  Booking b = new Booking();
  b.setUserId(userId);
  b.setVehicleId(vehicleId);
  b.setStartDate(startDate);
  b.setEndDate(endDate);
  b.setStatus("REQUESTED");
  b.setRentalDays((int) days);
  b.setDailyRate(dailyRate);
  b.setDiscountPercent(discountPercent);
  b.setTotalPrice(totalPrice);
  b.setBasePrice(basePrice);
  b.setRiskScore(riskScore);
  b.setRiskBucket(riskBucket);
  b.setDepositAmount(depositAmount);


  repo.save(b);
  return ResponseEntity.ok(b);
}


  @GetMapping("/{id}")
  public ResponseEntity<Booking> get(@PathVariable String id) {
    Optional<Booking> b = repo.findById(id);
    return b.map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
  }

  @GetMapping("/user/{userId}")
  public List<Booking> byUser(@PathVariable String userId) {
    return repo.findByUserId(userId);
  }

  @PostMapping("/{id}/cancel")
  public ResponseEntity<?> cancel(@PathVariable String id) {
    Optional<Booking> bOpt = repo.findById(id);
    if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
    Booking b = bOpt.get();
    b.setStatus("CANCELLED");
    repo.save(b);
    return ResponseEntity.ok(b);
  }

  private int calculateRiskScore(int rentalDays, String riskFlag) {
  int score = 50;
  if (rentalDays > 7) score += 10;
  if (rentalDays > 30) score += 20;
  if ("HIGH".equalsIgnoreCase(riskFlag)) score += 20;
  return Math.min(score, 100);
}

private String bucketForScore(int score) {
  if (score < 60) return "LOW";
  if (score < 80) return "MEDIUM";
  return "HIGH";
}

private double depositMultiplierForBucket(String bucket) {
  switch (bucket) {
    case "LOW": return 0.3;
    case "MEDIUM": return 0.5;
    case "HIGH": return 0.8;
    default: return 0.5;
  }
}

}
