package com.mcr.rental.booking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses Turo booking confirmation emails and blocks dates
 * in the vehicle service via internal API call.
 *
 * Turo email date formats observed:
 *   "May 30, 2026"
 *   "May 30, 2026 at 10:00 AM"
 *   "05/30/2026"
 *   "Thu, May 30"  (with year implied)
 *
 * Vehicle name formats:
 *   "2020 Cadillac XT4"
 *   "Cadillac XT4"
 *   "2024 GMC Yukon Denali"
 */
@Service
public class TuroSyncService {

    @Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}")
    private String vehicleServiceUrl;

    @Value("${turo.sync.admin-id:turo-sync}")
    private String turoSyncAdminId;

    private final WebClient webClient;

    public TuroSyncService(
            @org.springframework.beans.factory.annotation.Value(
                "${vehicle.service.url:http://vehicle-service.railway.internal:80}") String url) {
        this.vehicleServiceUrl = url;
        this.webClient = WebClient.builder().baseUrl(url).build();
    }

    // ── Date formatters ────────────────────────────────────────────────────
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
        DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH),       // May 30, 2026
        DateTimeFormatter.ofPattern("MMM d, yyyy",  Locale.ENGLISH),       // May 30, 2026
        DateTimeFormatter.ofPattern("MMMM dd, yyyy", Locale.ENGLISH),      // May 30, 2026
        DateTimeFormatter.ofPattern("MM/dd/yyyy",   Locale.ENGLISH),       // 05/30/2026
        DateTimeFormatter.ofPattern("M/d/yyyy",     Locale.ENGLISH),       // 5/30/2026
        DateTimeFormatter.ofPattern("yyyy-MM-dd",   Locale.ENGLISH)        // 2026-05-30
    );

    // ── Vehicle name patterns ──────────────────────────────────────────────
    // Matches "2020 Cadillac XT4", "2024 GMC Yukon Denali", "Cadillac XT4"
    private static final Pattern VEHICLE_PATTERN = Pattern.compile(
        "(?:20\\d{2}\\s+)?([A-Z][a-zA-Z]+(?:\\s+[A-Z][a-zA-Z0-9]+){1,4})",
        Pattern.CASE_INSENSITIVE
    );

    // ── Date range patterns ────────────────────────────────────────────────
    // "May 30, 2026 - Jun 2, 2026"
    // "May 30 - Jun 2, 2026"
    // "Pick up: May 30, 2026" / "Drop off: Jun 2, 2026"
    private static final Pattern DATE_RANGE_PATTERN = Pattern.compile(
        "((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:,?\\s*20\\d{2})?)" +
        "\\s*[-–—to]+\\s*" +
        "((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:,?\\s*20\\d{2})?)",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PICKUP_PATTERN = Pattern.compile(
        "(?:pick\\s*[-\\s]?up|pickup|start|from)[:\\s]+([A-Z][a-z]+\\.?\\s+\\d{1,2}(?:,?\\s*20\\d{2})?)",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DROPOFF_PATTERN = Pattern.compile(
        "(?:drop\\s*[-\\s]?off|dropoff|return|end|to)[:\\s]+([A-Z][a-z]+\\.?\\s+\\d{1,2}(?:,?\\s*20\\d{2})?)",
        Pattern.CASE_INSENSITIVE
    );

    // ── TuroTripInfo ───────────────────────────────────────────────────────
    public static class TuroTripInfo {
        public String    vehicleName;
        public LocalDate startDate;
        public LocalDate endDate;
        public String    turoTripId;

        @Override
        public String toString() {
            return "TuroTripInfo{vehicle='" + vehicleName + "', start=" + startDate + ", end=" + endDate + "}";
        }
    }

    // ── Parse email ────────────────────────────────────────────────────────
    public TuroTripInfo parseEmail(String subject, String body) {
        String combined = subject + "\n" + body;
        TuroTripInfo info = new TuroTripInfo();

        // 1. Extract vehicle name
        info.vehicleName = extractVehicleName(combined);

        // 2. Extract date range
        LocalDate[] dates = extractDates(combined);
        if (dates == null || dates[0] == null || dates[1] == null) {
            System.out.println("TuroSync: could not extract dates from email");
            return null;
        }
        info.startDate = dates[0];
        info.endDate   = dates[1];

        // 3. Extract Turo trip ID if present
        Pattern tripIdPattern = Pattern.compile("(?:trip|booking|reservation)\\s*#?\\s*(\\d{6,})", Pattern.CASE_INSENSITIVE);
        Matcher tripIdMatcher = tripIdPattern.matcher(combined);
        if (tripIdMatcher.find()) info.turoTripId = tripIdMatcher.group(1);

        if (info.vehicleName == null) {
            System.out.println("TuroSync: could not extract vehicle name, will try to match all vehicles");
        }

        return info;
    }

    // ── Block dates in vehicle service ─────────────────────────────────────
    public String blockDates(TuroTripInfo trip) {
        try {
            // Get all vehicles
            List<Map> vehicles = webClient.get()
                .uri("/api/vehicles")
                .retrieve()
                .bodyToFlux(Map.class)
                .collectList()
                .block();

            if (vehicles == null || vehicles.isEmpty()) {
                return "No vehicles found in system";
            }

            // Match vehicle by name
            Map matchedVehicle = findMatchingVehicle(vehicles, trip.vehicleName);

            if (matchedVehicle == null) {
                System.out.println("TuroSync: no vehicle matched name: " + trip.vehicleName);
                // If only one vehicle, use that
                if (vehicles.size() == 1) {
                    matchedVehicle = vehicles.get(0);
                    System.out.println("TuroSync: using only vehicle in fleet: " + matchedVehicle.get("make") + " " + matchedVehicle.get("model"));
                } else {
                    return "Could not match vehicle: " + trip.vehicleName;
                }
            }

            String vehicleId   = (String) matchedVehicle.get("id");
            String vehicleName = matchedVehicle.get("make") + " " + matchedVehicle.get("model");

            // Convert LocalDate to Instant (start of day UTC)
            ZoneId ct        = ZoneId.of("America/Chicago");
            String startIso  = trip.startDate.atStartOfDay(ct).toInstant().toString();
            String endIso    = trip.endDate.plusDays(1).atStartOfDay(ct).toInstant().toString();

            // Block dates via vehicle service
            Map<String, String> blockBody = new HashMap<>();
            blockBody.put("startDate", startIso);
            blockBody.put("endDate",   endIso);
            blockBody.put("reason",    "TURO_TRIP");

            Map result = webClient.post()
                .uri("/api/admin/vehicles/" + vehicleId + "/blocked-dates")
                .header("X-User-Id", turoSyncAdminId)
                .header("X-User-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(blockBody)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

            String msg = "Blocked " + vehicleName + " from " + trip.startDate + " to " + trip.endDate +
                         (trip.turoTripId != null ? " (Turo #" + trip.turoTripId + ")" : "");
            System.out.println("TuroSync: " + msg);
            return msg;

        } catch (Exception e) {
            System.err.println("TuroSync blockDates error: " + e.getMessage());
            throw e;
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private String extractVehicleName(String text) {
        // Known vehicles in fleet — check for direct mentions first
        String[] knownVehicles = {
            "Cadillac XT4", "GMC Yukon Denali", "Honda Odyssey",
            "Yukon Denali", "XT4", "Odyssey"
        };
        String textLower = text.toLowerCase();
        for (String v : knownVehicles) {
            if (textLower.contains(v.toLowerCase())) return v;
        }

        // Try regex pattern for "Year Make Model"
        Matcher m = Pattern.compile(
            "20\\d{2}\\s+([A-Z][a-zA-Z]+(?:\\s+[A-Z][a-zA-Z0-9]+){1,3})",
            Pattern.CASE_INSENSITIVE
        ).matcher(text);
        if (m.find()) return m.group(0).trim();

        return null;
    }

    private LocalDate[] extractDates(String text) {
        LocalDate[] result = new LocalDate[2];

        // Try date range pattern first: "May 30, 2026 - Jun 2, 2026"
        Matcher rangeMatcher = DATE_RANGE_PATTERN.matcher(text);
        if (rangeMatcher.find()) {
            result[0] = parseDate(rangeMatcher.group(1));
            result[1] = parseDate(rangeMatcher.group(2));
            if (result[0] != null && result[1] != null) return result;
        }

        // Try pickup/dropoff patterns
        Matcher pickupMatcher  = PICKUP_PATTERN.matcher(text);
        Matcher dropoffMatcher = DROPOFF_PATTERN.matcher(text);
        if (pickupMatcher.find())  result[0] = parseDate(pickupMatcher.group(1));
        if (dropoffMatcher.find()) result[1] = parseDate(dropoffMatcher.group(1));
        if (result[0] != null && result[1] != null) return result;

        // Try to find any two dates in sequence
        Pattern anyDate = Pattern.compile(
            "((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:,?\\s*20\\d{2})?)",
            Pattern.CASE_INSENSITIVE
        );
        Matcher dateMatcher = anyDate.matcher(text);
        List<LocalDate> found = new ArrayList<>();
        while (dateMatcher.find() && found.size() < 4) {
            LocalDate d = parseDate(dateMatcher.group(1));
            if (d != null && !found.contains(d)) found.add(d);
        }
        if (found.size() >= 2) {
            result[0] = found.get(0);
            result[1] = found.get(found.size() - 1);
            return result;
        }

        return null;
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;
        // Clean up the string
        dateStr = dateStr.trim()
            .replaceAll(",\\s*", ", ")
            .replaceAll("\\s+", " ");

        // If year is missing, append current year
        if (!dateStr.matches(".*20\\d{2}.*")) {
            dateStr = dateStr + ", " + java.time.Year.now().getValue();
        }

        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(dateStr, fmt);
            } catch (DateTimeParseException ignored) {}
        }
        System.out.println("TuroSync: could not parse date: " + dateStr);
        return null;
    }

    private Map findMatchingVehicle(List<Map> vehicles, String vehicleName) {
        if (vehicleName == null) return null;
        String nameLower = vehicleName.toLowerCase();

        // Exact match first
        for (Map v : vehicles) {
            String fullName = (v.get("make") + " " + v.get("model")).toLowerCase();
            if (nameLower.contains(fullName) || fullName.contains(nameLower)) return v;
        }

        // Partial match — check if any word matches
        String[] words = nameLower.split("\\s+");
        for (Map v : vehicles) {
            String make  = ((String) v.getOrDefault("make",  "")).toLowerCase();
            String model = ((String) v.getOrDefault("model", "")).toLowerCase();
            for (String word : words) {
                if (word.length() > 2 && (make.contains(word) || model.contains(word))) return v;
            }
        }

        return null;
    }
}
