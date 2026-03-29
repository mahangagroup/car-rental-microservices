package com.mcr.rental.auth.service;

import org.springframework.stereotype.Service;

/**
 * Mock background check service.
 * Replace the body of checkApplicant() with a real HTTP call to
 * Intellicheck / Checkr / Sterling once you have API credentials.
 *
 * Risk score scale:
 *   1-2  → LOW      → $100 deposit  → auto-approved
 *   3-4  → MEDIUM   → $200 deposit  → auto-approved
 *   5    → HIGH     → $300 deposit  → auto-approved
 *   6    → CRITICAL → blocked       → requires admin review
 *
 * Factors (mock logic — replace with real API response parsing):
 *   - Criminal history found        → score = 6 (immediate critical)
 *   - DUI / serious driving offense → +3
 *   - Minor driving offenses        → +1
 *   - No driving record found       → +1
 *   - Age under 25                  → +1
 */
@Service
public class BackgroundCheckService {

    public BackgroundCheckResult checkApplicant(BackgroundCheckRequest request) {
        // ---------------------------------------------------------------
        // MOCK IMPLEMENTATION
        // In production, replace this block with an HTTP call to your
        // chosen provider, e.g.:
        //   POST https://api.intellicheck.com/v1/background-check
        //   Authorization: Bearer <API_KEY>
        //   Body: { name, dateOfBirth, licenseNumber, ... }
        // ---------------------------------------------------------------

        int score = simulateScore(request);
        String bucket = bucketForScore(score);
        double depositAmount = depositForBucket(bucket);
        boolean restricted = score >= 6;
        String notes = notesForScore(score);

        return new BackgroundCheckResult(score, bucket, depositAmount, restricted, notes);
    }

    // ------------------------------------------------------------------
    // Mock scoring logic — simulates real API response parsing
    // ------------------------------------------------------------------

    private int simulateScore(BackgroundCheckRequest req) {
        int score = 1; // base score

        // Criminal history → immediate critical
        if (req.isHasCriminalHistory()) {
            return 6;
        }

        // Driving history factors
        if (req.isHasDUI()) {
            score += 3;
        } else if (req.isHasMinorOffenses()) {
            score += 1;
        }

        if (!req.isHasDrivingRecord()) {
            score += 1;
        }

        // Age factor
        if (req.getAge() > 0 && req.getAge() < 25) {
            score += 1;
        }

        return Math.min(score, 6);
    }

    private String bucketForScore(int score) {
        if (score <= 2) return "LOW";
        if (score <= 4) return "MEDIUM";
        if (score == 5) return "HIGH";
        return "CRITICAL";
    }

    private double depositForBucket(String bucket) {
        switch (bucket) {
            case "LOW":      return 100.0;
            case "MEDIUM":   return 200.0;
            case "HIGH":     return 300.0;
            case "CRITICAL": return 0.0; // blocked — no deposit set until reviewed
            default:         return 200.0;
        }
    }

    private String notesForScore(int score) {
        if (score >= 6) return "Criminal history detected. Account requires admin review before bookings are permitted.";
        if (score == 5) return "Driving history flagged. High deposit required.";
        if (score >= 3) return "Minor risk factors detected. Standard elevated deposit applies.";
        return "No significant risk factors found.";
    }
}