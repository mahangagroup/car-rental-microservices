package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.BookingExtension;
import com.mcr.rental.booking.model.InsurancePlan;
import com.mcr.rental.booking.model.InsuranceSelection;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.InsuranceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private static final double TAX_RATE = 8.25; // Texas

    private final BookingRepository repo;
    private final VehicleClient     vehicleClient;
    private final InsuranceService  insuranceService;

    public BookingController(BookingRepository repo,
                             VehicleClient vehicleClient,
                             InsuranceService insuranceService) {
        this.repo             = repo;
        this.vehicleClient    = vehicleClient;
        this.insuranceService = insuranceService;
    }

    // -----------------------------------------------------------------------
    // GET /api/bookings/insurance/plans?days=N
    // Returns available insurance plans from Bonzah and Sure for N rental days
    // -----------------------------------------------------------------------
    @GetMapping("/insurance/plans")
    public ResponseEntity<?> getInsurancePlans(@RequestParam("days") int days) {
        if (days < 1) {
            return ResponseEntity.badRequest().body(Map.of("error", "days must be at least 1"));
        }
        List<InsurancePlan> plans = insuranceService.getAllPlans(days);
        return ResponseEntity.ok(plans);
    }

    // -----------------------------------------------------------------------
    // PUT /api/bookings/{id}/insurance
    // Customer selects insurance, uploads own policy, or declines
    // Does NOT block booking — updates insurance sub-document and check-in status
    // -----------------------------------------------------------------------
    @PutMapping("/{id}/insurance")
    public ResponseEntity<?> updateInsurance(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        Booking booking = opt.get();
        String  type    = body.getOrDefault("type", "").toString(); // PROVIDER | OWN | DECLINED

        if (type.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "type is required: PROVIDER, OWN, or DECLINED"));
        }

        InsuranceSelection selection = new InsuranceSelection();

        switch (type) {
            case "PROVIDER" -> {
                String planId   = body.getOrDefault("planId", "").toString();
                String provider = body.getOrDefault("provider", "").toString();
                if (planId.isBlank() || provider.isBlank()) {
                    return ResponseEntity.badRequest().body(Map.of("error", "planId and provider required for PROVIDER type"));
                }
                // Fetch plan to get accurate pricing
                List<InsurancePlan> plans = insuranceService.getAllPlans(booking.getRentalDays());
                InsurancePlan chosen = plans.stream()
                    .filter(p -> p.getPlanId().equals(planId))
                    .findFirst()
                    .orElse(null);
                if (chosen == null) {
                    return ResponseEntity.badRequest().body(Map.of("error", "Plan not found: " + planId));
                }
                selection.setProvider(provider);
                selection.setPlanId(planId);
                selection.setPlanName(chosen.getPlanName());
                selection.setDailyRate(chosen.getDailyRate());
                selection.setTotalCost(chosen.getTotalCost());
                selection.setType("PROVIDER"); // triggers checkInStatus = INSURANCE_CONFIRMED
            }
            case "OWN" -> {
                String uploadedPolicyUrl = body.getOrDefault("uploadedPolicyUrl", "").toString();
                if (uploadedPolicyUrl.isBlank()) {
                    return ResponseEntity.badRequest().body(Map.of("error", "uploadedPolicyUrl is required when type is OWN"));
                }
                selection.setUploadedPolicyUrl(uploadedPolicyUrl);
                selection.setType("OWN"); // triggers checkInStatus = INSURANCE_UPLOADED
            }
            case "DECLINED" -> {
                selection.setType("DECLINED"); // triggers checkInStatus = INSURANCE_PENDING
            }
            default -> {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid type. Must be PROVIDER, OWN, or DECLINED"));
            }
        }

        // setInsurance also syncs insuranceCheckInStatus and adjusts grandTotal for PROVIDER
        booking.setInsurance(selection);
        repo.save(booking);

        return ResponseEntity.ok(Map.of(
            "status",               "ok",
            "insuranceType",        selection.getType(),
            "checkInStatus",        selection.getCheckInStatus(),
            "insuranceCost",        selection.getTotalCost(),
            "grandTotal",           booking.getGrandTotal()
        ));
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings — create a booking
    // -----------------------------------------------------------------------
    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body,
                                    @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        String userId    = body.getOrDefault("userId", headerUserId != null ? headerUserId : "").toString();
        String vehicleId = body.getOrDefault("vehicleId", "").toString();
        String start     = body.getOrDefault("startDate", "").toString();
        String end       = body.getOrDefault("endDate", "").toString();
        String rentalType        = body.getOrDefault("rentalType", "DAILY").toString();
        String mileageOption     = body.getOrDefault("mileageOption", "UNLIMITED").toString();
        boolean rideshareBooking = Boolean.parseBoolean(body.getOrDefault("rideshareBooking", "false").toString());

        if (userId.isBlank() || vehicleId.isBlank() || start.isBlank() || end.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "userId, vehicleId, startDate, endDate required"));
        }

        Instant startDate, endDate;
        try {
            startDate = Instant.parse(start);
            endDate   = Instant.parse(end);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Dates must be ISO-8601, e.g. 2026-01-26T10:00:00Z"));
        }

        if (!endDate.isAfter(startDate)) {
            return ResponseEntity.badRequest().body(Map.of("error", "endDate must be after startDate"));
        }

        VehicleDto vehicle = vehicleClient.getVehicleById(vehicleId);
        if (vehicle == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "vehicle not found"));
        }

        List<Booking> conflicts = repo.findAll().stream()
            .filter(b -> vehicleId.equals(b.getVehicleId()))
            .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
            .filter(b -> startDate.isBefore(b.getEndDate()) && endDate.isAfter(b.getStartDate()))
            .collect(Collectors.toList());

        if (!conflicts.isEmpty()) {
            return ResponseEntity.status(409).body(Map.of(
                "error", "Vehicle is already booked for some or all of those dates. Please choose different dates.",
                "conflictCount", conflicts.size()
            ));
        }

        long days = Math.max(1, Duration.between(startDate, endDate).toDays());
        double rate;
        double basePrice;

        switch (rentalType) {
            case "WEEKLY" -> {
                long weeks = Math.max(1, days / 7);
                rate      = vehicle.getWeeklyRate() != null ? vehicle.getWeeklyRate().doubleValue() : vehicle.getDailyRate().doubleValue() * 7;
                basePrice = rate * weeks;
            }
            case "MONTHLY" -> {
                long months = Math.max(1, days / 30);
                rate      = vehicle.getMonthlyRate() != null ? vehicle.getMonthlyRate().doubleValue() : vehicle.getDailyRate().doubleValue() * 30;
                basePrice = rate * months;
            }
            default -> {
                rate      = vehicle.getDailyRate().doubleValue();
                basePrice = rate * days;
            }
        }

        if (rideshareBooking) mileageOption = "UNLIMITED";

        double discountPercent = 0.0;
        if (days >= 30) discountPercent = 20.0;
        else if (days >= 7) discountPercent = 10.0;

        double discountAmount = basePrice * (discountPercent / 100.0);
        double totalPrice     = basePrice - discountAmount;
        double taxAmount      = totalPrice * (TAX_RATE / 100.0);
        double grandTotal     = totalPrice + taxAmount;

        String riskFlag          = body.getOrDefault("riskFlag", "NORMAL").toString();
        int    riskScore         = calculateRiskScore((int) days, riskFlag);
        String riskBucket        = bucketForScore(riskScore);
        double depositMultiplier = depositMultiplierForBucket(riskBucket);
        double depositAmount     = basePrice * depositMultiplier;

        Booking b = new Booking();
        b.setUserId(userId);
        b.setVehicleId(vehicleId);
        b.setStartDate(startDate);
        b.setEndDate(endDate);
        b.setStatus("REQUESTED");
        b.setRentalType(rentalType);
        b.setRentalDays((int) days);
        b.setDailyRate(vehicle.getDailyRate().doubleValue());
        b.setBasePrice(basePrice);
        b.setDiscountPercent(discountPercent);
        b.setTotalPrice(totalPrice);
        b.setTaxRate(TAX_RATE);
        b.setTaxAmount(taxAmount);
        b.setGrandTotal(grandTotal);
        b.setDepositAmount(depositAmount);
        b.setMileageOption(mileageOption);
        b.setMilesPerDay(vehicle.getMilesPerDay());
        b.setExtraMileRate(vehicle.getExtraMileRate() != null ? vehicle.getExtraMileRate().doubleValue() : null);
        b.setRideshareBooking(rideshareBooking);
        b.setRiskScore(riskScore);
        b.setRiskBucket(riskBucket);
        // Insurance starts as pending — customer selects on next page
        b.setInsuranceCheckInStatus("INSURANCE_PENDING");

        repo.save(b);
        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/extend
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/extend")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> extendBooking(
            @PathVariable("id") String id,
            @RequestHeader("X-User-Id") String adminId,
            @RequestBody Map<String, Object> body) {

        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        Booking b = opt.get();
        if ("CANCELLED".equals(b.getStatus()) || "REJECTED".equals(b.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot extend a cancelled or rejected booking"));
        }

        String newEndStr = body.getOrDefault("newEndDate", "").toString();
        String note      = body.getOrDefault("note", "").toString();

        if (newEndStr.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "newEndDate is required"));
        }

        Instant newEndDate;
        try {
            newEndDate = Instant.parse(newEndStr);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "newEndDate must be ISO-8601"));
        }

        if (!newEndDate.isAfter(b.getEndDate())) {
            return ResponseEntity.badRequest().body(Map.of("error", "newEndDate must be after current end date"));
        }

        Instant currentEnd = b.getEndDate();
        List<Booking> conflicts = repo.findAll().stream()
            .filter(other -> !other.getId().equals(id))
            .filter(other -> b.getVehicleId().equals(other.getVehicleId()))
            .filter(other -> !"CANCELLED".equals(other.getStatus()) && !"REJECTED".equals(other.getStatus()))
            .filter(other -> currentEnd.isBefore(other.getEndDate()) && newEndDate.isAfter(other.getStartDate()))
            .collect(Collectors.toList());

        if (!conflicts.isEmpty()) {
            return ResponseEntity.status(409).body(Map.of(
                "error", "Extension conflicts with an existing booking for this vehicle"
            ));
        }

        int    additionalDays = (int) Duration.between(currentEnd, newEndDate).toDays();
        double extensionCost  = additionalDays * b.getDailyRate();
        double taxAmount      = extensionCost * (TAX_RATE / 100.0);
        double totalCost      = extensionCost + taxAmount;

        // Update insurance total cost if provider insurance was selected
        if (b.getInsurance() != null && "PROVIDER".equals(b.getInsurance().getType())) {
            double newInsuranceCost = b.getInsurance().getDailyRate() * (b.getRentalDays() + additionalDays);
            b.getInsurance().setTotalCost(Math.round(newInsuranceCost * 100.0) / 100.0);
        }

        BookingExtension extension = new BookingExtension(
            currentEnd, newEndDate, additionalDays,
            extensionCost, taxAmount, totalCost, adminId, note
        );

        b.getExtensions().add(extension);
        b.setEndDate(newEndDate);
        b.setRentalDays(b.getRentalDays() + additionalDays);
        b.setTotalPrice(b.getTotalPrice() + extensionCost);
        b.setTaxAmount(b.getTaxAmount() + taxAmount);
        b.setGrandTotal(b.getGrandTotal() + totalCost);

        repo.save(b);
        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // PUT /api/bookings/{id}
    // -----------------------------------------------------------------------
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> updateBooking(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        Booking b = opt.get();

        if (body.containsKey("status"))    b.setStatus(body.get("status").toString());
        if (body.containsKey("startDate")) b.setStartDate(Instant.parse(body.get("startDate").toString()));
        if (body.containsKey("endDate"))   b.setEndDate(Instant.parse(body.get("endDate").toString()));
        if (body.containsKey("userId"))    b.setUserId(body.get("userId").toString());

        if (body.containsKey("startDate") || body.containsKey("endDate")) {
            long   days = Math.max(1, Duration.between(b.getStartDate(), b.getEndDate()).toDays());
            double base = b.getDailyRate() * days;
            double tax  = base * (TAX_RATE / 100.0);
            b.setRentalDays((int) days);
            b.setBasePrice(base);
            b.setTaxAmount(tax);
            b.setGrandTotal(base + tax);
            b.setTotalPrice(base);
        }

        repo.save(b);
        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // Existing endpoints
    // -----------------------------------------------------------------------

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public List<Booking> getAllBookings() { return repo.findAll(); }

    @GetMapping("/{id}")
    public ResponseEntity<Booking> get(@PathVariable("id") String id) {
        return repo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userId}")
    public List<Booking> byUser(@PathVariable("userId") String userId) {
        return repo.findByUserId(userId);
    }

    @GetMapping("/vehicle/{vehicleId}")
    public ResponseEntity<?> getByVehicle(@PathVariable("vehicleId") String vehicleId) {
        List<Booking> bookings = repo.findAll().stream()
            .filter(b -> vehicleId.equals(b.getVehicleId()))
            .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
            .collect(Collectors.toList());
        return ResponseEntity.ok(bookings);
    }

    @GetMapping("/availability")
    public ResponseEntity<?> checkAvailability(
            @RequestParam("vehicleId") String vehicleId,
            @RequestParam("startDate") String startStr,
            @RequestParam("endDate") String endStr) {
        try {
            Instant start = Instant.parse(startStr);
            Instant end   = Instant.parse(endStr);
            List<Booking> conflicts = repo.findAll().stream()
                .filter(b -> vehicleId.equals(b.getVehicleId()))
                .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
                .filter(b -> start.isBefore(b.getEndDate()) && end.isAfter(b.getStartDate()))
                .collect(Collectors.toList());
            return ResponseEntity.ok(Map.of("available", conflicts.isEmpty(), "conflicts", conflicts.size()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid date format"));
        }
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable("id") String id) {
        Optional<Booking> bOpt = repo.findById(id);
        if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bOpt.get();
        b.setStatus("CANCELLED");
        repo.save(b);
        return ResponseEntity.ok(b);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> approve(@PathVariable("id") String id) {
        Optional<Booking> bOpt = repo.findById(id);
        if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bOpt.get();
        if (!"REQUESTED".equals(b.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Booking is not in REQUESTED state"));
        }
        b.setStatus("CONFIRMED");
        repo.save(b);
        return ResponseEntity.ok(b);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> reject(@PathVariable("id") String id) {
        Optional<Booking> bOpt = repo.findById(id);
        if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bOpt.get();
        if (!"REQUESTED".equals(b.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Booking is not in REQUESTED state"));
        }
        b.setStatus("REJECTED");
        repo.save(b);
        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private int calculateRiskScore(int rentalDays, String riskFlag) {
        int score = 50;
        if (rentalDays > 7)  score += 10;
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
        return switch (bucket) {
            case "LOW"    -> 0.3;
            case "MEDIUM" -> 0.5;
            case "HIGH"   -> 0.8;
            default       -> 0.5;
        };
    }
}