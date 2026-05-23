package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.TuroSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Receives inbound parsed emails from SendGrid Inbound Parse.
 * SendGrid POSTs multipart/form-data with email fields.
 *
 * Setup:
 *  1. SendGrid → Settings → Inbound Parse → Add Host & URL
 *     Hostname: parse.drivemcr.com
 *     URL: https://drivemcr.com/api/webhooks/turo-email
 *
 *  2. Gmail → Settings → Filters → Forward emails FROM turo.com
 *     to turo-sync@parse.drivemcr.com
 */
@RestController
@RequestMapping("/api/webhooks")
public class TuroWebhookController {

    private final TuroSyncService turoSyncService;

    public TuroWebhookController(TuroSyncService turoSyncService) {
        this.turoSyncService = turoSyncService;
    }

    /**
     * POST /api/webhooks/turo-email
     * Receives forwarded Turo booking confirmation emails via SendGrid Inbound Parse.
     * SendGrid sends multipart form data with these fields:
     *   - subject: email subject line
     *   - text:    plain text body
     *   - html:    HTML body
     *   - from:    sender email
     *   - to:      recipient email
     */
    @PostMapping("/turo-email")
    public ResponseEntity<?> receiveTuroEmail(
            @RequestParam(value = "subject", defaultValue = "") String subject,
            @RequestParam(value = "text",    defaultValue = "") String text,
            @RequestParam(value = "html",    defaultValue = "") String html,
            @RequestParam(value = "from",    defaultValue = "") String from,
            @RequestParam(value = "to",      defaultValue = "") String to) {

        System.out.println("TuroWebhook received — subject: " + subject + " | from: " + from);
        // Log full body so we can capture verification URLs and debug email parsing
        System.out.println("TuroWebhook body: " + (text.isBlank() ? stripHtml(html) : text));

        // Only process emails that look like Turo trip notifications
        if (!isTuroEmail(subject, from, text)) {
            System.out.println("TuroWebhook: not a Turo trip email, skipping");
            return ResponseEntity.ok(Map.of("status", "skipped", "reason", "not a turo trip email"));
        }

        try {
            // Use plain text body preferably, fall back to HTML
            String body = text.isBlank() ? stripHtml(html) : text;
            TuroSyncService.TuroTripInfo trip = turoSyncService.parseEmail(subject, body);

            if (trip == null) {
                System.out.println("TuroWebhook: could not parse trip info from email");
                return ResponseEntity.ok(Map.of("status", "skipped", "reason", "could not parse trip dates or vehicle"));
            }

            System.out.println("TuroWebhook parsed trip: " + trip);
            String result = turoSyncService.blockDates(trip);
            return ResponseEntity.ok(Map.of("status", "ok", "result", result, "trip", trip.toString()));

        } catch (Exception e) {
            System.err.println("TuroWebhook error: " + e.getMessage());
            // Return 200 so SendGrid doesn't retry
            return ResponseEntity.ok(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    /**
     * GET /api/webhooks/turo-email — health check
     */
    @GetMapping("/turo-email")
    public ResponseEntity<?> healthCheck() {
        return ResponseEntity.ok(Map.of("status", "turo webhook active"));
    }

    private boolean isTuroEmail(String subject, String from, String body) {
        String subjectLower = subject.toLowerCase();
        String fromLower    = from.toLowerCase();
        String bodyLower    = body.toLowerCase();

        // Check sender
        boolean fromTuro = fromLower.contains("turo.com") || fromLower.contains("turo@");

        // Check subject for trip-related keywords
        boolean tripSubject = subjectLower.contains("trip") ||
                              subjectLower.contains("booking") ||
                              subjectLower.contains("reservation") ||
                              subjectLower.contains("confirmed") ||
                              subjectLower.contains("request");

        // Check body for turo keywords
        boolean turoBody = bodyLower.contains("turo") ||
                           bodyLower.contains("pick up") ||
                           bodyLower.contains("drop off") ||
                           bodyLower.contains("pickup") ||
                           bodyLower.contains("dropoff");

        return (fromTuro || turoBody) && (tripSubject || turoBody);
    }

    private String stripHtml(String html) {
        if (html == null) return "";
        return html.replaceAll("<[^>]+>", " ")
                   .replaceAll("&nbsp;", " ")
                   .replaceAll("&amp;", "&")
                   .replaceAll("\\s+", " ")
                   .trim();
    }
}
