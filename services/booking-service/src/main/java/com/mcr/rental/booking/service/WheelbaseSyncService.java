package com.mcr.rental.booking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * WheelbaseSyncService
 *
 * Polls Outdoorsy iCal feeds (one per vehicle) and blocks dates in MCR
 * whenever a new Wheelbase/Outdoorsy booking is detected.
 *
 * iCal URL format:
 *   https://api.outdoorsy.com/v0/ics-export.ics?rental_id=XXXXX&t=TOKEN
 *
 * How to get your iCal URLs:
 *   Wheelbase Dashboard → Vehicles → Select vehicle → Calendar tab → Copy URL
 *   OR
 *   Outdoorsy Dashboard → Listings → Select listing → Calendar → Export/iCal
 *
 * Setup in application.properties:
 *   wheelbase.ical.feeds=VEHICLE_ID_1:ICAL_URL_1,VEHICLE_ID_2:ICAL_URL_2
 *
 * Example:
 *   wheelbase.ical.feeds=vehicle-mongo-id-1:https://api.outdoorsy.com/v0/ics-export.ics?rental_id=520603&t=TOKEN,vehicle-mongo-id-2:https://api.outdoorsy.com/v0/ics-export.ics?rental_id=520601&t=TOKEN
 */
@Service
public class WheelbaseSyncService {

    @Value("${wheelbase.ical.feeds:}")
    private String icalFeedsConfig;

    @Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}")
    private String vehicleServiceUrl;

    @Value("${wheelbase.sync.admin-id:wheelbase-sync}")
    private String syncAdminId;

    private final WebClient webClient;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    // Track already-processed booking UIDs to avoid duplicate blocks
    private final Set<String> processedUids = new HashSet<>();

    public WheelbaseSyncService(
            @Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}") String url) {
        this.vehicleServiceUrl = url;
        this.webClient = WebClient.builder().baseUrl(url).build();
    }

    // ── Data class ────────────────────────────────────────────────────────────
    public static class OutdoorsyBooking {
        public String    uid;
        public String    summary;       // booking title from iCal
        public LocalDate startDate;
        public LocalDate endDate;
        public String    status;        // CONFIRMED, TENTATIVE, CANCELLED
        public String    vehicleId;     // MCR vehicle ID
        public String    rentalId;      // Outdoorsy rental_id

        @Override
        public String toString() {
            return "OutdoorsyBooking{uid=" + uid + ", summary=" + summary +
                   ", start=" + startDate + ", end=" + endDate +
                   ", status=" + status + ", vehicleId=" + vehicleId + "}";
        }
    }

    // ── Parse config string into map ──────────────────────────────────────────
    public Map<String, String> parseFeeds() {
        Map<String, String> feeds = new LinkedHashMap<>();
        if (icalFeedsConfig == null || icalFeedsConfig.isBlank()) return feeds;

        // Format: vehicleId1:url1,vehicleId2:url2
        // URLs contain & so we split on comma only before http
        String[] parts = icalFeedsConfig.split(",(?=\\S+:https?://)");
        for (String part : parts) {
            int colonIdx = part.indexOf(":");
            if (colonIdx > 0) {
                String vehicleId = part.substring(0, colonIdx).trim();
                String url       = part.substring(colonIdx + 1).trim();
                feeds.put(vehicleId, url);
            }
        }
        return feeds;
    }

    // ── Main sync method — called by scheduler ────────────────────────────────
    public SyncResult syncAll() {
        Map<String, String> feeds = parseFeeds();
        if (feeds.isEmpty()) {
            System.out.println("[WheelbaseSync] No iCal feeds configured. Add wheelbase.ical.feeds to application.properties");
            return new SyncResult(0, 0, 0, List.of("No feeds configured"));
        }

        int total = 0, blocked = 0, skipped = 0;
        List<String> errors = new ArrayList<>();

        for (Map.Entry<String, String> entry : feeds.entrySet()) {
            String vehicleId = entry.getKey();
            String icalUrl   = entry.getValue();

            try {
                System.out.println("[WheelbaseSync] Syncing vehicle " + vehicleId + " from " + icalUrl.substring(0, Math.min(80, icalUrl.length())) + "...");
                String icalContent = fetchIcal(icalUrl);
                List<OutdoorsyBooking> bookings = parseIcal(icalContent, vehicleId);

                for (OutdoorsyBooking booking : bookings) {
                    total++;
                    if ("CANCELLED".equals(booking.status)) {
                        System.out.println("[WheelbaseSync] Skipping cancelled booking: " + booking.uid);
                        skipped++;
                        continue;
                    }
                    if (processedUids.contains(booking.uid)) {
                        skipped++;
                        continue;
                    }
                    if (booking.startDate == null || booking.endDate == null) {
                        skipped++;
                        continue;
                    }

                    blockDates(booking);
                    processedUids.add(booking.uid);
                    blocked++;
                    System.out.println("[WheelbaseSync] Blocked: " + booking);
                }
            } catch (Exception e) {
                String msg = "Error syncing vehicle " + vehicleId + ": " + e.getMessage();
                System.err.println("[WheelbaseSync] " + msg);
                errors.add(msg);
            }
        }

        System.out.println("[WheelbaseSync] Sync complete — total:" + total + " blocked:" + blocked + " skipped:" + skipped);
        return new SyncResult(total, blocked, skipped, errors);
    }

    // ── Fetch iCal content ────────────────────────────────────────────────────
    private String fetchIcal(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Accept", "text/calendar")
            .GET()
            .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("iCal fetch returned " + response.statusCode());
        }
        return response.body();
    }

    // ── Parse iCal content ────────────────────────────────────────────────────
    public List<OutdoorsyBooking> parseIcal(String icalContent, String vehicleId) {
        List<OutdoorsyBooking> bookings = new ArrayList<>();
        if (icalContent == null || icalContent.isBlank()) return bookings;

        // Split into VEVENT blocks
        String[] events = icalContent.split("BEGIN:VEVENT");
        for (int i = 1; i < events.length; i++) {
            String event = events[i];
            OutdoorsyBooking booking = parseEvent(event, vehicleId);
            if (booking != null) bookings.add(booking);
        }
        return bookings;
    }

    private OutdoorsyBooking parseEvent(String event, String vehicleId) {
        OutdoorsyBooking b = new OutdoorsyBooking();
        b.vehicleId = vehicleId;

        // UID
        b.uid = extractField(event, "UID");

        // Summary (booking title)
        b.summary = extractField(event, "SUMMARY");

        // Status — CONFIRMED, TENTATIVE, CANCELLED
        String status = extractField(event, "STATUS");
        b.status = status != null ? status.toUpperCase() : "CONFIRMED";

        // DTSTART — can be DATE (20260603) or DATE-TIME (20260603T100000Z)
        String dtStart = extractField(event, "DTSTART");
        if (dtStart == null) dtStart = extractField(event, "DTSTART;VALUE=DATE");
        if (dtStart == null) dtStart = extractFieldPattern(event, "DTSTART[^:]*:([\\d]+)");
        b.startDate = parseIcalDate(dtStart);

        // DTEND
        String dtEnd = extractField(event, "DTEND");
        if (dtEnd == null) dtEnd = extractField(event, "DTEND;VALUE=DATE");
        if (dtEnd == null) dtEnd = extractFieldPattern(event, "DTEND[^:]*:([\\d]+)");
        b.endDate = parseIcalDate(dtEnd);

        // If end is same as start or null, assume 1-day booking
        if (b.endDate == null && b.startDate != null) {
            b.endDate = b.startDate.plusDays(1);
        }

        if (b.startDate == null) return null;
        if (b.uid == null) b.uid = "outdoorsy-" + vehicleId + "-" + b.startDate;

        return b;
    }

    private String extractField(String event, String field) {
        Pattern p = Pattern.compile("^" + field + ":(.+)$", Pattern.MULTILINE);
        Matcher m = p.matcher(event);
        if (m.find()) return m.group(1).trim().replaceAll("\\r", "");
        return null;
    }

    private String extractFieldPattern(String event, String pattern) {
        Pattern p = Pattern.compile(pattern, Pattern.MULTILINE);
        Matcher m = p.matcher(event);
        if (m.find()) return m.group(1).trim();
        return null;
    }

    private LocalDate parseIcalDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;
        dateStr = dateStr.replaceAll("[TZ].*", "").trim(); // strip time part

        try {
            if (dateStr.length() == 8) {
                // YYYYMMDD format
                return LocalDate.parse(dateStr, DateTimeFormatter.BASIC_ISO_DATE);
            } else if (dateStr.contains("-")) {
                return LocalDate.parse(dateStr);
            }
        } catch (Exception e) {
            System.err.println("[WheelbaseSync] Could not parse date: " + dateStr);
        }
        return null;
    }

    // ── Block dates in MCR vehicle service ────────────────────────────────────
    private void blockDates(OutdoorsyBooking booking) {
        try {
            String startIso = booking.startDate.atStartOfDay()
                .atZone(java.time.ZoneId.of("America/Chicago")).toInstant().toString();
            String endIso   = booking.endDate.atStartOfDay()
                .atZone(java.time.ZoneId.of("America/Chicago")).toInstant().toString();

            String reason = "OUTDOORSY_WHEELBASE"
                + (booking.uid != null ? "_" + booking.uid.replaceAll("[^a-zA-Z0-9_-]", "") : "");

            Map<String, String> body = new HashMap<>();
            body.put("startDate", startIso);
            body.put("endDate",   endIso);
            body.put("reason",    reason);

            webClient.post()
                .uri("/api/vehicles/" + booking.vehicleId + "/blocked-dates")
                .header("X-User-Id",   syncAdminId)
                .header("X-User-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        } catch (Exception e) {
            System.err.println("[WheelbaseSync] blockDates failed for " + booking.uid + ": " + e.getMessage());
            throw e;
        }
    }

    // ── Result class ──────────────────────────────────────────────────────────
    public static class SyncResult {
        public final int          total;
        public final int          blocked;
        public final int          skipped;
        public final List<String> errors;

        public SyncResult(int total, int blocked, int skipped, List<String> errors) {
            this.total   = total;
            this.blocked = blocked;
            this.skipped = skipped;
            this.errors  = errors;
        }
    }
}
