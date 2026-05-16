package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.PromoCode;
import com.mcr.rental.booking.repo.PromoCodeRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/promo-codes")
public class PromoCodeController {

    private final PromoCodeRepository repo;

    public PromoCodeController(PromoCodeRepository repo) {
        this.repo = repo;
    }

    // POST /api/promo-codes/validate — public, validate a code and get discount
    @PostMapping("/validate")
    public ResponseEntity<?> validate(@RequestBody Map<String, Object> body) {
        String code = body.getOrDefault("code", "").toString().toUpperCase().trim();
        double grandTotal = Double.parseDouble(body.getOrDefault("grandTotal", "0").toString());

        if (code.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Code is required"));

        Optional<PromoCode> opt = repo.findByCode(code);
        if (opt.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid promo code"));

        PromoCode promo = opt.get();

        if (!promo.isActive())
            return ResponseEntity.badRequest().body(Map.of("error", "This promo code is no longer active"));

        if (promo.getExpiresAt() != null && Instant.now().isAfter(promo.getExpiresAt()))
            return ResponseEntity.badRequest().body(Map.of("error", "This promo code has expired"));

        if (promo.getMaxUses() > 0 && promo.getUsedCount() >= promo.getMaxUses())
            return ResponseEntity.badRequest().body(Map.of("error", "This promo code has reached its usage limit"));

        // Calculate discounted total
        double discountedTotal;
        double discountAmount;
        String discountLabel;

        if (promo.getFixedTotal() > 0) {
            // Fixed total override
            discountedTotal = promo.getFixedTotal();
            discountAmount  = grandTotal - promo.getFixedTotal();
            discountLabel   = "Fixed price: $" + String.format("%.2f", promo.getFixedTotal());
        } else if ("PERCENT".equals(promo.getDiscountType())) {
            discountAmount  = grandTotal * (promo.getDiscountValue() / 100.0);
            discountedTotal = grandTotal - discountAmount;
            discountLabel   = (int) promo.getDiscountValue() + "% off";
        } else {
            // FIXED dollar amount off
            discountAmount  = Math.min(promo.getDiscountValue(), grandTotal);
            discountedTotal = grandTotal - discountAmount;
            discountLabel   = "$" + String.format("%.2f", promo.getDiscountValue()) + " off";
        }

        return ResponseEntity.ok(Map.of(
            "valid",           true,
            "code",            promo.getCode(),
            "description",     promo.getDescription() != null ? promo.getDescription() : "",
            "discountLabel",   discountLabel,
            "discountAmount",  Math.round(discountAmount * 100.0) / 100.0,
            "discountedTotal", Math.round(discountedTotal * 100.0) / 100.0,
            "discountType",    promo.getDiscountType() != null ? promo.getDiscountType() : "FIXED_TOTAL",
            "discountValue",   promo.getDiscountValue(),
            "fixedTotal",      promo.getFixedTotal()
        ));
    }

    // GET /api/promo-codes — admin only
    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<PromoCode> list() { return repo.findAll(); }

    // POST /api/promo-codes — admin create
    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> create(
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody PromoCode promo) {
        if (promo.getCode() == null || promo.getCode().isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Code is required"));
        if (repo.findByCode(promo.getCode().toUpperCase()).isPresent())
            return ResponseEntity.badRequest().body(Map.of("error", "Code already exists"));
        promo.setCode(promo.getCode().toUpperCase().trim());
        promo.setCreatedBy(adminId);
        promo.setCreatedAt(Instant.now());
        promo.setActive(true);
        return ResponseEntity.ok(repo.save(promo));
    }

    // PATCH /api/promo-codes/{id}/deactivate — admin
    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> deactivate(@PathVariable("id") String id) {
        return repo.findById(id).map(p -> {
            p.setActive(false);
            return ResponseEntity.ok(repo.save(p));
        }).orElse(ResponseEntity.notFound().build());
    }

    // DELETE /api/promo-codes/{id} — admin
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> delete(@PathVariable("id") String id) {
        if (repo.findById(id).isEmpty()) return ResponseEntity.notFound().build();
        repo.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }
}
