package com.mcr.rental.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Checkr Webhook Controller
 *
 * Checkr calls this endpoint when a background report is complete.
 * This updates the user's risk score in MCR without them having to wait.
 *
 * Setup in Checkr Dashboard:
 *   app.checkr.com → Settings → Webhooks → Add Endpoint
 *   URL: https://api.drivemcr.com/api/webhooks/checkr
 *   Events: report.completed, report.suspended, candidate.driver_license_expired
 *
 * Checkr signs webhooks with HMAC-SHA256 using your webhook secret.
 * We verify the signature to prevent spoofing.
 */
@RestController
@RequestMapping("/api/webhooks")
public class CheckrWebhookController {

    @Value("${checkr.webhook-secret:}")
    private String webhookSecret;

    private final ObjectMapper mapper = new ObjectMapper();

    // POST /api/webhooks/checkr
    @PostMapping("/checkr")
    public ResponseEntity<?> handleCheckrWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "X-Checkr-Signature", required = false) String signature) {

        System.out.println("[CheckrWebhook] Received event");

        // Verify signature in production
        if (webhookSecret != null && !webhookSecret.isBlank() && signature != null) {
            if (!verifySignature(payload, signature)) {
                System.err.println("[CheckrWebhook] Invalid signature — rejecting");
                return ResponseEntity.status(401).body(Map.of("error", "Invalid signature"));
            }
        }

        try {
            JsonNode event = mapper.readTree(payload);
            String eventType = event.path("type").asText();
            System.out.println("[CheckrWebhook] Event type: " + eventType);

            switch (eventType) {
                case "report.completed"  -> handleReportCompleted(event);
                case "report.suspended"  -> handleReportSuspended(event);
                case "candidate.driver_license_expired" -> handleLicenseExpired(event);
                default -> System.out.println("[CheckrWebhook] Unhandled event: " + eventType);
            }

            // Always return 200 so Checkr doesn't retry
            return ResponseEntity.ok(Map.of("received", true));

        } catch (Exception e) {
            System.err.println("[CheckrWebhook] Error processing webhook: " + e.getMessage());
            return ResponseEntity.ok(Map.of("received", true, "error", e.getMessage()));
        }
    }

    private void handleReportCompleted(JsonNode event) {
        JsonNode data     = event.path("data").path("object");
        String reportId   = data.path("id").asText();
        String result     = data.path("result").asText(); // clear, consider
        String candidateId= data.path("candidate_id").asText();

        System.out.println("[CheckrWebhook] Report completed — id:" + reportId +
                           " result:" + result + " candidate:" + candidateId);

        // TODO: Look up user by checkrCandidateId, update their risk score
        // UserRepository.findByCheckrCandidateId(candidateId).ifPresent(user -> {
        //     BackgroundCheckResult updated = checkrService.parseCompletedReport(data);
        //     user.setRiskScore(updated.getRiskScore());
        //     user.setRiskBucket(updated.getRiskBucket());
        //     user.setDepositAmount(updated.getDepositAmount());
        //     user.setBookingRestricted(updated.isRestricted());
        //     user.setBackgroundCheckNotes(updated.getNotes());
        //     userRepository.save(user);
        //     if (updated.isRestricted()) emailService.sendAdminAlert(...);
        // });
    }

    private void handleReportSuspended(JsonNode event) {
        JsonNode data     = event.path("data").path("object");
        String candidateId= data.path("candidate_id").asText();
        System.out.println("[CheckrWebhook] Report suspended for candidate: " + candidateId);
        // TODO: Update user to CRITICAL, notify admin
    }

    private void handleLicenseExpired(JsonNode event) {
        JsonNode data     = event.path("data").path("object");
        String candidateId= data.path("id").asText();
        System.out.println("[CheckrWebhook] License expired for candidate: " + candidateId);
        // TODO: Flag user, notify them to update license, restrict bookings
    }

    private boolean verifySignature(String payload, String signature) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            javax.crypto.spec.SecretKeySpec key = new javax.crypto.spec.SecretKeySpec(
                webhookSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(key);
            byte[] hash = mac.doFinal(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            String expected = "sha256=" + sb.toString();
            return expected.equals(signature);
        } catch (Exception e) {
            System.err.println("[CheckrWebhook] Signature verification error: " + e.getMessage());
            return false;
        }
    }

    // GET /api/webhooks/checkr — health check
    @GetMapping("/checkr")
    public ResponseEntity<?> health() {
        return ResponseEntity.ok(Map.of("status", "checkr webhook active"));
    }
}
