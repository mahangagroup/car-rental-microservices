package com.mcr.rental.auth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Checkr MVR (Motor Vehicle Record) Integration
 *
 * Flow:
 *   Step 1 — Create candidate   → POST /v1/candidates
 *   Step 2 — Order MVR report   → POST /v1/reports  (package: driver_standard)
 *   Step 3 — Poll report status → GET  /v1/reports/{id}
 *   Step 4 — Parse result       → map to MCR risk score
 *
 * Async webhook (Step 3 alternative):
 *   Checkr POSTs to /api/webhooks/checkr when report is complete.
 *   For registration flow we poll synchronously with retries (usually <10 sec).
 *
 * Checkr MVR Packages:
 *   driver_standard  — MVR check, ~$15, covers DUI, suspensions, violations
 *   driver_pro       — MVR + criminal, ~$45
 *
 * Risk score mapping (same scale as existing MCR scoring):
 *   1-2  → LOW      → $100 deposit → auto-approved
 *   3-4  → MEDIUM   → $200 deposit → auto-approved
 *   5    → HIGH     → $300 deposit → auto-approved
 *   6    → CRITICAL → blocked      → admin review
 *
 * Setup:
 *   CHECKR_API_KEY=your_checkr_api_key  (Railway env var)
 *   CHECKR_PACKAGE=driver_standard      (Railway env var)
 *   CHECKR_SANDBOX=true                 (set false in production)
 *
 * Get API key: app.checkr.com → Settings → API Keys
 */
@Service
public class BackgroundCheckService {

    @Value("${checkr.api-key:}")
    private String apiKey;

    @Value("${checkr.package:driver_standard}")
    private String checkrPackage;

    @Value("${checkr.sandbox:true}")
    private boolean sandbox;

    @Value("${checkr.enabled:false}")
    private boolean enabled;

    private static final String PROD_URL    = "https://api.checkr.com";
    private static final String SANDBOX_URL = "https://api.checkr-staging.com";

    private final HttpClient   httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper     = new ObjectMapper();

    // ── Main entry point ──────────────────────────────────────────────────────
    public BackgroundCheckResult checkApplicant(BackgroundCheckRequest request) {

        // Fall back to mock if Checkr not configured
        if (!enabled || apiKey == null || apiKey.isBlank()) {
            System.out.println("[Checkr] Not configured — using mock scoring");
            return mockResult(request);
        }

        try {
            System.out.println("[Checkr] Running MVR check for: " + request.getFullName());

            // Step 1 — Create candidate
            String candidateId = createCandidate(request);
            System.out.println("[Checkr] Candidate created: " + candidateId);

            // Step 2 — Order MVR report
            String reportId = createReport(candidateId, request);
            System.out.println("[Checkr] Report ordered: " + reportId);

            // Step 3 — Poll for result (up to 30 seconds)
            JsonNode report = pollForResult(reportId);
            System.out.println("[Checkr] Report status: " + report.path("status").asText());

            // Step 4 — Parse and score
            return parseReport(report, request);

        } catch (Exception e) {
            System.err.println("[Checkr] Error: " + e.getMessage() + " — falling back to mock");
            return mockResult(request);
        }
    }

    // ── Step 1: Create candidate ──────────────────────────────────────────────
    private String createCandidate(BackgroundCheckRequest req) throws Exception {
        Map<String, Object> body = new HashMap<>();

        // Split full name
        String[] parts = req.getFullName().trim().split("\\s+", 2);
        body.put("first_name", parts[0]);
        body.put("last_name",  parts.length > 1 ? parts[1] : "");

        if (req.getDateOfBirth() != null && !req.getDateOfBirth().isBlank())
            body.put("dob", req.getDateOfBirth()); // YYYY-MM-DD

        if (req.getDriverLicenseNumber() != null && !req.getDriverLicenseNumber().isBlank())
            body.put("driver_license_number", req.getDriverLicenseNumber());

        if (req.getDriverLicenseState() != null && !req.getDriverLicenseState().isBlank())
            body.put("driver_license_state", req.getDriverLicenseState());

        if (req.getEmail() != null && !req.getEmail().isBlank())
            body.put("email", req.getEmail());

        if (req.getPhone() != null && !req.getPhone().isBlank())
            body.put("phone", req.getPhone());

        JsonNode response = post("/v1/candidates", body);

        if (response.has("error"))
            throw new RuntimeException("Candidate creation failed: " + response.path("error").asText());

        return response.path("id").asText();
    }

    // ── Step 2: Create MVR report ─────────────────────────────────────────────
    private String createReport(String candidateId, BackgroundCheckRequest req) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("candidate_id", candidateId);
        body.put("package",      checkrPackage); // driver_standard

        // Node (state) — required for MVR
        if (req.getDriverLicenseState() != null && !req.getDriverLicenseState().isBlank())
            body.put("node", "driver_standard_" + req.getDriverLicenseState().toLowerCase());

        JsonNode response = post("/v1/reports", body);

        if (response.has("error"))
            throw new RuntimeException("Report creation failed: " + response.path("error").asText());

        return response.path("id").asText();
    }

    // ── Step 3: Poll for result ───────────────────────────────────────────────
    private JsonNode pollForResult(String reportId) throws Exception {
        int maxAttempts = 10;
        int waitMs      = 3000; // 3 seconds between polls

        for (int i = 0; i < maxAttempts; i++) {
            JsonNode report = get("/v1/reports/" + reportId);
            String status   = report.path("status").asText();

            System.out.println("[Checkr] Poll " + (i+1) + "/" + maxAttempts + " — status: " + status);

            if ("complete".equals(status) || "dispute".equals(status)) return report;
            if ("suspended".equals(status)) return report;

            Thread.sleep(waitMs);
        }

        // Return last known state even if still pending
        return get("/v1/reports/" + reportId);
    }

    // ── Step 4: Parse Checkr report → MCR risk score ──────────────────────────
    private BackgroundCheckResult parseReport(JsonNode report, BackgroundCheckRequest req) {
        String status = report.path("status").asText();
        String result = report.path("result").asText(); // clear, consider, suspended

        int    score  = 1;
        String notes  = "";

        if ("suspended".equals(status)) {
            // License is suspended — automatic critical
            score = 6;
            notes = "Driver license is currently suspended. Booking not permitted.";
            return buildResult(score, notes);
        }

        if ("pending".equals(status)) {
            // Report still running — use conservative medium score, update via webhook
            score = 3;
            notes = "MVR check in progress. Deposit set conservatively pending results.";
            return buildResult(score, notes);
        }

        // Parse MVR violations from report
        JsonNode mvrReport = report.path("motor_vehicle_report");
        if (!mvrReport.isMissingNode()) {
            // License status
            String licenseStatus = mvrReport.path("license_status").asText();
            if ("suspended".equalsIgnoreCase(licenseStatus) ||
                "revoked".equalsIgnoreCase(licenseStatus) ||
                "cancelled".equalsIgnoreCase(licenseStatus)) {
                score = 6;
                notes = "License status: " + licenseStatus + ". Booking not permitted.";
                return buildResult(score, notes);
            }

            // Count violations
            JsonNode violations = mvrReport.path("violations");
            int dui     = 0;
            int serious = 0;
            int minor   = 0;

            if (violations.isArray()) {
                for (JsonNode v : violations) {
                    String type        = v.path("type").asText("").toLowerCase();
                    String description = v.path("description").asText("").toLowerCase();
                    String combined    = type + " " + description;

                    if (combined.contains("dui") || combined.contains("dwi") ||
                        combined.contains("impaired") || combined.contains("intoxicated")) {
                        dui++;
                    } else if (combined.contains("reckless") || combined.contains("hit and run") ||
                               combined.contains("fleeing") || combined.contains("manslaughter")) {
                        serious++;
                    } else {
                        minor++;
                    }
                }
            }

            System.out.println("[Checkr] Violations — DUI: " + dui + " Serious: " + serious + " Minor: " + minor);

            // Score based on violations
            if (dui > 0) {
                score = 6;
                notes = dui + " DUI/DWI conviction(s) found. Booking not permitted without admin review.";
                return buildResult(score, notes);
            }

            if (serious > 0) {
                score = 5;
                notes = serious + " serious driving violation(s) found. High deposit required.";
            } else if (minor >= 3) {
                score = 4;
                notes = minor + " minor violations found. Elevated deposit required.";
            } else if (minor > 0) {
                score = 3;
                notes = minor + " minor violation(s) on record. Standard elevated deposit applies.";
            } else if ("consider".equals(result)) {
                score = 3;
                notes = "MVR returned 'consider' — manual review recommended.";
            } else {
                score = 1;
                notes = "Clean driving record. No significant violations found.";
            }
        } else {
            // No MVR data in response — use result field
            if ("consider".equals(result)) {
                score = 4;
                notes = "Background check returned 'consider' status. Review recommended.";
            } else if ("clear".equals(result)) {
                score = 1;
                notes = "Background check clear. No issues found.";
            } else {
                score = 3;
                notes = "MVR check status: " + status + "/" + result + ". Conservative deposit applied.";
            }
        }

        // Age factor
        if (req.getAge() > 0 && req.getAge() < 25) {
            score = Math.min(score + 1, 6);
            notes += " Under 25 age factor applied.";
        }

        return buildResult(score, notes);
    }

    // ── HTTP helpers ──────────────────────────────────────────────────────────
    private JsonNode post(String path, Map<String, Object> body) throws Exception {
        String json    = mapper.writeValueAsString(body);
        String authStr = Base64.getEncoder()
            .encodeToString((apiKey + ":").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl() + path))
            .header("Authorization",  "Basic " + authStr)
            .header("Content-Type",   "application/json")
            .header("X-API-Version",  "v1")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();

        HttpResponse<String> response = httpClient.send(request,
            HttpResponse.BodyHandlers.ofString());

        System.out.println("[Checkr] POST " + path + " → " + response.statusCode());
        return mapper.readTree(response.body());
    }

    private JsonNode get(String path) throws Exception {
        String authStr = Base64.getEncoder()
            .encodeToString((apiKey + ":").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl() + path))
            .header("Authorization", "Basic " + authStr)
            .header("X-API-Version", "v1")
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(request,
            HttpResponse.BodyHandlers.ofString());

        return mapper.readTree(response.body());
    }

    private String baseUrl() {
        return sandbox ? SANDBOX_URL : PROD_URL;
    }

    // ── Helper ────────────────────────────────────────────────────────────────
    private BackgroundCheckResult buildResult(int score, String notes) {
        String bucket  = bucketForScore(score);
        double deposit = depositForBucket(bucket);
        boolean restricted = score >= 6;
        return new BackgroundCheckResult(score, bucket, deposit, restricted, notes);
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
            case "CRITICAL": return 0.0;
            default:         return 200.0;
        }
    }

    // ── Mock fallback (when Checkr not configured) ────────────────────────────
    private BackgroundCheckResult mockResult(BackgroundCheckRequest req) {
        int score = 1;
        if (req.isHasCriminalHistory()) return buildResult(6,
            "Criminal history detected. Admin review required.");
        if (req.isHasDUI()) score = Math.min(score + 3, 6);
        else if (req.isHasMinorOffenses()) score += 1;
        if (!req.isHasDrivingRecord()) score += 1;
        if (req.getAge() > 0 && req.getAge() < 25) score = Math.min(score + 1, 6);

        String notes = score >= 6 ? "Critical risk flags detected." :
                       score == 5 ? "Driving history flagged. High deposit required." :
                       score >= 3 ? "Minor risk factors. Elevated deposit applies." :
                       "No significant risk factors found.";
        return buildResult(score, notes);
    }
}
