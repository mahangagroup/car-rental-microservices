package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.TripCitySyncService;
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
 *     URL: https://drivemcr.com/api/webhooks/tripcity-email
 *
 *  2. Gmail → Settings → Filters → Forward emails FROM tripcity.com
 *     to tripcity-sync@parse.drivemcr.com
 */
@RestController
@RequestMapping("/api/webhooks")
public class TripCityWebhookController {

    private final TripCitySyncService tripcitySyncService;
    private final com.mcr.rental.booking.service.TripCityTrackerService tripCityTracker;

    public TripCityWebhookController(TripCitySyncService tripcitySyncService,
                                     com.mcr.rental.booking.service.TripCityTrackerService tripCityTracker) {
        this.tripcitySyncService = tripcitySyncService;
        this.tripCityTracker = tripCityTracker;
    }

    /**
     * POST /api/webhooks/tripcity-email
     * Receives forwarded TripCity booking confirmation emails via SendGrid Inbound Parse.
     * SendGrid sends multipart form data with these fields:
     *   - subject: email subject line
     *   - text:    plain text body
     *   - html:    HTML body
     *   - from:    sender email
     *   - to:      recipient email
     */
    @PostMapping("/tripcity-email")
    public ResponseEntity<?> receiveTripCityEmail(
            @RequestParam(value = "subject", defaultValue = "") String subject,
            @RequestParam(value = "text",    defaultValue = "") String text,
            @RequestParam(value = "html",    defaultValue = "") String html,
            @RequestParam(value = "from",    defaultValue = "") String from,
            @RequestParam(value = "to",      defaultValue = "") String to) {

        System.out.println("TripCityWebhook received — subject: " + subject + " | from: " + from);

        // Only process emails that look like TripCity trip notifications
        if (!isTripCityEmail(subject, from, text)) {
            System.out.println("TripCityWebhook: not a TripCity trip email, skipping");
            if (subject.toLowerCase().contains("forwarding confirmation")) {
                String conf = text.isBlank() ? stripHtml(html) : text;
                System.out.println("TripCityWebhook FORWARDING CONFIRMATION: " + conf.substring(0, Math.min(800, conf.length())));
            }
            return ResponseEntity.ok(Map.of("status", "skipped", "reason", "not a tripcity trip email"));
        }

        String trackerBody = text.isBlank() ? stripHtml(html) : text;
        Map<String, Object> tracked = tripCityTracker.handleEmail(subject, trackerBody);
        if (tracked != null) return ResponseEntity.ok(tracked);

        try {
            // Use plain text body preferably, fall back to HTML
            String body = text.isBlank() ? stripHtml(html) : text;
            TripCitySyncService.TripCityTripInfo trip = tripcitySyncService.parseEmail(subject, body);

            if (trip == null) {
                System.out.println("TripCityWebhook: could not parse trip info from email");
                return ResponseEntity.ok(Map.of("status", "skipped", "reason", "could not parse trip dates or vehicle"));
            }

            System.out.println("TripCityWebhook parsed trip: " + trip);
            String result = tripcitySyncService.blockDates(trip);
            return ResponseEntity.ok(Map.of("status", "ok", "result", result, "trip", trip.toString()));

        } catch (Exception e) {
            System.err.println("TripCityWebhook error: " + e.getMessage());
            // Return 200 so SendGrid doesn't retry
            return ResponseEntity.ok(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    /**
     * GET /api/webhooks/tripcity-email — health check
     */
    @GetMapping("/tripcity-email")
    public ResponseEntity<?> healthCheck() {
        return ResponseEntity.ok(Map.of("status", "tripcity webhook active"));
    }

    private boolean isTripCityEmail(String subject, String from, String body) {
        String subjectLower = subject.toLowerCase();
        String fromLower    = from.toLowerCase();
        String bodyLower    = body.toLowerCase();

        // Check sender
        boolean fromTripCity = fromLower.contains("tripcity.com") || fromLower.contains("tripcity@");

        // Check subject for trip-related keywords
        boolean tripSubject = subjectLower.contains("trip") ||
                              subjectLower.contains("booking") ||
                              subjectLower.contains("reservation") ||
                              subjectLower.contains("confirmed") ||
                              subjectLower.contains("request");

        // Check body for tripcity keywords
        boolean tripcityBody = bodyLower.contains("tripcity") ||
                           bodyLower.contains("pick up") ||
                           bodyLower.contains("drop off") ||
                           bodyLower.contains("pickup") ||
                           bodyLower.contains("dropoff");

        return (fromTripCity || tripcityBody) && (tripSubject || tripcityBody);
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
