package com.mcr.rental.booking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDate;
import java.time.ZoneId;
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
 * Parses TripCity booking confirmation emails and blocks vehicle dates.
 *
 * TripCity email formats observed:
 *   Subject: "Larry's trip with your GMC Yukon is booked!"
 *   Dates:   "5/16/26" "5/18/26"  (M/d/yy)
 *            "Saturday, May 16, 2026"
 *   Vehicle: "GMC Yukon 2024" / "GMC Yukon"
 *   Trip ID: "Reservation ID #57252980"
 *   From:    noreply@mail.tripcity.com
 */
@Service
public class TripCitySyncService {

    @Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}")
    private String vehicleServiceUrl;

    @Value("${tripcity.sync.admin-id:tripcity-sync}")
    private String tripcitySyncAdminId;

    private final WebClient webClient;

    public TripCitySyncService(
            @Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}") String url) {
        this.vehicleServiceUrl = url;
        this.webClient = WebClient.builder().baseUrl(url).build();
    }

    // ── Date formatters — ordered most specific to least ───────────────────
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
        DateTimeFormatter.ofPattern("M/d/yy",     Locale.ENGLISH),   // 5/16/26  ← TripCity short format
        DateTimeFormatter.ofPattern("M/d/yyyy",   Locale.ENGLISH),   // 5/16/2026
        DateTimeFormatter.ofPattern("MM/dd/yy",   Locale.ENGLISH),   // 05/16/26
        DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH),   // 05/16/2026
        DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH), // May 16, 2026
        DateTimeFormatter.ofPattern("MMM d, yyyy",  Locale.ENGLISH), // May 16, 2026
        DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH), // Saturday, May 16, 2026
        DateTimeFormatter.ofPattern("yyyy-MM-dd",  Locale.ENGLISH)   // 2026-05-16
    );

    // ── TripCityTripInfo ───────────────────────────────────────────────────────
    public static class TripCityTripInfo {
        public String    vehicleName;
        public LocalDate startDate;
        public LocalDate endDate;
        public String    tripcityTripId;

        @Override
        public String toString() {
            return "TripCityTripInfo{vehicle='" + vehicleName + "', start=" + startDate +
                   ", end=" + endDate + ", tripId=" + tripcityTripId + "}";
        }
    }

    // ── Parse email ────────────────────────────────────────────────────────
    public TripCityTripInfo parseEmail(String subject, String body) {
        String combined = subject + "\n" + body;
        TripCityTripInfo info = new TripCityTripInfo();

        // 1. Extract vehicle name from subject first
        // "Larry's trip with your GMC Yukon is booked!"
        info.vehicleName = extractVehicleFromSubject(subject);
        if (info.vehicleName == null) {
            info.vehicleName = extractVehicleFromBody(body);
        }

        // 2. Extract TripCity reservation ID
        // "Reservation ID #57252980"
        Matcher tripIdMatcher = Pattern.compile(
            "(?:reservation|trip|booking)\\s+(?:id\\s+)?#?(\\d{5,})",
            Pattern.CASE_INSENSITIVE
        ).matcher(combined);
        if (tripIdMatcher.find()) info.tripcityTripId = tripIdMatcher.group(1);

        // 3. Extract dates — try multiple strategies
        LocalDate[] dates = extractDates(combined);
        if (dates == null || dates[0] == null || dates[1] == null) {
            System.out.println("TripCitySync: could not extract dates. Body snippet: " +
                combined.substring(0, Math.min(500, combined.length())));
            return null;
        }
        info.startDate = dates[0];
        info.endDate   = dates[1];

        return info;
    }

    // ── Extract vehicle name ───────────────────────────────────────────────

    private String extractVehicleFromSubject(String subject) {
        if (subject == null) return null;
        // Only extract if a known make is mentioned — prevents false matches like "trip is booked"
        String[] knownMakes = {"GMC", "Cadillac", "Honda", "Ford", "Toyota", "Chevrolet", "Dodge", "Chrysler"};
        String subjectLower = subject.toLowerCase();
        for (String make : knownMakes) {
            if (subjectLower.contains(make.toLowerCase())) {
                Matcher m = Pattern.compile(
                    "(" + make + "\\s+[A-Z][a-zA-Z0-9]+(?:\\s+[A-Z][a-zA-Z0-9]+)?)",
                    Pattern.CASE_INSENSITIVE
                ).matcher(subject);
                if (m.find()) return m.group(1).trim();
                return make;
            }
        }
        return null;
    }

    private String extractVehicleFromBody(String body) {
        if (body == null) return null;

        // Known vehicles in fleet
        String[] knownVehicles = {
            "Cadillac XT4", "GMC Yukon Denali", "GMC Yukon",
            "Honda Odyssey", "Yukon Denali", "Yukon", "XT4", "Odyssey"
        };
        String bodyLower = body.toLowerCase();
        for (String v : knownVehicles) {
            if (bodyLower.contains(v.toLowerCase())) return v;
        }

        // Try "Year Make Model" pattern
        Matcher m = Pattern.compile(
            "([A-Z][a-zA-Z]+\\s+[A-Z][a-zA-Z0-9]+(?:\\s+[A-Z][a-zA-Z0-9]+)?)\\s+20\\d{2}",
            Pattern.CASE_INSENSITIVE
        ).matcher(body);
        if (m.find()) return m.group(1).trim();

        return null;
    }

    // ── Extract dates ──────────────────────────────────────────────────────

    private LocalDate[] extractDates(String text) {
        LocalDate[] result = new LocalDate[2];

        // Strategy 1: "Trip start" / "Trip end" labels (TripCity email format)
        // "Trip start 5/16/26" "Trip end 5/18/26"
        Matcher startMatcher = Pattern.compile(
            "(?:trip\\s+start|start\\s+date|pick\\s*up|pickup|from)[:\\s]+([\\d/,\\w\\s]+?)(?:\\n|\\r|\\t|\\d{1,2}:\\d{2}|$)",
            Pattern.CASE_INSENSITIVE
        ).matcher(text);
        Matcher endMatcher = Pattern.compile(
            "(?:trip\\s+end|end\\s+date|drop\\s*off|dropoff|return|to)[:\\s]+([\\d/,\\w\\s]+?)(?:\\n|\\r|\\t|\\d{1,2}:\\d{2}|$)",
            Pattern.CASE_INSENSITIVE
        ).matcher(text);

        if (startMatcher.find()) result[0] = parseDate(startMatcher.group(1).trim());
        if (endMatcher.find())   result[1] = parseDate(endMatcher.group(1).trim());
        if (result[0] != null && result[1] != null) return result;

        // Strategy 2: "booked from DATE to DATE"
        // "booked from Saturday, May 16, 2026, 10:00 AM to Monday, May 18, 2026"
        Matcher fromToMatcher = Pattern.compile(
            "(?:booked from|from)\\s+([\\w,\\s]+?\\d{4}).*?(?:to)\\s+([\\w,\\s]+?\\d{4})",
            Pattern.CASE_INSENSITIVE
        ).matcher(text);
        if (fromToMatcher.find()) {
            result[0] = parseDate(fromToMatcher.group(1).trim());
            result[1] = parseDate(fromToMatcher.group(2).trim());
            if (result[0] != null && result[1] != null) return result;
        }

        // Strategy 3: Find all short dates M/d/yy or M/d/yyyy
        Pattern shortDate = Pattern.compile("\\b(\\d{1,2}/\\d{1,2}/\\d{2,4})\\b");
        Matcher shortMatcher = shortDate.matcher(text);
        List<LocalDate> shortDates = new ArrayList<>();
        while (shortMatcher.find()) {
            LocalDate d = parseDate(shortMatcher.group(1));
            if (d != null && !shortDates.contains(d)) shortDates.add(d);
        }
        if (shortDates.size() >= 2) {
            result[0] = shortDates.get(0);
            result[1] = shortDates.get(shortDates.size() - 1);
            return result;
        }

        // Strategy 4: Find any two long-form dates
        Pattern longDate = Pattern.compile(
            "((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:,?\\s*20\\d{2})?)",
            Pattern.CASE_INSENSITIVE
        );
        Matcher longMatcher = longDate.matcher(text);
        List<LocalDate> longDates = new ArrayList<>();
        while (longMatcher.find()) {
            LocalDate d = parseDate(longMatcher.group(1));
            if (d != null && !longDates.contains(d)) longDates.add(d);
        }
        if (longDates.size() >= 2) {
            result[0] = longDates.get(0);
            result[1] = longDates.get(longDates.size() - 1);
            return result;
        }

        return null;
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;
        dateStr = dateStr.trim()
            .replaceAll(",\\s*", ", ")
            .replaceAll("\\s+", " ")
            .replaceAll("(\\d)(st|nd|rd|th)", "$1");

        // Remove day-of-week prefix "Saturday, " → ""
        dateStr = dateStr.replaceAll("^(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun)[a-z]*\\.?,?\\s*", "");

        // Remove time suffix " 10:00 AM" → ""
        dateStr = dateStr.replaceAll("\\s+\\d{1,2}:\\d{2}.*$", "").trim();

        // If 2-digit year like 5/16/26 → handled by M/d/yy formatter
        // If year missing, append current year
        if (!dateStr.matches(".*\\d{2,4}$")) {
            dateStr = dateStr + ", " + java.time.Year.now().getValue();
        }

        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(dateStr, fmt);
            } catch (DateTimeParseException ignored) {}
        }
        System.out.println("TripCitySync: could not parse date string: '" + dateStr + "'");
        return null;
    }

    // ── Block dates in vehicle service ─────────────────────────────────────
    public String blockDates(TripCityTripInfo trip) {
        try {
            List<Map> vehicles = webClient.get()
                .uri("/api/vehicles")
                .retrieve()
                .bodyToFlux(Map.class)
                .collectList()
                .block();

            if (vehicles == null || vehicles.isEmpty())
                return "No vehicles found in system";

            Map matchedVehicle = findMatchingVehicle(vehicles, trip.vehicleName);

            if (matchedVehicle == null) {
                System.out.println("TripCitySync: no vehicle matched '" + trip.vehicleName + "'");
                if (vehicles.size() == 1) {
                    matchedVehicle = vehicles.get(0);
                } else {
                    return "Could not match vehicle: " + trip.vehicleName;
                }
            }

            String vehicleId   = (String) matchedVehicle.get("id");
            String vehicleName = matchedVehicle.get("make") + " " + matchedVehicle.get("model");

            ZoneId ct       = ZoneId.of("America/Chicago");
            String startIso = trip.startDate.atStartOfDay(ct).toInstant().toString();
            String endIso   = trip.endDate.plusDays(1).atStartOfDay(ct).toInstant().toString();

            Map<String, String> blockBody = new HashMap<>();
            blockBody.put("startDate", startIso);
            blockBody.put("endDate",   endIso);
            blockBody.put("reason",    "TRIPCITY_TRIP" + (trip.tripcityTripId != null ? "_" + trip.tripcityTripId : ""));

            webClient.post()
                .uri("/api/vehicles/" + vehicleId + "/blocked-dates")
                .header("X-User-Id",   tripcitySyncAdminId)
                .header("X-User-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(blockBody)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

            String msg = "Blocked " + vehicleName + " from " + trip.startDate + " to " + trip.endDate +
                         (trip.tripcityTripId != null ? " (TripCity Reservation #" + trip.tripcityTripId + ")" : "");
            System.out.println("TripCitySync SUCCESS: " + msg);
            return msg;

        } catch (Exception e) {
            System.err.println("TripCitySync blockDates error: " + e.getMessage());
            throw e;
        }
    }

    // ── Match vehicle ──────────────────────────────────────────────────────
    private Map findMatchingVehicle(List<Map> vehicles, String vehicleName) {
        if (vehicleName == null) return null;
        String nameLower = vehicleName.toLowerCase();

        // Exact match
        for (Map v : vehicles) {
            String full = (v.get("make") + " " + v.get("model")).toLowerCase();
            if (nameLower.contains(full) || full.contains(nameLower)) return v;
        }

        // Word match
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
