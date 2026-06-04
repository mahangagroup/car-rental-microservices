package com.mcr.rental.pricing;

import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * MCR Car Rental — Dynamic Pricing Service
 *
 * Calculates rental price based on:
 *  1. Vehicle class base rate
 *  2. Rental duration (daily, weekly, monthly discounts)
 *  3. Seasonal multipliers (holidays, events, slow periods)
 *  4. Platform (MCR direct vs Turo vs Outdoorsy markup)
 */
@Service
public class PricingService {

    // ── Base daily rates by vehicle class ─────────────────────────────────────
    private static final Map<String, Double> BASE_DAILY_RATES = Map.of(
        "ECONOMY",   55.0,   // Civic, Corolla, Elantra
        "MIDSIZE",   65.0,   // Camry, Accord, Fusion
        "SUV",       85.0,   // RAV4, CR-V, Equinox
        "LARGE_SUV", 110.0,  // Tahoe, Expedition, Suburban
        "LUXURY",    125.0,  // BMW, Mercedes, Lexus
        "MINIVAN",   80.0,   // Sienna, Odyssey
        "TRUCK",     75.0    // F-150, Silverado
    );

    // ── Weekly flat rates (better than 7x daily) ──────────────────────────────
    private static final Map<String, Double> WEEKLY_RATES = Map.of(
        "ECONOMY",   330.0,
        "MIDSIZE",   399.0,
        "SUV",       525.0,
        "LARGE_SUV", 680.0,
        "LUXURY",    749.0,
        "MINIVAN",   499.0,
        "TRUCK",     459.0
    );

    // ── Monthly rates (weekly × 3.5 with 20% discount) ────────────────────────
    private static final Map<String, Double> MONTHLY_RATES = Map.of(
        "ECONOMY",   1100.0,
        "MIDSIZE",   1299.0,
        "SUV",       1750.0,
        "LARGE_SUV", 2199.0,
        "LUXURY",    2499.0,
        "MINIVAN",   1649.0,
        "TRUCK",     1499.0
    );

    // ── Platform markup multipliers ───────────────────────────────────────────
    // MCR direct = 1.0 (no markup)
    // Outdoorsy  = 1.33 (covers their ~25% commission)
    // Turo       = 1.43 (covers their ~30% commission)
    private static final Map<String, Double> PLATFORM_MULTIPLIERS = Map.of(
        "MCR",       1.00,
        "OUTDOORSY", 1.33,
        "TURO",      1.43,
        "WHEELBASE", 1.33
    );

    // ── Seasonal events for Dallas/DFW ────────────────────────────────────────
    private static final List<SeasonalRate> SEASONAL_RATES = List.of(
        // Peak periods — higher rates
        new SeasonalRate("Spring Break",         "03-08", "03-22", 1.25),
        new SeasonalRate("Memorial Day Weekend",  "05-23", "05-26", 1.30),
        new SeasonalRate("Independence Day",      "07-01", "07-07", 1.30),
        new SeasonalRate("Summer Peak",           "06-15", "08-15", 1.15),
        new SeasonalRate("State Fair of Texas",   "09-26", "10-19", 1.20),
        new SeasonalRate("Thanksgiving Week",     "11-22", "11-30", 1.35),
        new SeasonalRate("Christmas/NYE",         "12-20", "01-02", 1.40),
        new SeasonalRate("Cotton Bowl Weekend",   "12-27", "12-31", 1.25),
        new SeasonalRate("F1 COTA Austin",        "10-17", "10-20", 1.20),

        // Slow periods — lower rates to incentivize bookings
        new SeasonalRate("January Slow",          "01-03", "02-10", 0.90),
        new SeasonalRate("February Slow",         "02-11", "03-07", 0.90),
        new SeasonalRate("Post-Thanksgiving Dip", "12-01", "12-19", 0.95)
    );

    // ── Main pricing method ───────────────────────────────────────────────────

    /**
     * Calculate full rental price quote.
     *
     * @param vehicleClass  ECONOMY, MIDSIZE, SUV, LARGE_SUV, LUXURY, MINIVAN, TRUCK
     * @param startDate     rental start date
     * @param endDate       rental end date (exclusive — pickup date)
     * @param platform      MCR, TURO, OUTDOORSY, WHEELBASE
     * @return PricingQuote with full breakdown
     */
    public PricingQuote calculatePrice(String vehicleClass, LocalDate startDate,
                                        LocalDate endDate, String platform) {

        vehicleClass = vehicleClass.toUpperCase();
        platform     = platform.toUpperCase();

        long days = ChronoUnit.DAYS.between(startDate, endDate);
        if (days <= 0) days = 1;

        double baseDaily   = BASE_DAILY_RATES.getOrDefault(vehicleClass, 65.0);
        double baseWeekly  = WEEKLY_RATES.getOrDefault(vehicleClass, 399.0);
        double baseMonthly = MONTHLY_RATES.getOrDefault(vehicleClass, 1299.0);
        double platformMul = PLATFORM_MULTIPLIERS.getOrDefault(platform, 1.0);

        // ── Duration pricing ─────────────────────────────────────────────────
        double subtotal;
        String durationLabel;
        double savingsVsDaily = 0;

        if (days >= 28) {
            // Monthly rate
            long months    = days / 30;
            long extraDays = days % 30;
            subtotal       = (months * baseMonthly) + (extraDays * baseDaily * 0.85);
            durationLabel  = months + " month" + (months > 1 ? "s" : "")
                             + (extraDays > 0 ? " + " + extraDays + " days" : "");
            savingsVsDaily = (baseDaily * days) - subtotal;

        } else if (days >= 7) {
            // Weekly rate
            long weeks     = days / 7;
            long extraDays = days % 7;
            subtotal       = (weeks * baseWeekly) + (extraDays * baseDaily * 0.90);
            durationLabel  = weeks + " week" + (weeks > 1 ? "s" : "")
                             + (extraDays > 0 ? " + " + extraDays + " days" : "");
            savingsVsDaily = (baseDaily * days) - subtotal;

        } else {
            // Daily rate
            subtotal      = baseDaily * days;
            durationLabel = days + " day" + (days > 1 ? "s" : "");
        }

        // ── Seasonal adjustment ───────────────────────────────────────────────
        double seasonalMul   = getSeasonalMultiplier(startDate, endDate);
        String seasonalLabel = getSeasonalLabel(startDate, endDate);
        subtotal             = subtotal * seasonalMul;

        // ── Platform markup ───────────────────────────────────────────────────
        double platformSubtotal = subtotal * platformMul;

        // ── Taxes and fees ────────────────────────────────────────────────────
        // Texas state tax 6.25% + Dallas county 2% + local = ~8.25%
        double taxRate    = 0.0825;
        double taxAmount  = platformSubtotal * taxRate;
        double totalPrice = platformSubtotal + taxAmount;

        // ── Deposit (20% of total, min $100) ─────────────────────────────────
        double deposit = Math.max(100.0, Math.round(totalPrice * 0.20 * 100.0) / 100.0);

        // ── Round to clean numbers ────────────────────────────────────────────
        platformSubtotal = Math.round(platformSubtotal * 100.0) / 100.0;
        taxAmount        = Math.round(taxAmount        * 100.0) / 100.0;
        totalPrice       = Math.round(totalPrice       * 100.0) / 100.0;
        savingsVsDaily   = Math.round(savingsVsDaily   * 100.0) / 100.0;

        return new PricingQuote(
            vehicleClass, platform, days, durationLabel,
            baseDaily, subtotal, platformSubtotal,
            seasonalMul, seasonalLabel,
            platformMul, taxAmount, totalPrice,
            deposit, savingsVsDaily
        );
    }

    // ── Seasonal multiplier calculation ──────────────────────────────────────
    private double getSeasonalMultiplier(LocalDate start, LocalDate end) {
        int year = start.getYear();
        double highest = 1.0;

        for (SeasonalRate sr : SEASONAL_RATES) {
            LocalDate srStart = parseSeasonDate(sr.startMMDD, year);
            LocalDate srEnd   = parseSeasonDate(sr.endMMDD,   year);

            // Handle year wrap (e.g. Dec 20 - Jan 2)
            if (srEnd.isBefore(srStart)) srEnd = srEnd.plusYears(1);

            // Check overlap
            if (!start.isAfter(srEnd) && !end.isBefore(srStart)) {
                if (sr.multiplier > highest) highest = sr.multiplier;
            }
        }
        return highest;
    }

    private String getSeasonalLabel(LocalDate start, LocalDate end) {
        int year = start.getYear();
        for (SeasonalRate sr : SEASONAL_RATES) {
            LocalDate srStart = parseSeasonDate(sr.startMMDD, year);
            LocalDate srEnd   = parseSeasonDate(sr.endMMDD,   year);
            if (srEnd.isBefore(srStart)) srEnd = srEnd.plusYears(1);
            if (!start.isAfter(srEnd) && !end.isBefore(srStart)) {
                return sr.name;
            }
        }
        return "Standard";
    }

    private LocalDate parseSeasonDate(String mmdd, int year) {
        String[] parts = mmdd.split("-");
        return LocalDate.of(year, Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }

    // ── Inner classes ─────────────────────────────────────────────────────────

    private static class SeasonalRate {
        String name, startMMDD, endMMDD;
        double multiplier;
        SeasonalRate(String n, String s, String e, double m) {
            name=n; startMMDD=s; endMMDD=e; multiplier=m;
        }
    }

    // ── Pricing Quote ─────────────────────────────────────────────────────────
    public static class PricingQuote {
        public final String vehicleClass;
        public final String platform;
        public final long   days;
        public final String durationLabel;
        public final double baseDailyRate;
        public final double subtotal;
        public final double platformSubtotal;
        public final double seasonalMultiplier;
        public final String seasonalLabel;
        public final double platformMultiplier;
        public final double taxAmount;
        public final double totalPrice;
        public final double depositRequired;
        public final double savingsVsDaily;

        public PricingQuote(String vehicleClass, String platform, long days,
                String durationLabel, double baseDailyRate, double subtotal,
                double platformSubtotal, double seasonalMultiplier, String seasonalLabel,
                double platformMultiplier, double taxAmount, double totalPrice,
                double depositRequired, double savingsVsDaily) {
            this.vehicleClass       = vehicleClass;
            this.platform           = platform;
            this.days               = days;
            this.durationLabel      = durationLabel;
            this.baseDailyRate      = baseDailyRate;
            this.subtotal           = subtotal;
            this.platformSubtotal   = platformSubtotal;
            this.seasonalMultiplier = seasonalMultiplier;
            this.seasonalLabel      = seasonalLabel;
            this.platformMultiplier = platformMultiplier;
            this.taxAmount          = taxAmount;
            this.totalPrice         = totalPrice;
            this.depositRequired    = depositRequired;
            this.savingsVsDaily     = savingsVsDaily;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vehicleClass",        vehicleClass);
            m.put("platform",            platform);
            m.put("days",                days);
            m.put("duration",            durationLabel);
            m.put("baseDailyRate",       baseDailyRate);
            m.put("subtotal",            subtotal);
            m.put("seasonalRate",        seasonalLabel);
            m.put("seasonalMultiplier",  seasonalMultiplier);
            m.put("platformMultiplier",  platformMultiplier);
            m.put("subtotalWithMarkup",  platformSubtotal);
            m.put("tax",                 taxAmount);
            m.put("total",               totalPrice);
            m.put("depositRequired",     depositRequired);
            m.put("savingsVsDaily",      savingsVsDaily > 0 ? savingsVsDaily : null);
            return m;
        }
    }
}
