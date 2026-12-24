package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.TripCityEvent;
import com.mcr.rental.booking.model.TripCityTrip;
import com.mcr.rental.booking.repo.TripCityEventRepository;
import com.mcr.rental.booking.repo.TripCityTripRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks trips rented through TripCity. TripCity extension emails (forwarded to the TripCity webhook) create or
 * update the trip, every extension is logged and flagged LATE when it was made after the previous return time, and
 * the renter is texted before the trip is due to extend on TripCity and told they have a TripCity booking.
 */
@Service
public class TripCityTrackerService {

    private static final ZoneId CT = ZoneId.of("America/Chicago");
    private static final String PHONE = "(469) 215-5413";
    private static final DateTimeFormatter SHOW =
            DateTimeFormatter.ofPattern("EEE MMM d 'at' h:mm a", Locale.ENGLISH).withZone(CT);

    private static final String DT = "(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s+at\\s+(\\d{1,2}:\\d{2}\\s*[ap]m)";
    private static final Pattern P_TRIP = Pattern.compile("\\b(TRIP\\d{5,})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_VEH = Pattern.compile(
            "has extended the\\s+(.+?)\\s+for an additional\\s+(\\d+)\\s+day", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_CONTACT = Pattern.compile(
            "RENTER CONTACT INFO\\s+(.+?)\\s+Email:\\s*(.+?)\\s+Phone:\\s*(.+?)\\s+(?:UPDATED RENTAL SUMMARY|#)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern P_ORIG = Pattern.compile("Original Start Date\\s+" + DT, Pattern.CASE_INSENSITIVE);
    private static final Pattern P_CUR = Pattern.compile("Current End Date\\s+" + DT, Pattern.CASE_INSENSITIVE);
    private static final Pattern P_REQ = Pattern.compile("Requested End Date\\s+" + DT, Pattern.CASE_INSENSITIVE);

    private final TripCityTripRepository trips;
    private final TripCityEventRepository events;
    private final SmsService smsService;
    private final TripCitySyncService carBlocker;

    @Value("${twilio.admin-number:+19047186455}")
    private String adminNumber;

    public TripCityTrackerService(TripCityTripRepository trips, TripCityEventRepository events, SmsService smsService,
                                  TripCitySyncService carBlocker) {
        this.carBlocker = carBlocker;
        this.trips = trips;
        this.events = events;
        this.smsService = smsService;
    }

    // ------------------------------------------------------------ helpers

    private static String flat(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").replace("&amp;", "&")
                .replaceAll("\\s+", " ").trim();
    }

    private static Instant parseWhen(String date, String time) {
        String[] p = date.split("/");
        int month = Integer.parseInt(p[0]);
        int day = Integer.parseInt(p[1]);
        int year = Integer.parseInt(p[2]);
        if (year < 100) year += 2000;
        Matcher m = Pattern.compile("(\\d{1,2}):(\\d{2})\\s*([ap])m", Pattern.CASE_INSENSITIVE).matcher(time);
        if (!m.find()) throw new IllegalArgumentException("Bad time: " + time);
        int hour = Integer.parseInt(m.group(1)) % 12;
        if (m.group(3).equalsIgnoreCase("p")) hour += 12;
        return LocalDateTime.of(year, month, day, hour, Integer.parseInt(m.group(2))).atZone(CT).toInstant();
    }

    /** Admin typed times: "2026-12-22 14:00", "2026-12-22T14:00", or just a date (2:00 PM assumed). */
    private static Instant parseAdminTime(String raw) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("Enter a date and time");
        String t = raw.trim().replace('T', ' ');
        if (t.matches("\\d{4}-\\d{2}-\\d{2}")) t = t + " 14:00";
        if (!t.matches("\\d{4}-\\d{2}-\\d{2} \\d{1,2}:\\d{2}"))
            throw new IllegalArgumentException("Use the format 2026-12-22 14:00 (Central time)");
        String[] dt = t.split(" ");
        String[] d = dt[0].split("-");
        String[] h = dt[1].split(":");
        return LocalDateTime.of(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2]),
                Integer.parseInt(h[0]), Integer.parseInt(h[1])).atZone(CT).toInstant();
    }

    private static String normalizePhone(String raw) {
        if (raw == null) throw new IllegalArgumentException("Enter a phone number");
        String t = raw.trim();
        boolean plus = t.startsWith("+");
        String digits = t.replaceAll("\\D", "");
        if (!plus && digits.length() == 10) return "+1" + digits;
        if (!plus && digits.length() == 11 && digits.startsWith("1")) return "+" + digits;
        if (plus && digits.length() >= 8 && digits.length() <= 15) return "+" + digits;
        throw new IllegalArgumentException("That does not look like a valid phone number");
    }

    private static String firstName(String name) {
        if (name == null || name.isBlank()) return "there";
        return name.trim().split("\\s+")[0];
    }

    private static String cleanTripId(String raw) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("Enter the TripCity trip number");
        return raw.trim().replace("#", "").toUpperCase();
    }

    private static boolean inWindow() {
        int h = ZonedDateTime.now(CT).getHour();
        return h >= 8 && h < 20;
    }

    private static String ago(Duration d) {
        long mins = Math.max(0, d.toMinutes());
        return (mins / 60) + "h " + (mins % 60) + "m";
    }

    private static int stepFor(TripCityTrip t, Instant now) {
        if (t.endAt == null) return 0;
        long mins = Duration.between(now, t.endAt).toMinutes();
        if (mins <= 0) return 3;
        if (mins <= 180) return 2;
        if (mins <= 1440) return 1;
        return 0;
    }

    private void log(String tripId, String type, String by, String text) {
        TripCityEvent e = new TripCityEvent();
        e.tripId = tripId;
        e.at = Instant.now();
        e.type = type;
        e.by = by;
        e.text = text;
        events.save(e);
    }

    private void alertAdmin(String text) {
        try {
            smsService.send(adminNumber, text);
        } catch (Exception e) {
            System.err.println("[TripCity] admin SMS failed: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ email intake

    /** Returns null when the email is not a TripCity extension email (so the old booking-email flow runs). */
    public synchronized Map<String, Object> handleEmail(String subject, String body) {
        String t = flat(body);
        if (!t.toLowerCase().contains("requested end date")) return null;
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            Matcher idm = P_TRIP.matcher(t);
            Matcher cur = P_CUR.matcher(t);
            Matcher req = P_REQ.matcher(t);
            if (!idm.find() || !cur.find() || !req.find()) {
                out.put("status", "skipped");
                out.put("reason", "extension email without trip number or dates");
                return out;
            }
            String tripId = idm.group(1).toUpperCase();
            Instant prevEnd = parseWhen(cur.group(1), cur.group(2));
            Instant newEnd = parseWhen(req.group(1), req.group(2));
            boolean auto = t.toLowerCase().contains("automatically approved")
                    || (subject != null && subject.toLowerCase().contains("automatically approved"));

            String vehicle = null;
            String days = "";
            Matcher vm = P_VEH.matcher(t);
            if (vm.find()) {
                vehicle = vm.group(1).trim();
                days = vm.group(2);
            }
            Instant start = null;
            Matcher om = P_ORIG.matcher(t);
            if (om.find()) start = parseWhen(om.group(1), om.group(2));

            String name = null, phone = null, email = null;
            Matcher cm = P_CONTACT.matcher(t);
            if (cm.find()) {
                name = cm.group(1).trim();
                // TripCity prints the phone under Email and the email under Phone, so go by the value itself
                for (String v : new String[]{cm.group(2).trim(), cm.group(3).trim()}) {
                    if (v.contains("@")) email = v;
                    else if (v.replaceAll("\\D", "").length() >= 10) {
                        try { phone = normalizePhone(v); } catch (Exception ignored) { phone = null; }
                    }
                }
            }

            Instant now = Instant.now();
            TripCityTrip trip = trips.findByTripId(tripId).orElse(null);
            boolean created = false;
            if (trip == null) {
                trip = new TripCityTrip();
                trip.tripId = tripId;
                trip.status = "ACTIVE";
                trip.createdAt = now;
                trip.endAt = prevEnd;
                created = true;
            }
            if (vehicle != null) trip.vehicleName = vehicle;
            if (start != null) trip.startAt = start;
            if (name != null && !name.isBlank()) trip.renterName = name;
            if (phone != null) trip.renterPhone = phone;
            if (email != null) trip.renterEmail = email;
            if (created) {
                trips.save(trip);
                log(tripId, "CREATED", "EMAIL", "First seen in a TripCity email. Current return time "
                        + SHOW.format(prevEnd) + ".");
            }

            if (!auto) {
                trips.save(trip);
                String txt = "Extension REQUESTED, needs your approval in TripCity: from " + SHOW.format(prevEnd)
                        + " to " + SHOW.format(newEnd) + ". The return time here is unchanged until you approve.";
                log(tripId, "EXTENSION_REQUEST", "EMAIL", txt);
                alertAdmin("[TripCity] " + (name == null ? "A renter" : name) + " asked to extend "
                        + (vehicle == null ? "a car" : vehicle) + " to " + SHOW.format(newEnd)
                        + ". Approve or decline it in TripCity (" + tripId + ").");
                out.put("status", "ok");
                out.put("result", "extension request logged for approval");
                return out;
            }

            if (!created && newEnd.equals(trip.endAt)) {
                out.put("status", "ok");
                out.put("result", "duplicate extension email, ignored");
                return out;
            }

            boolean late = now.isAfter(prevEnd);
            Duration lateBy = Duration.between(prevEnd, now);
            String txt = "Extended " + (days.isEmpty() ? "" : days + " day" + ("1".equals(days) ? "" : "s") + ": ")
                    + "was due " + SHOW.format(prevEnd) + ", now due " + SHOW.format(newEnd) + ". ";
            txt += late ? "LATE: requested " + ago(lateBy) + " after the return time."
                        : "On time: requested " + ago(Duration.between(now, prevEnd)) + " before the return time.";

            trip.endAt = newEnd;
            trip.extensionCount += 1;
            if (late) trip.lateExtensions += 1;
            trip.lastExtensionAt = now;
            trip.status = "ACTIVE";
            trip.stepSent = stepFor(trip, now);   // they just engaged, so no catch-up reminder for steps already passed
            trip.lastStepAt = null;
            trips.save(trip);
            log(tripId, late ? "LATE_EXTENSION" : "EXTENSION", "EMAIL", txt);
        blockCar(trip, created && start != null ? start : prevEnd, newEnd);
            if (late) {
                alertAdmin("[TripCity] LATE extension: " + (name == null ? tripId : name) + " extended "
                        + (vehicle == null ? "the car" : vehicle) + " " + ago(lateBy) + " after it was due. Now due "
                        + SHOW.format(newEnd) + " (" + tripId + ").");
            }
            out.put("status", "ok");
            out.put("result", txt);
            return out;
        } catch (Exception e) {
            System.err.println("[TripCity] email handling failed: " + e);
            out.put("status", "error");
            out.put("message", String.valueOf(e.getMessage()));
            return out;
        }
    }

    // ------------------------------------------------------------ reminders

    private String message(TripCityTrip t, int step) {
        String first = firstName(t.renterName);
        String car = (t.vehicleName == null || t.vehicleName.isBlank()) ? "rental car" : t.vehicleName;
        String due = SHOW.format(t.endAt);
        String ref = t.tripId == null ? "" : " (" + t.tripId + ")";
        switch (step) {
            case 1:
                return "Hi " + first + ", MCR Car Rental: you have a TripCity booking" + ref + " for the " + car
                        + ", due back " + due + ". If you need it longer, please extend in the TripCity app before then. Questions? Call "
                        + PHONE + ".";
            case 2:
                return "Hi " + first + ", MCR Car Rental: your TripCity booking" + ref + " for the " + car
                        + " is due back in about 3 hours (" + due + "). Extend in the TripCity app now if you need more time, or please return it on time.";
            default:
                return "Hi " + first + ", MCR Car Rental: your TripCity booking" + ref + " for the " + car
                        + " was due back " + due + " and has not been extended in TripCity. Please return the car now or extend in the TripCity app right away. Call "
                        + PHONE + ".";
        }
    }

    private boolean sendReminder(TripCityTrip t, int step, String by) {
        if (t.renterPhone == null || t.renterPhone.isBlank()) {
            log(t.tripId, "NO_CONTACT", by, "No phone number on file, so no reminder was sent. Use Edit phone.");
            return false;
        }
        String sms = message(t, step);
        try {
            smsService.send(t.renterPhone, sms);
            log(t.tripId, "SMS", by, "To " + t.renterPhone + ": " + sms);
        } catch (Exception e) {
            log(t.tripId, "SMS_FAILED", by, String.valueOf(e.getMessage()));
            return false;
        }
        try {
            smsService.send(adminNumber, "[Copy to " + firstName(t.renterName) + "] " + sms);
        } catch (Exception ignored) {
            // the copy is best effort
        }
        if (step == 3) {
            alertAdmin("[TripCity] OVERDUE: " + (t.renterName == null ? t.tripId : t.renterName) + " has not returned or extended the "
                    + (t.vehicleName == null ? "car" : t.vehicleName) + " (" + t.tripId + ", due " + SHOW.format(t.endAt) + ").");
        }
        return true;
    }

    @Scheduled(initialDelay = 180000, fixedDelay = 900000)
    public void scheduledReminders() {
        try {
            runReminders();
        } catch (Exception e) {
            System.err.println("[TripCity] reminder run failed: " + e);
        }
    }

    public synchronized Map<String, Object> runReminders() {
        Instant now = Instant.now();
        boolean quiet = !inWindow();
        int sent = 0, held = 0;
        for (TripCityTrip t : trips.findByStatus("ACTIVE")) {
            int target = stepFor(t, now);
            if (target == 0 || target <= t.stepSent) continue;
            if (quiet) {
                held++;
                continue;
            }
            boolean ok = sendReminder(t, target, "SYSTEM");
            t.stepSent = target;
            t.lastStepAt = now;
            trips.save(t);
            if (ok) sent++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("remindersSent", sent);
        out.put("heldForQuietHours", held);
        out.put("quietHours", quiet);
        return out;
    }

    // ------------------------------------------------------------ admin

    public List<Map<String, Object>> rows() {
        Instant now = Instant.now();
        List<Map<String, Object>> out = new ArrayList<>();
        for (TripCityTrip t : trips.findByStatus("ACTIVE")) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tripId", t.tripId);
            m.put("renter", t.renterName);
            m.put("phone", t.renterPhone);
            m.put("email", t.renterEmail);
            m.put("vehicle", t.vehicleName);
            m.put("startAt", t.startAt);
            m.put("endAt", t.endAt);
            double hrs = t.endAt == null ? 9999 : Math.round(Duration.between(now, t.endAt).toMinutes() / 6.0) / 10.0;
            m.put("hoursToEnd", hrs);
            m.put("stepSent", t.stepSent);
            m.put("extensionCount", t.extensionCount);
            m.put("lateExtensions", t.lateExtensions);
            m.put("lastExtensionAt", t.lastExtensionAt);
            out.add(m);
        }
        out.sort((a, b) -> Double.compare((Double) a.get("hoursToEnd"), (Double) b.get("hoursToEnd")));
        return out;
    }

    public List<TripCityEvent> eventsFor(String tripId) {
        return events.findByTripIdOrderByAtDesc(cleanTripId(tripId));
    }

    /** Blocks the car on MCR (whole days, Central) so it cannot be booked while it is out on TripCity. */
    private void blockCar(TripCityTrip t, Instant from, Instant to) {
        try {
            if (t.vehicleName == null || t.vehicleName.isBlank() || from == null || to == null) return;
            LocalDate s = from.atZone(CT).toLocalDate();
            LocalDate e = to.atZone(CT).toLocalDate();
            if (e.isBefore(s)) return;
            TripCitySyncService.TripCityTripInfo info = new TripCitySyncService.TripCityTripInfo();
            info.vehicleName = t.vehicleName.replaceFirst("^\\d{4}\\s+", "");
            info.startDate = s;
            info.endDate = e;
            info.tripcityTripId = t.tripId;
            log(t.tripId, "BLOCK", "SYSTEM", carBlocker.blockDates(info));
        } catch (Exception ex) {
            log(t.tripId, "BLOCK_FAILED", "SYSTEM",
                    "Could not block the car on MCR (" + ex.getMessage() + "). Block it by hand in the vehicle's blocked dates.");
        }
    }

    private TripCityTrip find(String tripId) {
        return trips.findByTripId(cleanTripId(tripId)).orElseThrow(() -> new IllegalStateException("Trip not found"));
    }

    public synchronized void addTrip(String tripId, String name, String phone, String vehicle, String end, String adminId) {
        String id = cleanTripId(tripId);
        if (trips.findByTripId(id).isPresent()) throw new IllegalStateException("That trip is already in the list");
        TripCityTrip t = new TripCityTrip();
        t.tripId = id;
        t.renterName = (name == null || name.isBlank()) ? null : name.trim();
        t.renterPhone = (phone == null || phone.isBlank()) ? null : normalizePhone(phone);
        t.vehicleName = (vehicle == null || vehicle.isBlank()) ? null : vehicle.trim();
        t.endAt = parseAdminTime(end);
        t.status = "ACTIVE";
        t.createdAt = Instant.now();
        t.stepSent = stepFor(t, Instant.now());
        trips.save(t);
        log(id, "CREATED", adminId == null ? "ADMIN" : adminId, "Added by hand. Return time " + SHOW.format(t.endAt) + ".");
        blockCar(t, Instant.now(), t.endAt);
    }

    /** Corrects a mistyped trip number. The history moves with the trip. */
    public synchronized void setTripId(String tripId, String newRaw, String adminId) {
        TripCityTrip t = find(tripId);
        String old = t.tripId;
        String id = cleanTripId(newRaw);
        if (id.equals(old)) return;
        if (trips.findByTripId(id).isPresent()) throw new IllegalStateException("A trip with that number is already in the list");
        List<TripCityEvent> evs = events.findByTripIdOrderByAtDesc(old);
        for (TripCityEvent e : evs) e.tripId = id;
        if (!evs.isEmpty()) events.saveAll(evs);
        t.tripId = id;
        trips.save(t);
        log(id, "EDIT", adminId == null ? "ADMIN" : adminId, "Trip number changed from " + old + " to " + id);
    }

    public synchronized void setPhone(String tripId, String raw, String adminId) {
        TripCityTrip t = find(tripId);
        String old = t.renterPhone;
        t.renterPhone = normalizePhone(raw);
        trips.save(t);
        log(t.tripId, "EDIT", adminId == null ? "ADMIN" : adminId, "Phone changed from " + old + " to " + t.renterPhone);
    }

    public synchronized void setEnd(String tripId, String raw, String adminId) {
        TripCityTrip t = find(tripId);
        Instant old = t.endAt;
        t.endAt = parseAdminTime(raw);
        t.stepSent = stepFor(t, Instant.now());
        t.lastStepAt = null;
        trips.save(t);
        log(t.tripId, "EDIT", adminId == null ? "ADMIN" : adminId,
                "Return time changed from " + (old == null ? "unknown" : SHOW.format(old)) + " to " + SHOW.format(t.endAt));
        if (t.endAt.isAfter(Instant.now())) blockCar(t, Instant.now(), t.endAt);   // saving a return time re-blocks the car
    }

    public void addNote(String tripId, String note, String adminId) {
        if (note == null || note.isBlank()) throw new IllegalArgumentException("Enter a note");
        log(find(tripId).tripId, "NOTE", adminId == null ? "ADMIN" : adminId, note.trim());
    }

    public synchronized void markReturned(String tripId, String adminId) {
        TripCityTrip t = find(tripId);
        t.status = "RETURNED";
        trips.save(t);
        log(t.tripId, "RETURNED", adminId == null ? "ADMIN" : adminId, "Marked returned. Reminders stopped.");
    }

    public synchronized void remindNow(String tripId, String adminId) {
        TripCityTrip t = find(tripId);
        if (t.renterPhone == null || t.renterPhone.isBlank())
            throw new IllegalStateException("No phone number on file. Use Edit phone first.");
        int step = Math.max(1, stepFor(t, Instant.now()));
        if (!sendReminder(t, step, adminId == null ? "ADMIN" : adminId))
            throw new IllegalStateException("The text could not be sent. See History for the reason.");
    }
}
