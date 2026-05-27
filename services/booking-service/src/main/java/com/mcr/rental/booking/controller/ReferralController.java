package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.model.PromoCode;
import com.mcr.rental.booking.model.Referral;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.PromoCodeRepository;
import com.mcr.rental.booking.repo.ReferralRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/referrals")
public class ReferralController {

    // Referral discount for new customer (percent off)
    private static final double NEW_CUSTOMER_DISCOUNT_PCT = 10.0;
    // Credit for referrer (percent of booking value)
    private static final double REFERRER_CREDIT_PCT       = 5.0;

    private final ReferralRepository  referralRepo;
    private final PromoCodeRepository promoRepo;
    private final BookingRepository   bookingRepo;
    private final UserClient          userClient;
    private final BookingEmailService emailService;

    public ReferralController(ReferralRepository referralRepo,
                               PromoCodeRepository promoRepo,
                               BookingRepository bookingRepo,
                               UserClient userClient,
                               BookingEmailService emailService) {
        this.referralRepo = referralRepo;
        this.promoRepo    = promoRepo;
        this.bookingRepo  = bookingRepo;
        this.userClient   = userClient;
        this.emailService = emailService;
    }

    // ── GET /api/referrals/my-code — customer gets their referral code ────
    @GetMapping("/my-code")
    public ResponseEntity<?> getMyCode(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Not authenticated"));

        // Check if user has a completed booking (earn referral after first booking)
        long confirmedBookings = bookingRepo.findByUserId(userId).stream()
            .filter(b -> "CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
            .count();

        if (confirmedBookings == 0)
            return ResponseEntity.ok(Map.of(
                "eligible", false,
                "message", "Complete your first booking to unlock your referral code!"
            ));

        // Get or create referral code
        Referral referral = referralRepo.findByReferrerId(userId)
            .orElseGet(() -> createReferral(userId));

        String shareUrl = "https://drivemcr.com/?ref=" + referral.getReferralCode();
        String shareMsg = "Rent a premium car in Prosper TX at MCR Car Rental! Use my code " +
            referral.getReferralCode() + " for 10% off your first booking. Book at " + shareUrl;

        return ResponseEntity.ok(Map.of(
            "eligible",     true,
            "referralCode", referral.getReferralCode(),
            "shareUrl",     shareUrl,
            "shareMessage", shareMsg,
            "totalUses",    referral.getTotalUses(),
            "totalEarned",  referral.getTotalEarned(),
            "uses",         referral.getUses()
        ));
    }

    // ── GET /api/referrals/validate/{code} — check if referral code valid ─
    @GetMapping("/validate/{code}")
    public ResponseEntity<?> validateCode(@PathVariable("code") String code) {
        Optional<Referral> opt = referralRepo.findByReferralCode(code.toUpperCase());
        if (opt.isEmpty() || !opt.get().isActive())
            return ResponseEntity.ok(Map.of("valid", false, "message", "Invalid referral code"));

        Referral r = opt.get();
        return ResponseEntity.ok(Map.of(
            "valid",       true,
            "referrerName", r.getReferrerName() != null ? r.getReferrerName().split(" ")[0] : "a friend",
            "discount",    NEW_CUSTOMER_DISCOUNT_PCT + "% off your booking",
            "code",        r.getReferralCode()
        ));
    }

    // ── POST /api/referrals/apply — apply referral on confirmed booking ───
    // Called internally when a booking is confirmed with a referral code
    @PostMapping("/apply")
    public ResponseEntity<?> applyReferral(@RequestBody Map<String, Object> body) {
        String referralCode = body.getOrDefault("referralCode", "").toString().toUpperCase();
        String bookingId    = body.getOrDefault("bookingId", "").toString();
        String newUserId    = body.getOrDefault("newUserId", "").toString();
        double bookingTotal = Double.parseDouble(body.getOrDefault("bookingTotal", "0").toString());

        if (referralCode.isBlank() || bookingId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "referralCode and bookingId required"));

        Optional<Referral> opt = referralRepo.findByReferralCode(referralCode);
        if (opt.isEmpty() || !opt.get().isActive())
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid referral code"));

        Referral referral = opt.get();

        // Don't let someone use their own referral code
        if (referral.getReferrerId().equals(newUserId))
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot use your own referral code"));

        // Calculate credit for referrer
        double creditAmount = Math.round(bookingTotal * (REFERRER_CREDIT_PCT / 100.0) * 100.0) / 100.0;
        double creditMin    = 10.0; // minimum $10 credit
        creditAmount        = Math.max(creditAmount, creditMin);

        // Create credit promo code for referrer
        String creditCode = "REFCREDIT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        PromoCode credit  = new PromoCode();
        credit.setCode(creditCode);
        credit.setDescription("Referral credit — friend booked using your code " + referralCode);
        credit.setDiscountType("FIXED");
        credit.setDiscountValue(creditAmount);
        credit.setMaxUses(1);
        credit.setActive(true);
        credit.setCreatedBy("referral-system");
        credit.setExpiresAt(Instant.now().plusSeconds(365L * 24 * 3600)); // 1 year
        credit.setNotes("Referral reward for " + referral.getReferrerName());
        promoRepo.save(credit);

        // Record use
        Referral.ReferralUse use = new Referral.ReferralUse();
        use.setBookingId(bookingId);
        use.setNewUserId(newUserId);
        use.setNewUserEmail(userClient.getUserEmail(newUserId));
        use.setDiscountGiven(bookingTotal * (NEW_CUSTOMER_DISCOUNT_PCT / 100.0));
        use.setCreditEarned(creditAmount);
        use.setCreditCode(creditCode);
        referral.getUses().add(use);
        referral.setTotalUses(referral.getTotalUses() + 1);
        referral.setTotalEarned(referral.getTotalEarned() + creditAmount);
        referralRepo.save(referral);

        // Email referrer their credit
        try {
            emailService.sendReferralCredit(
                referral.getReferrerEmail(),
                referral.getReferrerName(),
                creditCode,
                creditAmount,
                use.getNewUserEmail()
            );
        } catch (Exception e) {
            System.err.println("Failed to send referral credit email: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of(
            "status",       "applied",
            "creditCode",   creditCode,
            "creditAmount", creditAmount,
            "referrerName", referral.getReferrerName()
        ));
    }

    // ── GET /api/referrals — admin view all referrals ────────────────────
    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<Referral> listAll() { return referralRepo.findAll(); }

    // ── Helper ────────────────────────────────────────────────────────────
    private Referral createReferral(String userId) {
        String name  = userClient.getUserName(userId);
        String email = userClient.getUserEmail(userId);

        // Generate code from name + random suffix
        String namePart = name != null
            ? name.toUpperCase().replaceAll("[^A-Z]", "").substring(0, Math.min(4, name.replaceAll("[^A-Za-z]","").length()))
            : "MCR";
        String code = "MCR-" + namePart + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        // Also create a promo code so it works in the existing promo system
        PromoCode promo = new PromoCode();
        promo.setCode(code);
        promo.setDescription("Referral code for " + name);
        promo.setDiscountType("PERCENT");
        promo.setDiscountValue(NEW_CUSTOMER_DISCOUNT_PCT);
        promo.setMaxUses(0); // unlimited
        promo.setActive(true);
        promo.setCreatedBy("referral-system");
        promo.setNotes("Referral code — referrer: " + userId);
        promoRepo.save(promo);

        Referral referral = new Referral();
        referral.setReferralCode(code);
        referral.setReferrerId(userId);
        referral.setReferrerName(name);
        referral.setReferrerEmail(email);
        return referralRepo.save(referral);
    }
}
