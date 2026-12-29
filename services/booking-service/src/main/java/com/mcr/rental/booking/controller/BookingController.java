package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.BookingExtension;
import com.mcr.rental.booking.model.InsurancePlan;
import com.mcr.rental.booking.model.InsuranceSelection;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.RentalSettingsRepository;
import com.mcr.rental.booking.model.RentalSettings;
import com.mcr.rental.booking.service.BookingEmailService;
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

    private static final double TAX_RATE = 8.25;
    // Customer extensions over $500 used to create a renewal booking that needed approval. Disabled: extend in place.
    private static final boolean RENEWAL_THRESHOLD_ENABLED = false;

    @org.springframework.beans.factory.annotation.Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @org.springframework.beans.factory.annotation.Value("${twilio.admin-number:+19047186455}")
    private String adminNumber;

    @org.springframework.beans.factory.annotation.Autowired
    private com.mcr.rental.booking.service.SmsService smsService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.mcr.rental.booking.repo.PromoCodeRepository promoCodeRepo;

    private final BookingRepository   repo;
    private final VehicleClient       vehicleClient;
    private final InsuranceService    insuranceService;
    private final BookingEmailService emailService;
    private final com.mcr.rental.booking.service.NotificationService notificationService;
    private final UserClient          userClient;
    private final RentalSettingsRepository settingsRepo;

    public BookingController(BookingRepository repo,
                             VehicleClient vehicleClient,
                             InsuranceService insuranceService,
                             BookingEmailService emailService,
                             com.mcr.rental.booking.service.NotificationService notificationService,
                             UserClient userClient,
                             RentalSettingsRepository settingsRepo) {
        this.repo             = repo;
        this.vehicleClient    = vehicleClient;
        this.insuranceService = insuranceService;
        this.emailService          = emailService;
        this.notificationService   = notificationService;
        this.userClient       = userClient;
        this.settingsRepo    = settingsRepo;
    }

    // -----------------------------------------------------------------------
    // GET /api/bookings/active-vehicle-ids — PUBLIC
    // -----------------------------------------------------------------------
    @GetMapping("/active-vehicle-ids")
    public ResponseEntity<?> getActiveVehicleIds() {
        Instant now = Instant.now();
        List<String> activeIds = repo.findAll().stream()
            .filter(b -> "CONFIRMED".equals(b.getStatus()) || "ACTIVE".equals(b.getStatus()))
            .filter(b -> b.getStartDate() != null && b.getEndDate() != null)
            .filter(b -> b.getStartDate().isBefore(now) && b.getEndDate().isAfter(now))
            .map(Booking::getVehicleId)
            .distinct()
            .collect(Collectors.toList());
        return ResponseEntity.ok(activeIds);
    }

    // -----------------------------------------------------------------------
    // GET /api/bookings/vehicle/{vehicleId}/booked-dates — PUBLIC
    // -----------------------------------------------------------------------
    @GetMapping("/vehicle/{vehicleId}/booked-dates")
    public ResponseEntity<?> getBookedDates(@PathVariable("vehicleId") String vehicleId) {
        List<Map<String, String>> bookedRanges = repo.findAll().stream()
            .filter(b -> vehicleId.equals(b.getVehicleId()))
            .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
            .filter(b -> b.getEndDate() != null && b.getEndDate().isAfter(Instant.now()))
            .map(b -> Map.of(
                "startDate", b.getStartDate().toString(),
                "endDate",   b.getEndDate().toString(),
                "status",    b.getStatus()
            ))
            .collect(Collectors.toList());
        return ResponseEntity.ok(bookedRanges);
    }

    // -----------------------------------------------------------------------
    // GET /api/bookings/insurance/plans
    // -----------------------------------------------------------------------
    @GetMapping("/insurance/plans")
    public ResponseEntity<?> getInsurancePlans(@RequestParam("days") int days) {
        if (days < 1) return ResponseEntity.badRequest().body(Map.of("error", "days must be at least 1"));
        return ResponseEntity.ok(insuranceService.getAllPlans(days));
    }

    // -----------------------------------------------------------------------
    // PUT /api/bookings/{id}/insurance
    // -----------------------------------------------------------------------
    @PutMapping("/{id}/insurance")
    public ResponseEntity<?> updateInsurance(@PathVariable("id") String id,
                                              @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking booking = opt.get();
        String type = body.getOrDefault("type", "").toString();
        if (type.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "type is required: PROVIDER, OWN, or DECLINED"));

        InsuranceSelection selection = new InsuranceSelection();
        switch (type) {
            case "PROVIDER" -> {
                String planId   = body.getOrDefault("planId", "").toString();
                String provider = body.getOrDefault("provider", "").toString();
                if (planId.isBlank() || provider.isBlank())
                    return ResponseEntity.badRequest().body(Map.of("error", "planId and provider required"));
                List<InsurancePlan> plans = insuranceService.getAllPlans(booking.getRentalDays());
                InsurancePlan chosen = plans.stream().filter(p -> p.getPlanId().equals(planId)).findFirst().orElse(null);
                if (chosen == null)
                    return ResponseEntity.badRequest().body(Map.of("error", "Plan not found: " + planId));
                selection.setProvider(provider);
                selection.setPlanId(planId);
                selection.setPlanName(chosen.getPlanName());
                selection.setDailyRate(chosen.getDailyRate());
                selection.setTotalCost(chosen.getTotalCost());
                selection.setType("PROVIDER");
            }
            case "OWN" -> {
                String url = body.getOrDefault("uploadedPolicyUrl", "").toString();
                if (url.isBlank())
                    return ResponseEntity.badRequest().body(Map.of("error", "uploadedPolicyUrl is required"));
                selection.setUploadedPolicyUrl(url);
                selection.setType("OWN");
            }
            case "DECLINED" -> selection.setType("DECLINED");
            default -> { return ResponseEntity.badRequest().body(Map.of("error", "Invalid type")); }
        }
        booking.setInsurance(selection);
        repo.save(booking);

        // Notify admin of insurance selection
        try {
            String shortId = booking.getId().substring(Math.max(0, booking.getId().length()-8)).toUpperCase();
            String customerEmail = userClient.getUserEmail(booking.getUserId());
            String customerName  = userClient.getUserName(booking.getUserId());
            String subject, body2;
            if ("PROVIDER".equals(type)) {
                subject = "🛡️ Insurance Selected — Booking #" + shortId + " (" + selection.getPlanName() + ")";
                body2 = "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                    "<h2 style='color:#1976d2;'>🛡️ Customer Selected Insurance Plan</h2>" +
                    "<p><strong>Note:</strong> Bonzah API integration is pending. Please follow up manually with the customer.</p>" +
                    "<table style='width:100%;border-collapse:collapse;'>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (customerName != null ? customerName : "N/A") + " (" + (customerEmail != null ? customerEmail : "N/A") + ")</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Plan Selected</td><td style='padding:8px;font-weight:bold;'>" + selection.getPlanName() + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Provider</td><td style='padding:8px;'>" + selection.getProvider() + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Daily Rate</td><td style='padding:8px;'>$" + String.format("%.2f", selection.getDailyRate()) + "/day</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Total Cost</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", selection.getTotalCost()) + "</td></tr>" +
                    "</table>" +
                    "<div style='margin-top:16px;padding:12px;background:#fff3e0;border-radius:6px;border:1px solid #ffe0b2;'>" +
                    "<p style='margin:0;color:#e65100;'><strong>⚠️ Action Required:</strong> Bonzah integration is not yet live. Contact customer to arrange insurance manually or advise them to use their own coverage.</p>" +
                    "</div>" +
                    "<div style='margin-top:16px;'><a href='https://drivemcr.com/admin/bookings/" + booking.getId() + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Booking</a></div>" +
                    "</div>";
            } else if ("OWN".equals(type)) {
                subject = "📄 Customer Uploaded Own Insurance — Booking #" + shortId;
                body2 = "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                    "<h2 style='color:#2e7d32;'>📄 Customer Provided Own Insurance</h2>" +
                    "<table style='width:100%;border-collapse:collapse;'>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (customerName != null ? customerName : "N/A") + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Policy Doc</td><td style='padding:8px;'><a href='" + selection.getUploadedPolicyUrl() + "'>View Document</a></td></tr>" +
                    "</table>" +
                    "<div style='margin-top:16px;'><a href='https://drivemcr.com/admin/bookings/" + booking.getId() + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>Review Booking</a></div>" +
                    "</div>";
            } else {
                subject = "❌ Customer Declined Insurance — Booking #" + shortId;
                body2 = "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                    "<h2 style='color:#c62828;'>❌ Customer Declined Insurance</h2>" +
                    "<table style='width:100%;border-collapse:collapse;'>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (customerName != null ? customerName : "N/A") + "</td></tr>" +
                    "</table>" +
                    "<div style='margin-top:16px;'><a href='https://drivemcr.com/admin/bookings/" + booking.getId() + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Booking</a></div>" +
                    "</div>";
            }
            emailService.sendRawEmail("support@drivemcr.com", subject, body2);
        } catch (Exception e) {
            System.err.println("[Insurance] Failed to send admin notification: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of(
            "status",        "ok",
            "insuranceType", selection.getType(),
            "checkInStatus", selection.getCheckInStatus(),
            "insuranceCost", selection.getTotalCost(),
            "grandTotal",    booking.getGrandTotal()));
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings — create booking
    // -----------------------------------------------------------------------
    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body,
                                    @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        String userId        = body.getOrDefault("userId", headerUserId != null ? headerUserId : "").toString();
        String vehicleId     = body.getOrDefault("vehicleId", "").toString();
        String start         = body.getOrDefault("startDate", "").toString();
        String end           = body.getOrDefault("endDate", "").toString();
        String rentalType    = body.getOrDefault("rentalType", "DAILY").toString();
        String mileageOption = body.getOrDefault("mileageOption", "UNLIMITED").toString();
        boolean rideshare    = Boolean.parseBoolean(body.getOrDefault("rideshareBooking", "false").toString());

        if (userId.isBlank() || vehicleId.isBlank() || start.isBlank() || end.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "userId, vehicleId, startDate, endDate required"));

        String pickupTime = body.getOrDefault("pickupTime", "10:00").toString();
        String dropoffTime = body.getOrDefault("dropoffTime", pickupTime).toString();

        Instant startDate, endDate;
        try {
            java.time.ZoneId cst = java.time.ZoneId.of("America/Chicago");
            startDate = java.time.LocalDate.parse(start.substring(0, 10))
                .atTime(10, 0).atZone(cst).toInstant();
            endDate = java.time.LocalDate.parse(end.substring(0, 10))
                .atTime(18, 0).atZone(cst).toInstant();
        }
        catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "Dates must be ISO-8601")); }
        if (!endDate.isAfter(startDate))
            return ResponseEntity.badRequest().body(Map.of("error", "endDate must be after startDate"));

        // Validate lead time
        RentalSettings settings = settingsRepo.findById("global").orElse(new RentalSettings());
        int minLeadHours = settings.getMinLeadTimeHours();
        if (minLeadHours > 0) {
            Instant minAllowedStart = Instant.now().plusSeconds(minLeadHours * 3600L);
            if (startDate.isBefore(minAllowedStart)) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Booking must be made at least " + minLeadHours +
                             " hour" + (minLeadHours == 1 ? "" : "s") + " before pickup time."
                ));
            }
        }

        // Same-day check
        if (!settings.isSameDayBookingAllowed()) {
            java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("America/Chicago"));
            java.time.LocalDate pickupDate = startDate.atZone(java.time.ZoneId.of("America/Chicago")).toLocalDate();
            if (pickupDate.equals(today)) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Same-day bookings are not available. Please book in advance."
                ));
            }
        }

        // ── User restriction checks ──────────────────────────────────────
        com.mcr.rental.booking.client.UserClient.UserDto userInfo = userClient.getUser(userId);
        if (userInfo != null) {
            if (!userInfo.isEmailVerified()) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Please verify your email address before booking. Check your inbox for a verification link."));
            }
            if (userInfo.isBookingRestricted()) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Your account has been restricted from making bookings. Please contact support@drivemcr.com."));
            }
            if (userInfo.isFlagged()) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Your account requires review before booking. Please contact support@drivemcr.com."));
            }
        }

        VehicleDto vehicle = vehicleClient.getVehicleById(vehicleId);
        if (vehicle == null) return ResponseEntity.badRequest().body(Map.of("error", "vehicle not found"));

        List<Booking> conflicts = repo.findAll().stream()
            .filter(b -> vehicleId.equals(b.getVehicleId()))
            .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
            .filter(b -> startDate.isBefore(b.getEndDate()) && endDate.isAfter(b.getStartDate()))
            .collect(Collectors.toList());
        if (!conflicts.isEmpty())
            return ResponseEntity.status(409).body(Map.of(
                "error", "Vehicle already booked for those dates",
                "conflictCount", conflicts.size()));

        long   days = Math.max(1, Duration.between(startDate, endDate).toDays());
        if (days >= 30 && vehicle.getMonthlyRate() != null) {
            rentalType = "MONTHLY";
        } else if (days >= 7 && days < 30 && vehicle.getWeeklyRate() != null) {
            rentalType = "WEEKLY";
        } else if (days < 7) {
            rentalType = "DAILY";
        }
        double rate, basePrice;
        switch (rentalType) {
            case "WEEKLY"  -> { long w = Math.max(1, days/7);  rate = vehicle.getWeeklyRate()  != null ? vehicle.getWeeklyRate()  : vehicle.getDailyRate()*7;  basePrice = rate*w; }
            case "MONTHLY" -> { long m = Math.max(1, days/30); rate = vehicle.getMonthlyRate() != null ? vehicle.getMonthlyRate() : vehicle.getDailyRate()*30; basePrice = rate*m; }
            default        -> { rate = vehicle.getDailyRate(); basePrice = rate*days; }
        }
        if (rideshare) mileageOption = "UNLIMITED";
        // Apply promo code if provided
        double discountPercent = 0.0;
        String promoCode = body.containsKey("promoCode") ? body.get("promoCode").toString().trim().toUpperCase() : null;
        if (promoCode != null && !promoCode.isBlank()) {
            try {
                com.mcr.rental.booking.model.PromoCode promo = promoCodeRepo.findByCode(promoCode).orElse(null);
                if (promo != null && promo.isActive()) {
                    if ("PERCENT".equals(promo.getDiscountType())) {
                        discountPercent = promo.getDiscountValue();
                    } else if ("FIXED".equals(promo.getDiscountType())) {
                        discountPercent = (promo.getDiscountValue() / basePrice) * 100.0;
                    }
                    System.out.println("[Booking] Promo code " + promoCode + " applied — discount: " + discountPercent + "%");
                }
            } catch (Exception promoEx) {
                System.err.println("[Booking] Promo code lookup failed: " + promoEx.getMessage());
            }
        }
        double totalPrice  = Math.round((basePrice - (basePrice * discountPercent / 100.0)) * 100.0) / 100.0;
        double taxAmount   = Math.round((totalPrice * (TAX_RATE / 100.0)) * 100.0) / 100.0;
        double grandTotal  = Math.round((totalPrice + taxAmount) * 100.0) / 100.0;
        String riskFlag    = body.getOrDefault("riskFlag", "NORMAL").toString();
        int    riskScore   = calculateRiskScore((int) days, riskFlag);
        String riskBucket  = bucketForScore(riskScore);
        double deposit     = Math.max(100.0, basePrice * depositMultiplierForBucket(riskBucket));

        Booking b = new Booking();
        b.setUserId(userId);          b.setVehicleId(vehicleId);
        b.setStartDate(startDate);    b.setEndDate(endDate);
        b.setStatus("REQUESTED");     b.setRentalType(rentalType);
        b.setRentalDays((int) days);  b.setDailyRate(vehicle.getDailyRate());
        b.setBasePrice(basePrice);    b.setDiscountPercent(discountPercent);
        b.setTotalPrice(totalPrice);  b.setTaxRate(TAX_RATE);
        b.setTaxAmount(taxAmount);    b.setGrandTotal(grandTotal);
        b.setDepositAmount(deposit);  b.setMileageOption(mileageOption);
        b.setRenterAddress(body.getOrDefault("renterAddress", "").toString());
        b.setRenterCity(body.getOrDefault("renterCity", "").toString());
        b.setRenterState(body.getOrDefault("renterState", "").toString());
        b.setRenterZip(body.getOrDefault("renterZip", "").toString());
        b.setMilesPerDay(vehicle.getMilesPerDay());
        b.setExtraMileRate(vehicle.getExtraMileRate());
        b.setPickupTime(pickupTime);
        b.setDropoffTime(dropoffTime);
        b.setRideshareBooking(rideshare);
        b.setRiskScore(riskScore);    b.setRiskBucket(riskBucket);
        b.setInsuranceCheckInStatus("INSURANCE_PENDING");
        repo.save(b);

        try {
            String userEmail   = userClient.getUserEmail(userId);
            String userName    = userClient.getUserName(userId);
            String userPhone   = userClient.getUserPhone(userId);
            String vehicleName = vehicle.getMake() + " " + vehicle.getModel();
            notificationService.notifyCustomer(userId,
                "Booking request received",
                "Your booking for " + vehicleName + " is pending approval.",
                "BOOKING", b.getId());
            notificationService.notifyAdmin(
                "New booking — " + vehicleName,
                (userName != null ? userName : "Customer") + " requested a booking.",
                "BOOKING", b.getId());
            emailService.sendBookingRequested(userEmail, b.getId(), vehicleName,
                startDate, endDate, grandTotal, deposit);

            String shortId = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
            emailService.sendRawEmail("support@drivemcr.com",
                "🚗 New Booking Request — #" + shortId,
                "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                "<h2 style='color:#1976d2;'>🚗 New Booking Request</h2>" +
                "<table style='width:100%;border-collapse:collapse;'>" +
                "<tr><td style='padding:8px;color:#666;'>Booking ID</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (userName != null ? userName : "N/A") + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Email</td><td style='padding:8px;'>" + (userEmail != null ? userEmail : "N/A") + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Phone</td><td style='padding:8px;'>" + (userPhone != null ? userPhone : "N/A") + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + " (" + vehicle.getYear() + ")</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Period</td><td style='padding:8px;'>" + startDate + " → " + endDate + " (" + days + " days)</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Total</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", grandTotal) + "</td></tr>" +
                "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Deposit</td><td style='padding:8px;'>$" + String.format("%.2f", deposit) + "</td></tr>" +
                "<tr><td style='padding:8px;color:#666;'>Risk</td><td style='padding:8px;'>" + riskBucket + "</td></tr>" +
                "</table>" +
                "<div style='margin-top:20px;'>" +
                "<a href='https://drivemcr.com/admin/bookings/" + b.getId() + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>Review Booking</a>" +
                "</div></div>");
        } catch (Exception e) {
            System.err.println("Email error on booking create: " + e.getMessage());
        }

        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/approve
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> approve(@PathVariable("id") String id) {
        Optional<Booking> bOpt = repo.findById(id);
        if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bOpt.get();
        if (!"REQUESTED".equals(b.getStatus()))
            return ResponseEntity.badRequest().body(Map.of("error", "Booking is not in REQUESTED state"));
        b.setStatus("CONFIRMED");
        repo.save(b);

        try {
            String     userEmail   = userClient.getUserEmail(b.getUserId());
            String     userName    = userClient.getUserName(b.getUserId());
            String     userPhone   = userClient.getUserPhone(b.getUserId());
            VehicleDto vehicle     = vehicleClient.getVehicleById(b.getVehicleId());
            String     vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
            int        vehicleYear = vehicle != null ? vehicle.getYear() : 0;

            notificationService.notifyCustomer(b.getUserId(),
                "Booking confirmed!",
                "Your booking for " + vehicleName + " is confirmed.",
                "BOOKING", b.getId());
            notificationService.notifyAdmin(
                "Booking confirmed — " + vehicleName,
                (userName != null ? userName : "Customer") + "'s booking confirmed.",
                "BOOKING", b.getId());
            emailService.sendBookingConfirmed(
                userEmail, b.getId(), vehicleName,
                b.getStartDate(), b.getEndDate(), b.getGrandTotal(), b.getDepositAmount(),
                userName, userPhone,
                vehicle != null ? vehicle.getMake()  : "",
                vehicle != null ? vehicle.getModel() : "",
                vehicleYear, b);

        } catch (Exception e) {
            System.err.println("Email error on approve: " + e.getMessage());
        }

        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/reject
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> reject(@PathVariable("id") String id) {
        Optional<Booking> bOpt = repo.findById(id);
        if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bOpt.get();
        if (!"REQUESTED".equals(b.getStatus()))
            return ResponseEntity.badRequest().body(Map.of("error", "Booking is not in REQUESTED state"));
        b.setStatus("REJECTED");
        repo.save(b);

        try {
            String     userEmail   = userClient.getUserEmail(b.getUserId());
            VehicleDto vehicle     = vehicleClient.getVehicleById(b.getVehicleId());
            String     vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
            emailService.sendBookingRejected(userEmail, b.getId(), vehicleName,
                b.getStartDate(), b.getEndDate());
        } catch (Exception e) {
            System.err.println("Email error on reject: " + e.getMessage());
        }

        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/cancel
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable("id") String id) {
        Optional<Booking> bOpt = repo.findById(id);
        if (bOpt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = bOpt.get();
        b.setStatus("CANCELLED");
        repo.save(b);

        try {
            String     userEmail   = userClient.getUserEmail(b.getUserId());
            VehicleDto vehicle     = vehicleClient.getVehicleById(b.getVehicleId());
            String     vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
            emailService.sendBookingCancelled(userEmail, b.getId(), vehicleName,
                b.getStartDate(), b.getEndDate());
        } catch (Exception e) {
            System.err.println("Email error on cancel: " + e.getMessage());
        }

        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/subscribe-weekly
    @PostMapping("/{id}/subscribe-weekly")
    public ResponseEntity<?> subscribeWeekly(@PathVariable("id") String id,
                                              @RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "X-User-Id", required = false) String userId) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();
        if (!b.getUserId().equals(userId)) return ResponseEntity.status(403).body(Map.of("error", "Not authorized"));
        if (b.getStripeCustomerId() == null || b.getStripeCustomerId().isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "No payment method on file. Please contact support."));
        if (b.getStripeSubscriptionId() != null && !b.getStripeSubscriptionId().isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Subscription already active"));
        try {
            com.stripe.Stripe.apiKey = stripeSecretKey;
            double weeklyPrice = body.containsKey("weeklyPrice") ? Double.parseDouble(body.get("weeklyPrice").toString()) : (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) ? b.getCustomWeeklyRate() : b.getDailyRate() * 7;
            String shortId = id.substring(Math.max(0, id.length()-8)).toUpperCase();
            com.stripe.model.Product product = com.stripe.model.Product.create(com.stripe.param.ProductCreateParams.builder().setName("MCR Weekly Rental #" + shortId).build());
            com.stripe.model.Price price = com.stripe.model.Price.create(com.stripe.param.PriceCreateParams.builder().setProduct(product.getId()).setUnitAmount(Math.round(weeklyPrice * 100.0)).setCurrency("usd").setRecurring(com.stripe.param.PriceCreateParams.Recurring.builder().setInterval(com.stripe.param.PriceCreateParams.Recurring.Interval.WEEK).build()).build());
            com.stripe.model.Subscription subscription = com.stripe.model.Subscription.create(com.stripe.param.SubscriptionCreateParams.builder().setCustomer(b.getStripeCustomerId()).addItem(com.stripe.param.SubscriptionCreateParams.Item.builder().setPrice(price.getId()).build()).putMetadata("bookingId", id).setCollectionMethod(com.stripe.param.SubscriptionCreateParams.CollectionMethod.CHARGE_AUTOMATICALLY).build());
            b.setStripeSubscriptionId(subscription.getId());
            b.setAutoExtend(false);
            b.setRentalType("WEEKLY_SUBSCRIPTION");
            repo.save(b);
            // Notify admin
            try {
                String custName = userClient.getUserName(userId);
                emailService.sendRawEmail("support@drivemcr.com",
                    "New Weekly Subscription Booking #" + shortId,
                    "<div style='font-family:Arial;padding:20px;'><h2>New Weekly Subscription</h2><p>" + (custName != null ? custName : userId) + " subscribed $" + String.format("%.2f", weeklyPrice) + "/wk Booking #" + shortId + "</p></div>");
                smsService.send(adminNumber, "[MCR] " + (custName != null ? custName : "Customer") + " subscribed $" + String.format("%.2f", weeklyPrice) + "/wk Booking #" + shortId);
            } catch (Exception nx) { System.err.println("[BookingController] Notify failed: " + nx.getMessage()); }
            return ResponseEntity.ok(Map.of("status", "created", "subscriptionId", subscription.getId(), "weeklyPrice", weeklyPrice));
        } catch (Exception e) { return ResponseEntity.status(500).body(Map.of("error", e.getMessage())); }
    }

    // POST /api/bookings/{id}/extend-preview
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/extend-preview")
    public ResponseEntity<?> previewExtension(@PathVariable("id") String id,
                                               @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        boolean weeklyExtension = Boolean.parseBoolean(body.getOrDefault("weeklyExtension", "false").toString());
        String newDropoffTime = body.containsKey("dropoffTime") ? body.get("dropoffTime").toString() : null;

        Instant newEndDate;
        if (weeklyExtension) {
            newEndDate = b.getEndDate().plus(7, java.time.temporal.ChronoUnit.DAYS);
        } else {
            String newEndStr = body.getOrDefault("newEndDate", "").toString();
            if (newEndStr.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "newEndDate is required"));
            try { newEndDate = Instant.parse(newEndStr); }
            catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "Invalid date format")); }
        }

        // If customer selected a different dropoff time, adjust the end date accordingly
        if (newDropoffTime != null && !newDropoffTime.isBlank()) {
            try {
                String[] parts = newDropoffTime.split(":");
                int hour = Integer.parseInt(parts[0]);
                int minute = Integer.parseInt(parts[1]);
                // Convert CST to UTC (CDT = UTC-5)
                int utcHour = (hour + 5) % 24;
                boolean nextDay = (hour + 5) >= 24;
                java.time.LocalDate endDate = java.time.LocalDate.ofInstant(newEndDate, java.time.ZoneId.of("America/Chicago"));
                if (nextDay) endDate = endDate.plusDays(1);
                newEndDate = endDate.atTime(utcHour, minute).toInstant(java.time.ZoneOffset.UTC);
            } catch (Exception timeEx) {
                System.err.println("[ExtendPreview] Failed to parse dropoffTime: " + timeEx.getMessage());
            }
        }

        if (!newEndDate.isAfter(b.getEndDate()))
            return ResponseEntity.badRequest().body(Map.of("error", "New end date must be after current end date"));

        if ("PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()) ||
            "BALANCE_DUE".equals(b.getExtensionPaymentStatus())) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "You have an outstanding extension payment of $" +
                String.format("%.2f", b.getPendingExtensionTotal()) +
                " that must be paid before extending further. Please pay your balance first."));
        }

        // Use custom weekly rate if set — bypasses daily rate calculation
        double effectiveExtensionCost;
        long extensionDays2 = java.time.Duration.between(b.getEndDate(), newEndDate).toDays();
        if (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) {
            double weeks = extensionDays2 / 7.0;
            effectiveExtensionCost = Math.round(b.getCustomWeeklyRate() * weeks * 100.0) / 100.0;
        } else {
            effectiveExtensionCost = -1; // use normal calculation
        }

        RentalSettings extSettings = settingsRepo.findById("global").orElse(new RentalSettings());
        int bufferHours = extSettings.getDropoffBufferHours();
        Instant bufferedNewEnd = newEndDate.plusSeconds(bufferHours * 3600L);
        Instant currentEnd = b.getEndDate();

        List<Booking> conflicts = repo.findAll().stream()
            .filter(other -> !other.getId().equals(id))
            .filter(other -> b.getVehicleId().equals(other.getVehicleId()))
            .filter(other -> !"CANCELLED".equals(other.getStatus()) && !"REJECTED".equals(other.getStatus())
                          && !"LICENSE_REVIEW".equals(other.getStatus()))
            .filter(other -> currentEnd.isBefore(other.getEndDate()) && bufferedNewEnd.isAfter(other.getStartDate()))
            .collect(Collectors.toList());

        if (!conflicts.isEmpty()) {
            return ResponseEntity.status(409).body(Map.of(
                "available", false,
                "error", "Dates not available — vehicle is booked during that period"
            ));
        }

        int additionalDays = (int) java.time.Duration.between(currentEnd, newEndDate).toDays();
        double extensionCost;

        // Use custom weekly rate if set — flat price override
        if (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) {
            double weeks = additionalDays / 7.0;
            extensionCost = Math.round(b.getCustomWeeklyRate() * weeks * 100.0) / 100.0;
        } else if (weeklyExtension) {
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            extensionCost = (vehicle != null && vehicle.getWeeklyRate() != null)
                ? vehicle.getWeeklyRate()
                : additionalDays * b.getDailyRate();
        } else {
            extensionCost = additionalDays * b.getDailyRate();
        }

        // Use booking taxRate (0 if custom weekly rate with no tax)
        double effectiveTaxRate = (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) ? 0.0 : TAX_RATE;
        double taxAmount     = Math.round(extensionCost * (effectiveTaxRate / 100.0) * 100.0) / 100.0;
        double totalCost     = Math.round((extensionCost + taxAmount) * 100.0) / 100.0;

        return ResponseEntity.ok(Map.of(
            "available",       true,
            "additionalDays",  additionalDays,
            "dailyRate",       b.getDailyRate(),
            "extensionCost",   extensionCost,
            "taxAmount",       taxAmount,
            "totalCost",       totalCost,
            "newEndDate",      newEndDate.toString(),
            "weeklyExtension", weeklyExtension
        ));
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/extend-customer
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/extend-customer")
    public ResponseEntity<?> customerExtend(@PathVariable("id") String id,
                                             @RequestHeader(value = "X-User-Id", required = false) String userId,
                                             @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        boolean weeklyExtension = Boolean.parseBoolean(body.getOrDefault("weeklyExtension", "false").toString());
        String paymentIntentId = body.getOrDefault("paymentIntentId", "").toString();

        Instant newEndDate;
        if (weeklyExtension) {
            newEndDate = b.getEndDate().plus(7, java.time.temporal.ChronoUnit.DAYS);
        } else {
            String newEndStr = body.getOrDefault("newEndDate", "").toString();
            if (newEndStr.isBlank())
                return ResponseEntity.badRequest().body(Map.of("error", "newEndDate is required"));
            try { newEndDate = Instant.parse(newEndStr); }
            catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "Invalid date format")); }
        }
        if (!newEndDate.isAfter(b.getEndDate()))
            return ResponseEntity.badRequest().body(Map.of("error", "New end date must be after current end date"));

        Instant currentEnd = b.getEndDate();
        int additionalDays = (int) java.time.Duration.between(currentEnd, newEndDate).toDays();
        double extensionCost;

        // Use custom weekly rate if set — flat price override
        if (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) {
            double weeks = additionalDays / 7.0;
            extensionCost = Math.round(b.getCustomWeeklyRate() * weeks * 100.0) / 100.0;
        } else if (weeklyExtension) {
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            extensionCost = (vehicle != null && vehicle.getWeeklyRate() != null)
                ? vehicle.getWeeklyRate()
                : additionalDays * b.getDailyRate();
        } else {
            extensionCost = additionalDays * b.getDailyRate();
        }

        double effectiveTaxRate = (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) ? 0.0 : TAX_RATE;
        double taxAmount     = Math.round(extensionCost * (effectiveTaxRate / 100.0) * 100.0) / 100.0;
        double totalCost     = Math.round((extensionCost + taxAmount) * 100.0) / 100.0;

        // ── Check $500 threshold — create renewal booking instead ──────────
        double projectedTotal = b.getGrandTotal() + totalCost;
        if (RENEWAL_THRESHOLD_ENABLED && projectedTotal > 500.0) {
            Booking renewal = new Booking();
            renewal.setUserId(b.getUserId());
            renewal.setVehicleId(b.getVehicleId());
            renewal.setStartDate(b.getEndDate());
            renewal.setEndDate(newEndDate);
            renewal.setStatus("REQUESTED");
            renewal.setRentalType(b.getRentalType());
            renewal.setRentalDays(additionalDays);
            renewal.setDailyRate(b.getDailyRate());
            renewal.setBasePrice(extensionCost);
            renewal.setTotalPrice(extensionCost);
            renewal.setTaxRate(TAX_RATE);
            renewal.setTaxAmount(taxAmount);
            renewal.setGrandTotal(totalCost);
            renewal.setDepositAmount(0.0);
            renewal.setPickupTime(b.getPickupTime());
            renewal.setDropoffTime(b.getDropoffTime());
            renewal.setMileageOption(b.getMileageOption());
            renewal.setMilesPerDay(b.getMilesPerDay());
            renewal.setExtraMileRate(b.getExtraMileRate());
            renewal.setRenterAddress(b.getRenterAddress());
            renewal.setRenterCity(b.getRenterCity());
            renewal.setRenterState(b.getRenterState());
            renewal.setRenterZip(b.getRenterZip());
            renewal.setRiskScore(b.getRiskScore());
            renewal.setRiskBucket(b.getRiskBucket());
            renewal.setInsuranceCheckInStatus("WAIVED");
            renewal.setRenewalFromBookingId(b.getId());
            repo.save(renewal);

            b.setStatus("COMPLETED");
            b.setExtensionPaymentStatus("PAID");
            repo.save(b);

            try {
                String shortId    = renewal.getId().substring(Math.max(0, renewal.getId().length()-8)).toUpperCase();
                String parentId   = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
                String userEmail  = userClient.getUserEmail(userId);
                String userName   = userClient.getUserName(userId);
                String userPhone  = userClient.getUserPhone(userId);
                VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName = vehicle != null ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel() : "Vehicle";
                emailService.sendRawEmail("support@drivemcr.com",
                    "🔄 Renewal Booking Request — #" + shortId + " (from #" + parentId + ")",
                    "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                    "<h2 style='color:#1976d2;'>🔄 Customer Renewal Booking</h2>" +
                    "<p>A customer has exceeded the $500 billing threshold and a new renewal booking has been created pending your approval.</p>" +
                    "<table style='width:100%;border-collapse:collapse;'>" +
                    "<tr><td style='padding:8px;color:#666;'>New Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Parent Booking</td><td style='padding:8px;'>#" + parentId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (userName != null ? userName : "N/A") + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Phone</td><td style='padding:8px;'>" + (userPhone != null ? userPhone : "N/A") + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Period</td><td style='padding:8px;'>" + b.getEndDate().toString().substring(0,10) + " → " + newEndDate.toString().substring(0,10) + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Amount</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", totalCost) + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Deposit</td><td style='padding:8px;'>$0.00 (waived — renewal)</td></tr>" +
                    "</table>" +
                    "<div style='margin-top:20px;padding:12px;background:#fff3e0;border-radius:6px;border:1px solid #ffe0b2;'>" +
                    "<p style='margin:0;color:#e65100;'><strong>⚠️ Action Required:</strong> Review and approve this renewal booking. A new contract will be sent to the customer upon approval.</p>" +
                    "</div>" +
                    "<div style='margin-top:16px;'><a href='https://drivemcr.com/admin/bookings/" + renewal.getId() + "' style='background:#1976d2;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>Review Renewal →</a></div>" +
                    "</div>");
            } catch (Exception e) {
                System.err.println("[ExtendCustomer] Failed to notify admin of renewal: " + e.getMessage());
            }

            try {
                String userEmail = userClient.getUserEmail(userId);
                String userName  = userClient.getUserName(userId);
                String shortId   = renewal.getId().substring(Math.max(0, renewal.getId().length()-8)).toUpperCase();
                emailService.sendRawEmail(userEmail,
                    "Your extension request is pending approval — MCR Car Rental",
                    "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                    "<h2 style='color:#1976d2;'>Extension Request Received</h2>" +
                    "<p>Hi " + (userName != null ? userName.split(" ")[0] : "there") + ",</p>" +
                    "<p>Your extension request has been received and is pending approval from our team. " +
                    "We'll review it shortly and send you a new rental agreement to sign.</p>" +
                    "<table style='width:100%;border-collapse:collapse;margin:16px 0;'>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>New Period Ends</td><td style='padding:8px;'>" + newEndDate.toString().substring(0,10) + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Amount Due</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", totalCost) + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Deposit</td><td style='padding:8px;'>Waived (renewal)</td></tr>" +
                    "</table>" +
                    "<p>Questions? Call us at <a href='tel:+14692155413'>(469) 215-5413</a> or email <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                    "</div>");
            } catch (Exception e) {
                System.err.println("[ExtendCustomer] Failed to notify customer of renewal: " + e.getMessage());
            }

            // Create PaymentIntent with bookingId metadata so webhook can auto-record payment
            String renewalClientSecret = null;
            try {
                com.stripe.Stripe.apiKey = stripeSecretKey;
                com.stripe.param.PaymentIntentCreateParams piParams =
                    com.stripe.param.PaymentIntentCreateParams.builder()
                        .setAmount(Math.round(totalCost * 100.0))
                        .setCurrency("usd")
                        .setDescription("MCR Car Rental renewal #" + renewal.getId().substring(Math.max(0, renewal.getId().length()-8)).toUpperCase())
                        .putMetadata("bookingId", renewal.getId())
                        .putMetadata("type", "RENTAL_PAYMENT")
                        .setAutomaticPaymentMethods(com.stripe.param.PaymentIntentCreateParams.AutomaticPaymentMethods.builder().setEnabled(true).build())
                        .build();
                com.stripe.model.PaymentIntent pi = com.stripe.model.PaymentIntent.create(piParams);
                renewalClientSecret = pi.getClientSecret();
            } catch (Exception piEx) {
                System.err.println("[ExtendCustomer] Failed to create PaymentIntent for renewal: " + piEx.getMessage());
            }

            return ResponseEntity.ok(Map.of(
                "status", "renewal_pending",
                "renewalBookingId", renewal.getId(),
                "message", "Your extension has been submitted for approval. You'll receive a new agreement to sign shortly.",
                "totalCost", totalCost,
                "clientSecret", renewalClientSecret != null ? renewalClientSecret : ""
            ));
        }

        // ── Under $500 — extend existing booking as normal ────────────────
        b.getExtensions().add(new BookingExtension(
            currentEnd, newEndDate, additionalDays, extensionCost, taxAmount, totalCost, userId, "Customer extension"));
        b.setEndDate(newEndDate);
        b.setRentalDays(b.getRentalDays() + additionalDays);
        // Update dropoff time if customer selected a new one
        if (body.containsKey("dropoffTime") && !body.get("dropoffTime").toString().isBlank()) {
            b.setDropoffTime(body.get("dropoffTime").toString());
        }
        b.setTripEndingNotificationSent(false);
        b.setTripEnding4HrSent(false);
        b.setTripEnding1HrSent(false);
        b.setTotalPrice(b.getTotalPrice() + extensionCost);
        b.setTaxAmount(b.getTaxAmount() + taxAmount);
        b.setGrandTotal(b.getGrandTotal() + totalCost);
        repo.save(b);

        notificationService.notifyCustomer(userId,
            "Trip extended",
            "Your trip has been extended by " + additionalDays + " day" + (additionalDays > 1 ? "s" : "") + ".",
            "EXTENSION", b.getId());
        notificationService.notifyAdmin(
            "Trip extended by customer",
            "Customer extended booking by " + additionalDays + " day" + (additionalDays > 1 ? "s" : "") + ".",
            "EXTENSION", b.getId());

        try {
            String shortId     = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
            String userEmail   = userClient.getUserEmail(userId);
            String userName    = userClient.getUserName(userId);
            VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
            String vehicleName = vehicle != null
                ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                : "your vehicle";
            String displayName = userName != null ? userName.split(" ")[0] : "there";
            String newEndStr   = newEndDate.toString().substring(0, 10);

            if (userEmail != null && !userEmail.isBlank()) {
                emailService.sendRawEmail(userEmail,
                    "Trip Extended — Booking #" + shortId + " | MCR Car Rental",
                    "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                    "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
                    "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                    "<div style='padding:32px;background:#f9f9f9;'>" +
                    "<h2 style='color:#2e7d32;margin-top:0;'>✅ Trip Extended Successfully</h2>" +
                    "<p>Hi " + displayName + ",</p>" +
                    "<p>Your trip has been extended! Here are the updated details:</p>" +
                    "<div style='background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #e0e0e0;'>" +
                    "<table style='width:100%;border-collapse:collapse;'>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>New Return Date</td><td style='padding:8px;font-weight:bold;color:#1565C0;'>" + newEndStr + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Extension</td><td style='padding:8px;'>" + additionalDays + " day" + (additionalDays > 1 ? "s" : "") + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Extension Cost</td><td style='padding:8px;font-weight:bold;'>$" + String.format("%.2f", totalCost) + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>New Total</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", b.getGrandTotal()) + "</td></tr>" +
                    "</table></div>" +
                    "<p>Please remember to return the vehicle by <strong>" + newEndStr + " at " + (b.getDropoffTime() != null ? b.getDropoffTime() : "6:00 PM") + "</strong>.</p>" +
                    "<p>Questions? Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                    "</div>" +
                    "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental · <a href='https://drivemcr.com' style='color:#aaa;'>drivemcr.com</a></div>" +
                    "</div>");
            }
        } catch (Exception e) {
            System.err.println("[ExtendCustomer] Failed to send extension emails: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of(
            "status", "extended",
            "newEndDate", newEndDate.toString(),
            "additionalDays", additionalDays,
            "totalCost", totalCost
        ));
    }

    // -----------------------------------------------------------------------
    // PATCH /api/bookings/{id}/stripe-customer
    // -----------------------------------------------------------------------
    @PatchMapping("/{id}/stripe-customer")
    public ResponseEntity<?> saveStripeCustomer(@PathVariable("id") String id,
                                                 @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();
        String customerId = body.getOrDefault("stripeCustomerId", "").toString();
        String methodId   = body.getOrDefault("stripePaymentMethodId", "").toString();
        if (!customerId.isBlank()) b.setStripeCustomerId(customerId);
        if (!methodId.isBlank())   b.setStripePaymentMethodId(methodId);
        repo.save(b);
        return ResponseEntity.ok(Map.of("status", "saved"));
    }

    // -----------------------------------------------------------------------
    // PATCH /api/bookings/{id}/deposit-intent
    // -----------------------------------------------------------------------
    @PatchMapping("/{id}/deposit-intent")
    public ResponseEntity<?> saveDepositIntent(@PathVariable("id") String id,
                                                @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();
        String intentId = body.getOrDefault("depositPaymentIntentId", "").toString();
        if (!intentId.isBlank()) {
            b.setDepositPaymentIntentId(intentId);
            repo.save(b);
        }
        return ResponseEntity.ok(Map.of("status", "saved"));
    }

    // -----------------------------------------------------------------------
    // POST /api/bookings/{id}/extend — admin-initiated extension
    // -----------------------------------------------------------------------
    @PostMapping("/{id}/extend")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> extendBooking(@PathVariable("id") String id,
                                            @RequestHeader("X-User-Id") String adminId,
                                            @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();
        if ("CANCELLED".equals(b.getStatus()) || "REJECTED".equals(b.getStatus()))
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot extend a cancelled or rejected booking"));

        String newEndStr = body.getOrDefault("newEndDate", "").toString();
        String note      = body.getOrDefault("note", "").toString();
        if (newEndStr.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "newEndDate is required"));

        Instant newEndDate;
        try { newEndDate = Instant.parse(newEndStr); }
        catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "newEndDate must be ISO-8601")); }
        if (!newEndDate.isAfter(b.getEndDate()))
            return ResponseEntity.badRequest().body(Map.of("error", "newEndDate must be after current end date"));

        if ("PENDING_PAYMENT".equals(b.getExtensionPaymentStatus())
                || "PENDING_CASH".equals(b.getExtensionPaymentStatus())) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Please complete payment for the current pending extension before requesting a new one."));
        }

        Instant currentEnd = b.getEndDate();
        RentalSettings extSettings = settingsRepo.findById("global").orElse(new RentalSettings());
        int bufferHours = extSettings.getDropoffBufferHours();
        Instant bufferedNewEnd = newEndDate.plusSeconds(bufferHours * 3600L);

        List<Booking> conflicts = repo.findAll().stream()
            .filter(other -> !other.getId().equals(id))
            .filter(other -> b.getVehicleId().equals(other.getVehicleId()))
            .filter(other -> !"CANCELLED".equals(other.getStatus()) && !"REJECTED".equals(other.getStatus())
                          && !"LICENSE_REVIEW".equals(other.getStatus()))
            .filter(other -> currentEnd.isBefore(other.getEndDate()) && bufferedNewEnd.isAfter(other.getStartDate()))
            .collect(Collectors.toList());
        if (!conflicts.isEmpty()) {
            Booking next = conflicts.get(0);
            return ResponseEntity.status(409).body(Map.of(
                "error", "Extension conflicts with an existing booking starting " +
                    next.getStartDate().toString() +
                    (bufferHours > 0 ? " (includes " + bufferHours + "hr cleanup buffer)" : "")
            ));
        }

        java.time.LocalDate currentEndDate  = currentEnd.atZone(java.time.ZoneId.of("America/Chicago")).toLocalDate();
        java.time.LocalDate newEndLocalDate = newEndDate.atZone(java.time.ZoneId.of("America/Chicago")).toLocalDate();
        int    additionalDays = (int) (newEndLocalDate.toEpochDay() - currentEndDate.toEpochDay());
        double extensionCost;
        double taxAmount;
        // Use customWeeklyRate if set — bypasses dailyRate calculation
        if (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) {
            extensionCost = Math.round((b.getCustomWeeklyRate() * additionalDays / 7.0) * 100.0) / 100.0;
            taxAmount     = 0.0;
        } else {
            extensionCost = additionalDays * b.getDailyRate();
            taxAmount     = Math.round((extensionCost * (TAX_RATE / 100.0)) * 100.0) / 100.0;
        }
        double totalCost = extensionCost + taxAmount;

        if (b.getInsurance() != null && "PROVIDER".equals(b.getInsurance().getType())) {
            double newInsuranceCost = b.getInsurance().getDailyRate() * (b.getRentalDays() + additionalDays);
            b.getInsurance().setTotalCost(Math.round(newInsuranceCost * 100.0) / 100.0);
        }

        // Clear any existing pending extension first
        b.setExtensionPaymentStatus(null);
        b.setPendingExtensionEndDate(null);
        b.setPendingExtensionCost(0);
        b.setPendingExtensionTax(0);
        b.setPendingExtensionTotal(0);
        b.setExtensionAmountDue(0);
        b.setExtensionReminder1Sent(false);
        b.setExtensionReminder2Sent(false);

        // Save extension as pending payment
        b.setExtensionPaymentStatus("PENDING_PAYMENT");
        b.setPendingExtensionEndDate(newEndDate.toString());
        b.setPendingExtensionCost(extensionCost);
        b.setPendingExtensionTax(taxAmount);
        b.setPendingExtensionTotal(totalCost);
        b.setExtensionAmountDue(totalCost);
        repo.save(b);

        try {
            String     userEmail   = userClient.getUserEmail(b.getUserId());
            String     userName    = userClient.getUserName(b.getUserId());
            String     userPhone   = userClient.getUserPhone(b.getUserId());
            VehicleDto vehicle     = vehicleClient.getVehicleById(b.getVehicleId());
            String     vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
            int        vehicleYear = vehicle != null ? vehicle.getYear() : 0;

            System.out.println("[EXTENSION DEBUG] additionalDays=" + additionalDays
                + " dailyRate=" + b.getDailyRate()
                + " extensionCost=" + extensionCost
                + " taxAmount=" + taxAmount
                + " totalCost=" + totalCost);
            emailService.sendExtensionPaymentRequest(
                userEmail, b.getId(), vehicleName, newEndDate, totalCost,
                extensionCost, taxAmount,
                userName, userPhone,
                vehicle != null ? vehicle.getMake()  : "",
                vehicle != null ? vehicle.getModel() : "",
                vehicleYear, b);

            // Send SMS to customer with invoice link
            boolean sendSms = Boolean.parseBoolean(body.getOrDefault("sendSms", "false").toString());
            if (sendSms && userPhone != null && !userPhone.isBlank()) {
                try {
                    // Get invoice URL from pending extension
                    String invoiceMsg = "Hi " + (userName != null ? userName.split(" ")[0] : "there") + 
                        ", MCR Car Rental: Your trip extension to " + 
                        java.time.format.DateTimeFormatter.ofPattern("MMM d").withZone(java.time.ZoneId.of("America/Chicago")).format(newEndDate) +
                        " is ready. Amount due: $" + String.format("%.2f", totalCost) + 
                        ". Pay at drivemcr.com/dashboard. Questions? (469) 215-5413";
                    smsService.send(userPhone, invoiceMsg);
                    // Also notify admin
                    smsService.send(System.getenv("TWILIO_ADMIN_NUMBER"), "MCR Admin: Extension invoice sent to " + userName + " (" + userPhone + ") for $" + String.format("%.2f", totalCost));
                } catch (Exception smsEx) {
                    System.err.println("[Extend] SMS failed: " + smsEx.getMessage());
                }
            }

            emailService.sendRawEmail("support@drivemcr.com",
                "📅 Trip Extension Requested #" + b.getId().substring(Math.max(0,b.getId().length()-8)).toUpperCase() + " — " + vehicleName,
                "<div style='font-family:Arial;padding:20px;'>" +
                "<h2 style='color:#1976d2;'>📅 Customer Requested Extension</h2>" +
                "<p>Booking <strong>#" + b.getId().substring(Math.max(0,b.getId().length()-8)).toUpperCase() + "</strong> (" + vehicleName + ")</p>" +
                "<p>Customer: " + userName + " (" + userEmail + ")</p>" +
                "<p>New return date: <strong>" + newEndDate.toString() + "</strong></p>" +
                "<p>Extension cost: <strong>$" + String.format("%.2f", totalCost) + "</strong></p>" +
                "<p>Payment request sent to customer. Awaiting payment.</p>" +
                "</div>");
        } catch (Exception e) {
            System.err.println("Email error on extend: " + e.getMessage()); e.printStackTrace();
        }

        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // PUT /api/bookings/{id} — admin update booking fields
    // -----------------------------------------------------------------------
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> updateBooking(@PathVariable("id") String id,
                                            @RequestBody Map<String, Object> body) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();

        // Core booking fields
        if (body.containsKey("status"))    b.setStatus(body.get("status").toString());
        if (body.containsKey("startDate")) b.setStartDate(Instant.parse(body.get("startDate").toString()));
        if (body.containsKey("endDate"))   b.setEndDate(Instant.parse(body.get("endDate").toString()));
        if (body.containsKey("userId"))    b.setUserId(body.get("userId").toString());
        if (body.containsKey("startDate") || body.containsKey("endDate")) {
            long d = Math.max(1, Duration.between(b.getStartDate(), b.getEndDate()).toDays());
            double base = Math.round(b.getDailyRate() * d * 100.0) / 100.0, tax = Math.round((base * (TAX_RATE / 100.0)) * 100.0) / 100.0;
            b.setRentalDays((int) d); b.setBasePrice(base);
            b.setTaxAmount(tax);      b.setGrandTotal(base + tax);
            b.setTotalPrice(base);
        }

        // Notification flags
        if (body.containsKey("tripEndingNotificationSent"))
            b.setTripEndingNotificationSent(Boolean.parseBoolean(body.get("tripEndingNotificationSent").toString()));
        if (body.containsKey("tripEnding4HrSent"))
            b.setTripEnding4HrSent(Boolean.parseBoolean(body.get("tripEnding4HrSent").toString()));
        if (body.containsKey("tripEnding1HrSent"))
            b.setTripEnding1HrSent(Boolean.parseBoolean(body.get("tripEnding1HrSent").toString()));
        if (body.containsKey("reviewRequestSent"))
            b.setReviewRequestSent(Boolean.parseBoolean(body.get("reviewRequestSent").toString()));
        if (body.containsKey("overdueNoticeSent"))
            b.setOverdueNoticeSent(Boolean.parseBoolean(body.get("overdueNoticeSent").toString()));

        // Payment fields
        if (body.containsKey("rentalCardPaid"))
            b.setRentalCardPaid(Double.parseDouble(body.get("rentalCardPaid").toString()));
        if (body.containsKey("rentalCashPaid"))
            b.setRentalCashPaid(Double.parseDouble(body.get("rentalCashPaid").toString()));
        if (body.containsKey("depositCardPaid"))
            b.setDepositCardPaid(Double.parseDouble(body.get("depositCardPaid").toString()));
        if (body.containsKey("depositCashPaid"))
            b.setDepositCashPaid(Double.parseDouble(body.get("depositCashPaid").toString()));
        if (body.containsKey("depositCollected"))
            b.setDepositCollected(Boolean.parseBoolean(body.get("depositCollected").toString()));
        if (body.containsKey("customWeeklyRate")) {
            Object v = body.get("customWeeklyRate");
            b.setCustomWeeklyRate(v == null ? null : Double.parseDouble(v.toString()));
        }
        if (body.containsKey("depositAmount"))
            b.setDepositAmount(Double.parseDouble(body.get("depositAmount").toString()));
        if (body.containsKey("grandTotal"))
            b.setGrandTotal(Double.parseDouble(body.get("grandTotal").toString()));
        if (body.containsKey("extensionPaymentStatus"))
            b.setExtensionPaymentStatus(body.get("extensionPaymentStatus").toString());

        // Extension fields
        if (body.containsKey("extensionAmountDue"))
            b.setExtensionAmountDue(Double.parseDouble(body.get("extensionAmountDue").toString()));
        if (body.containsKey("extensionReminder1Sent"))
            b.setExtensionReminder1Sent(Boolean.parseBoolean(body.get("extensionReminder1Sent").toString()));
        if (body.containsKey("extensionReminder2Sent"))
            b.setExtensionReminder2Sent(Boolean.parseBoolean(body.get("extensionReminder2Sent").toString()));
        if (body.containsKey("pendingExtensionEndDate")) {
            Object v = body.get("pendingExtensionEndDate");
            b.setPendingExtensionEndDate(v == null ? null : v.toString());
        }
        if (body.containsKey("pendingExtensionTotal"))
            b.setPendingExtensionTotal(Double.parseDouble(body.get("pendingExtensionTotal").toString()));
        if (body.containsKey("pendingExtensionCost"))
            b.setPendingExtensionCost(Double.parseDouble(body.get("pendingExtensionCost").toString()));
        if (body.containsKey("pendingExtensionTax"))
            b.setPendingExtensionTax(Double.parseDouble(body.get("pendingExtensionTax").toString()));

        // Additional booking fields
        if (body.containsKey("vehicleId") && !body.get("vehicleId").toString().isBlank())
            b.setVehicleId(body.get("vehicleId").toString());
        if (body.containsKey("autoExtend"))
            b.setAutoExtend(Boolean.parseBoolean(body.get("autoExtend").toString()));
        if (body.containsKey("dailyRate"))
            b.setDailyRate(Double.parseDouble(body.get("dailyRate").toString()));
        if (body.containsKey("totalPrice"))
            b.setTotalPrice(Double.parseDouble(body.get("totalPrice").toString()));
        if (body.containsKey("basePrice"))
            b.setBasePrice(Double.parseDouble(body.get("basePrice").toString()));
        if (body.containsKey("rentalDays"))
            b.setRentalDays(Integer.parseInt(body.get("rentalDays").toString()));

        // Auto-compute collected flags — set both true AND false so manual updates are reflected
        double totalRentalPaid  = b.getRentalCardPaid() + b.getRentalCashPaid();
        double totalDepositPaid = b.getDepositCardPaid() + b.getDepositCashPaid();
        if (b.getGrandTotal() > 0.01)
            b.setRentalFeeCollected(totalRentalPaid >= b.getGrandTotal() - 0.01);
        if (b.getDepositAmount() <= 0.01)
            b.setDepositCollected(true);
        else
            b.setDepositCollected(totalDepositPaid >= b.getDepositAmount() - 0.01);

        repo.save(b);
        return ResponseEntity.ok(b);
    }

    // -----------------------------------------------------------------------
    // DELETE /api/bookings/{id} — admin only, cleanup
    // -----------------------------------------------------------------------
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'DELEGATE_MANAGER', 'DELEGATE_FINANCIAL')")
    public ResponseEntity<?> delete(@PathVariable("id") String id) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        Booking b = opt.get();
        if ("CONFIRMED".equals(b.getStatus()))
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot delete a confirmed booking. Cancel it first."));
        repo.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }

    // -----------------------------------------------------------------------
    // GET endpoints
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
        return ResponseEntity.ok(repo.findAll().stream()
            .filter(b -> vehicleId.equals(b.getVehicleId()))
            .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
            .collect(Collectors.toList()));
    }

    @GetMapping("/availability")
    public ResponseEntity<?> checkAvailability(@RequestParam("vehicleId") String vehicleId,
                                                @RequestParam("startDate") String startStr,
                                                @RequestParam("endDate") String endStr) {
        try {
            Instant start = Instant.parse(startStr), end = Instant.parse(endStr);
            long conflicts = repo.findAll().stream()
                .filter(b -> vehicleId.equals(b.getVehicleId()))
                .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
                .filter(b -> start.isBefore(b.getEndDate()) && end.isAfter(b.getStartDate()))
                .count();
            return ResponseEntity.ok(Map.of("available", conflicts == 0, "conflicts", conflicts));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid date format"));
        }
    }

    // -----------------------------------------------------------------------
    // Private helpers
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

    @GetMapping("/host/{hostId}")
    public ResponseEntity<?> getBookingsByHost(@PathVariable("hostId") String hostId) {
        try {
            List<com.mcr.rental.booking.client.VehicleDto> hostVehicles =
                vehicleClient.getVehiclesByHost(hostId);
            if (hostVehicles == null || hostVehicles.isEmpty())
                return ResponseEntity.ok(java.util.List.of());

            java.util.Set<String> vehicleIds = hostVehicles.stream()
                .map(com.mcr.rental.booking.client.VehicleDto::getId)
                .collect(java.util.stream.Collectors.toSet());

            List<Booking> bookings = repo.findAll().stream()
                .filter(b -> vehicleIds.contains(b.getVehicleId()))
                .sorted((a, b2) -> {
                    if (b2.getStartDate() != null && a.getStartDate() != null)
                        return b2.getStartDate().compareTo(a.getStartDate());
                    return 0;
                })
                .collect(Collectors.toList());

            return ResponseEntity.ok(bookings);
        } catch (Exception e) {
            return ResponseEntity.ok(java.util.List.of());
        }
    }

    // ═════════════════════════════════════════════════════════════════════
    // One-click extension: public link (last name check) + saved card
    // GET/POST /api/bookings/quick-extend/{id}
    // ═════════════════════════════════════════════════════════════════════
    @org.springframework.beans.factory.annotation.Autowired
    private com.mcr.rental.booking.service.SmsService quickSmsService;
    private final java.util.concurrent.ConcurrentHashMap<String, long[]> quickExtendFails = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int[] QUICK_DAY_OPTIONS = {1, 2, 3, 7};

    private boolean quickLocked(String id) {
        long[] f = quickExtendFails.get(id);
        if (f == null) return false;
        if (System.currentTimeMillis() - f[1] > 15 * 60 * 1000L) { quickExtendFails.remove(id); return false; }
        return f[0] >= 5;
    }

    private void quickFail(String id) {
        quickExtendFails.compute(id, (k, f) -> {
            long now = System.currentTimeMillis();
            if (f == null || now - f[1] > 15 * 60 * 1000L) return new long[]{1, now};
            f[0]++;
            return f;
        });
    }

    private boolean quickLastNameOk(Booking b, String lastName) {
        if (lastName == null || lastName.isBlank()) return false;
        String full = userClient.getUserName(b.getUserId());
        if (full == null || full.isBlank()) return false;
        String want = lastName.replaceAll("[^A-Za-z]", "").toLowerCase();
        if (want.length() < 2) return false;
        String[] parts = full.trim().split("\\s+");
        if (parts.length == 1) return parts[0].replaceAll("[^A-Za-z]", "").toLowerCase().equals(want);
        for (int i = 1; i < parts.length; i++) {
            if (parts[i].replaceAll("[^A-Za-z]", "").toLowerCase().equals(want)) return true;
        }
        return false;
    }

    private String quickEligibility(Booking b) {
        if (!"CONFIRMED".equals(b.getStatus())) return "This booking is not active.";
        if (b.getEndDate() == null) return "This booking has no return date.";
        if (!"DAILY".equals(b.getRentalType())) return "Please call us to extend a weekly or monthly rental: (469) 215-5413";
        if (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) return "Please call us to extend this rental: (469) 215-5413";
        return null;
    }

    private Map<String, Object> quickQuote(Booking b, int days) {
        Instant currentEnd = b.getEndDate();
        Instant newEnd = currentEnd.plus(days, java.time.temporal.ChronoUnit.DAYS);
        RentalSettings qs = settingsRepo.findById("global").orElse(new RentalSettings());
        Instant buffered = newEnd.plusSeconds(qs.getDropoffBufferHours() * 3600L);
        boolean conflict = repo.findAll().stream()
            .filter(o -> !o.getId().equals(b.getId()))
            .filter(o -> b.getVehicleId().equals(o.getVehicleId()))
            .filter(o -> !"CANCELLED".equals(o.getStatus()) && !"REJECTED".equals(o.getStatus())
                      && !"LICENSE_REVIEW".equals(o.getStatus()))
            .anyMatch(o -> currentEnd.isBefore(o.getEndDate()) && buffered.isAfter(o.getStartDate()));
        double cost  = Math.round(days * b.getDailyRate() * 100.0) / 100.0;
        double tax   = Math.round(cost * (TAX_RATE / 100.0) * 100.0) / 100.0;
        double total = Math.round((cost + tax) * 100.0) / 100.0;
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("days", days);
        m.put("available", !conflict);
        m.put("extensionCost", cost);
        m.put("taxAmount", tax);
        m.put("totalCost", total);
        m.put("newEndDate", newEnd.toString());
        return m;
    }

    private String quickCardLabel(Booking b) {
        String pmId = b.getStripePaymentMethodId();
        String cid  = b.getStripeCustomerId();
        if (pmId == null || pmId.isBlank() || cid == null || cid.isBlank()) return null;
        try {
            com.stripe.Stripe.apiKey = stripeSecretKey;
            com.stripe.model.PaymentMethod pm = com.stripe.model.PaymentMethod.retrieve(pmId);
            if (pm != null && pm.getCard() != null) {
                String brand = pm.getCard().getBrand() != null ? pm.getCard().getBrand() : "Card";
                brand = brand.substring(0, 1).toUpperCase() + brand.substring(1);
                return brand + " ending " + pm.getCard().getLast4();
            }
            return "Card on file";
        } catch (Exception e) {
            System.err.println("[QuickExtend] Card lookup failed: " + e.getMessage());
            return null;
        }
    }

    @GetMapping("/quick-extend/{id}")
    public ResponseEntity<?> quickExtendInfo(@PathVariable("id") String id,
                                             @RequestParam(value = "lastName", required = false) String lastName) {
        Optional<Booking> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(Map.of("error", "Booking not found."));
        Booking b = opt.get();
        if (quickLocked(id))
            return ResponseEntity.status(429).body(Map.of("error", "Too many attempts. Please try again in 15 minutes or call (469) 215-5413."));
        if (!quickLastNameOk(b, lastName)) {
            quickFail(id);
            return ResponseEntity.status(400).body(Map.of("error", "That last name does not match this booking."));
        }
        String why = quickEligibility(b);
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        if (why != null) { out.put("eligible", false); out.put("message", why); return ResponseEntity.ok(out); }
        String st = b.getExtensionPaymentStatus();
        if ("PENDING_PAYMENT".equals(st) || "BALANCE_DUE".equals(st)) {
            out.put("eligible", false);
            out.put("payUrl", "/pay-extension/" + b.getId());
            out.put("message", "You already have an extension waiting for payment.");
            return ResponseEntity.ok(out);
        }
        VehicleDto v = vehicleClient.getVehicleById(b.getVehicleId());
        List<Map<String, Object>> options = new java.util.ArrayList<>();
        for (int d : QUICK_DAY_OPTIONS) options.add(quickQuote(b, d));
        out.put("eligible", true);
        out.put("vehicle", v != null ? v.getYear() + " " + v.getMake() + " " + v.getModel() : "your vehicle");
        out.put("currentEnd", b.getEndDate().toString());
        out.put("card", quickCardLabel(b));
        out.put("options", options);
        return ResponseEntity.ok(out);
    }

    @PostMapping("/quick-extend/{id}")
    public ResponseEntity<?> quickExtendDo(@PathVariable("id") String id, @RequestBody Map<String, Object> body) {
        String lastName = body.getOrDefault("lastName", "").toString();
        int days;
        try { days = Integer.parseInt(body.getOrDefault("days", "0").toString()); }
        catch (Exception e) { return ResponseEntity.badRequest().body(Map.of("error", "Invalid number of days.")); }
        boolean allowed = false;
        for (int d : QUICK_DAY_OPTIONS) if (d == days) allowed = true;
        if (!allowed) return ResponseEntity.badRequest().body(Map.of("error", "Invalid number of days."));
        String seenEnd = body.getOrDefault("currentEnd", "").toString();

        synchronized (("quick-ext-" + id).intern()) {
            Optional<Booking> opt = repo.findById(id);
            if (opt.isEmpty()) return ResponseEntity.status(404).body(Map.of("error", "Booking not found."));
            Booking b = opt.get();
            if (quickLocked(id))
                return ResponseEntity.status(429).body(Map.of("error", "Too many attempts. Please try again in 15 minutes or call (469) 215-5413."));
            if (!quickLastNameOk(b, lastName)) {
                quickFail(id);
                return ResponseEntity.status(400).body(Map.of("error", "That last name does not match this booking."));
            }
            String why = quickEligibility(b);
            if (why != null) return ResponseEntity.status(409).body(Map.of("error", why));
            String st = b.getExtensionPaymentStatus();
            if ("PENDING_PAYMENT".equals(st) || "BALANCE_DUE".equals(st))
                return ResponseEntity.ok(Map.of("status", "pay_link", "url", "/pay-extension/" + b.getId(),
                    "message", "You already have an extension waiting for payment."));
            if (!seenEnd.isBlank() && !seenEnd.equals(b.getEndDate().toString()))
                return ResponseEntity.status(409).body(Map.of("error", "Your trip was just updated. Please reload this page."));

            Map<String, Object> q = quickQuote(b, days);
            if (!Boolean.TRUE.equals(q.get("available")))
                return ResponseEntity.status(409).body(Map.of("error", "Sorry, that vehicle is booked right after your trip. Please call (469) 215-5413."));
            double cost  = (double) q.get("extensionCost");
            double tax   = (double) q.get("taxAmount");
            double total = (double) q.get("totalCost");
            Instant currentEnd = b.getEndDate();
            Instant newEnd = Instant.parse(q.get("newEndDate").toString());
            String shortId = b.getId().substring(Math.max(0, b.getId().length() - 8)).toUpperCase();

            String pmId = b.getStripePaymentMethodId();
            String cid  = b.getStripeCustomerId();
            boolean paid = false;
            String declineNote = null;
            if (pmId != null && !pmId.isBlank() && cid != null && !cid.isBlank()) {
                try {
                    com.stripe.Stripe.apiKey = stripeSecretKey;
                    com.stripe.param.PaymentIntentCreateParams params =
                        com.stripe.param.PaymentIntentCreateParams.builder()
                            .setAmount(Math.round(total * 100.0))
                            .setCurrency("usd")
                            .setCustomer(cid)
                            .setPaymentMethod(pmId)
                            .setConfirm(true)
                            .setOffSession(true)
                            .setDescription("MCR Car Rental " + days + "-day extension #" + shortId)
                            .putMetadata("quickExtendBookingId", id)
                            .putMetadata("type", "QUICK_EXTEND")
                            .build();
                    com.stripe.net.RequestOptions ro = com.stripe.net.RequestOptions.builder()
                        .setIdempotencyKey("quick-ext-" + id + "-" + newEnd).build();
                    com.stripe.model.PaymentIntent pi = com.stripe.model.PaymentIntent.create(params, ro);
                    paid = "succeeded".equals(pi.getStatus());
                    if (!paid) declineNote = "Your bank needs extra confirmation.";
                } catch (com.stripe.exception.CardException ce) {
                    declineNote = "Your card was declined.";
                    System.err.println("[QuickExtend] Card declined for " + id + ": " + ce.getMessage());
                } catch (Exception e) {
                    declineNote = "We could not charge your saved card.";
                    System.err.println("[QuickExtend] Charge failed for " + id + ": " + e.getMessage());
                }
            } else {
                declineNote = "No saved card on this booking.";
            }

            if (!paid) {
                // fall back to the normal pay page: hold the extension as pending so the pay link works
                b.setPendingExtensionEndDate(newEnd.toString());
                b.setPendingExtensionCost(cost);
                b.setPendingExtensionTax(tax);
                b.setPendingExtensionTotal(total);
                b.setExtensionPaymentStatus("PENDING_PAYMENT");
                repo.save(b);
                return ResponseEntity.ok(Map.of("status", "pay_link", "url", "/pay-extension/" + b.getId(),
                    "message", declineNote + " Please complete payment on the next page."));
            }

            BookingExtension ext = new BookingExtension(currentEnd, newEnd, days, cost, tax, total, b.getUserId(), "One-click extension");
            ext.setPaymentMethod("CARD");
            b.getExtensions().add(ext);
            b.setEndDate(newEnd);
            b.setRentalDays(b.getRentalDays() + days);
            b.setTripEndingNotificationSent(false);
            b.setTripEnding4HrSent(false);
            b.setTripEnding1HrSent(false);
            b.setTotalPrice(b.getTotalPrice() + cost);
            b.setTaxAmount(b.getTaxAmount() + tax);
            b.setGrandTotal(b.getGrandTotal() + total);
            b.setRentalCardPaid(b.getRentalCardPaid() + total);
            repo.save(b);

            String dayWord = days == 1 ? "1 day" : days + " days";
            try {
                notificationService.notifyCustomer(b.getUserId(), "Trip extended",
                    "Your trip has been extended by " + dayWord + ".", "EXTENSION", b.getId());
                notificationService.notifyAdmin("Trip extended by customer",
                    "Customer extended booking by " + dayWord + " (one-click).", "EXTENSION", b.getId());
            } catch (Exception ignored) {}
            try {
                String phone = userClient.getUserPhone(b.getUserId());
                String name  = userClient.getUserName(b.getUserId());
                String first = (name != null && !name.isBlank()) ? name.split(" ")[0] : "there";
                if (phone != null && !phone.isBlank())
                    quickSmsService.send(phone, "MCR Car Rental: Thanks " + first + "! Your trip is extended by " + dayWord
                        + " ($" + String.format("%.2f", total) + " charged). New return: "
                        + java.time.format.DateTimeFormatter.ofPattern("MMM d 'at' h:mma z")
                            .withZone(java.time.ZoneId.of("America/Chicago")).format(newEnd));
                quickSmsService.send("+14692155413", "MCR Admin: " + (name != null ? name : "Customer") + " extended #" + shortId
                    + " by " + dayWord + " with one click. $" + String.format("%.2f", total) + " charged to the saved card.");
            } catch (Exception ignored) {}
            System.out.println("[QuickExtend] Extended booking=" + id + " days=" + days + " total=$" + total);
            Map<String, Object> ok = new java.util.LinkedHashMap<>();
            ok.put("status", "extended");
            ok.put("newEndDate", newEnd.toString());
            ok.put("totalCharged", total);
            return ResponseEntity.ok(ok);
        }
    }
}
