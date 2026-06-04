package com.mcr.rental.pricing;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * MCR Pricing Controller
 *
 * GET /api/pricing/quote
 *   ?vehicleClass=SUV
 *   &startDate=2026-07-04
 *   &endDate=2026-07-11
 *   &platform=MCR        (MCR, TURO, OUTDOORSY, WHEELBASE)
 *
 * GET /api/pricing/compare
 *   ?vehicleClass=SUV
 *   &startDate=2026-07-04
 *   &endDate=2026-07-11
 *   (returns price across ALL platforms side by side)
 */
@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    /**
     * Get a price quote for a specific platform.
     * Called by MCR frontend when customer selects dates.
     */
    @GetMapping("/quote")
    public ResponseEntity<?> quote(
            @RequestParam(name = "vehicleClass",         defaultValue = "MIDSIZE") String vehicleClass,
            @RequestParam(name = "startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(name = "platform",             defaultValue = "MCR") String platform) {

        try {
            PricingService.PricingQuote quote =
                pricingService.calculatePrice(vehicleClass, startDate, endDate, platform);
            return ResponseEntity.ok(quote.toMap());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Compare prices across all platforms side by side.
     * Useful for admin to verify platform pricing is correctly marked up.
     */
    @GetMapping("/compare")
    public ResponseEntity<?> compare(
            @RequestParam(name = "vehicleClass",         defaultValue = "MIDSIZE") String vehicleClass,
            @RequestParam(name = "startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        try {
            var mcr       = pricingService.calculatePrice(vehicleClass, startDate, endDate, "MCR");
            var turo      = pricingService.calculatePrice(vehicleClass, startDate, endDate, "TURO");
            var outdoorsy = pricingService.calculatePrice(vehicleClass, startDate, endDate, "OUTDOORSY");
            var wheelbase = pricingService.calculatePrice(vehicleClass, startDate, endDate, "WHEELBASE");

            return ResponseEntity.ok(Map.of(
                "vehicleClass",  vehicleClass,
                "startDate",     startDate.toString(),
                "endDate",       endDate.toString(),
                "days",          mcr.days,
                "duration",      mcr.durationLabel,
                "seasonalRate",  mcr.seasonalLabel,
                "platforms", Map.of(
                    "MCR",       Map.of("total", mcr.totalPrice,       "youKeep", mcr.totalPrice,       "deposit", mcr.depositRequired),
                    "TURO",      Map.of("total", turo.totalPrice,      "youKeep", mcr.totalPrice,       "deposit", turo.depositRequired),
                    "OUTDOORSY", Map.of("total", outdoorsy.totalPrice, "youKeep", mcr.totalPrice,       "deposit", outdoorsy.depositRequired),
                    "WHEELBASE", Map.of("total", wheelbase.totalPrice, "youKeep", mcr.totalPrice,       "deposit", wheelbase.depositRequired)
                ),
                "savingsVsDaily", mcr.savingsVsDaily > 0
                    ? "Customer saves $" + mcr.savingsVsDaily + " vs daily rate" : null
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Get all base rates — used by admin dashboard pricing table.
     */
    @GetMapping("/rates")
    public ResponseEntity<?> rates() {
        return ResponseEntity.ok(Map.of(
            "daily", Map.of(
                "ECONOMY",   55,  "MIDSIZE",  65, "SUV",      85,
                "LARGE_SUV", 110, "LUXURY",   125, "MINIVAN", 80, "TRUCK", 75
            ),
            "weekly", Map.of(
                "ECONOMY",   330, "MIDSIZE",  399, "SUV",      525,
                "LARGE_SUV", 680, "LUXURY",   749, "MINIVAN", 499, "TRUCK", 459
            ),
            "monthly", Map.of(
                "ECONOMY",   1100, "MIDSIZE", 1299, "SUV",     1750,
                "LARGE_SUV", 2199, "LUXURY",  2499, "MINIVAN", 1649, "TRUCK", 1499
            ),
            "platformMarkups", Map.of(
                "MCR",       "0% — you keep 100%",
                "WHEELBASE", "33% markup (covers 25% Outdoorsy commission)",
                "OUTDOORSY", "33% markup (covers 25% commission)",
                "TURO",      "43% markup (covers 30% commission)"
            ),
            "seasonalEvents", Map.of(
                "Spring Break",         "+25%",
                "Memorial Day Weekend", "+30%",
                "Independence Day",     "+30%",
                "Summer Peak",          "+15%",
                "State Fair of Texas",  "+20%",
                "Thanksgiving Week",    "+35%",
                "Christmas/NYE",        "+40%",
                "January/February",     "-10%"
            )
        ));
    }
}
