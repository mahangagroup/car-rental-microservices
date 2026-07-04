package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Sends trip ending reminders:
 * - 24 hours before return
 * - 4 hours before return (day-of reminder)
 * - 1 hour before return (final reminder)
 */
@Component
public class TripEndingNotificationScheduler {

    private final BookingRepository   repo;
    private final BookingEmailService emailService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;

    public TripEndingNotificationScheduler(BookingRepository repo,
                                            BookingEmailService emailService,
                                            UserClient userClient,
                                            VehicleClient vehicleClient) {
        this.repo         = repo;
        this.emailService = emailService;
        this.userClient   = userClient;
        this.vehicleClient = vehicleClient;
    }

    // Runs every 30 minutes
    @Scheduled(initialDelay = 60000, fixedDelay = 1800000)
    public void sendEndingSoonNotifications() {
        Instant now = Instant.now();

        List<Booking> candidates = repo.findAll().stream()
            .filter(b -> "CONFIRMED".equals(b.getStatus()) || "ACTIVE".equals(b.getStatus()))
            .filter(b -> b.getEndDate() != null)
            .filter(b -> !b.getEndDate().isBefore(now)) // not already past
            .toList();

        for (Booking b : candidates) {
            try {
                processBooking(b, now);
            } catch (Exception e) {
                System.err.println("[TripEndingScheduler] Failed for " + b.getId() + ": " + e.getMessage());
            }
        }
    }

    private void processBooking(Booking b, Instant now) {
        Instant endDate    = b.getEndDate();
        // Use CST for accurate local time calculation
        java.time.ZoneId cst = java.time.ZoneId.of("America/Chicago");
        java.time.LocalDateTime nowCst    = java.time.LocalDateTime.ofInstant(now, cst);
        java.time.LocalDateTime endCst    = java.time.LocalDateTime.ofInstant(endDate, cst);
        // Fix legacy bookings stored as midnight UTC — treat as 6pm CST instead
        if (endCst.getHour() == 1 && endCst.getMinute() == 0) {
            // 1am CST = midnight UTC — legacy booking, shift to 6pm CST
            endCst = endCst.withHour(18).withMinute(0);
        }
        long hoursUntilEnd = ChronoUnit.HOURS.between(nowCst, endCst);
        long minsUntilEnd  = ChronoUnit.MINUTES.between(nowCst, endCst);

        String userEmail   = userClient.getUserEmail(b.getUserId());
        if (userEmail == null || userEmail.isBlank()) return;

        VehicleDto vehicle  = vehicleClient.getVehicleById(b.getVehicleId());
        String vehicleName  = vehicle != null
            ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
            : "your vehicle";
        String dropoffTime  = b.getDropoffTime() != null ? b.getDropoffTime() : "End of day";
        String returnAddr   = "900 S Preston Rd Ste 50-331, Prosper, TX 75078";

        // 1-hour reminder (between 55-75 mins before)
        if (minsUntilEnd <= 75 && minsUntilEnd >= 45
                && !Boolean.TRUE.equals(b.getTripEnding1HrSent())) {
            emailService.sendTripEndingSoon(userEmail, b.getId(), vehicleName,
                endDate, returnAddr, dropoffTime);
            // Override subject via raw email with urgency
            emailService.sendRawEmail(userEmail,
                "⏰ Friendly Reminder: Your rental ends in 1 hour | MCR #"
                    + b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase(),
                buildUrgentHtml(b, vehicleName, dropoffTime, "1 hour", "#c62828"));
            b.setTripEnding1HrSent(true);
            b.setTripEndingNotificationSent(true);
            repo.save(b);
            System.out.println("[TripEndingScheduler] Sent 1hr reminder for " + b.getId());

        // 4-hour reminder (between 3.5-4.5 hrs before)
        } else if (hoursUntilEnd <= 4 && hoursUntilEnd >= 3
                && !Boolean.TRUE.equals(b.getTripEnding4HrSent())) {
            emailService.sendRawEmail(userEmail,
                "📅 Your rental ends today — MCR #"
                    + b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase(),
                buildUrgentHtml(b, vehicleName, dropoffTime, "4 hours", "#ed6c02"));
            b.setTripEnding4HrSent(true);
            repo.save(b);
            System.out.println("[TripEndingScheduler] Sent 4hr reminder for " + b.getId());

        // 24-hour reminder (between 23-25 hrs before) — only if 4hr/1hr not already sent
        } else if (hoursUntilEnd <= 25 && hoursUntilEnd >= 23
                && !b.isTripEndingNotificationSent()
                && !Boolean.TRUE.equals(b.getTripEnding4HrSent())
                && !Boolean.TRUE.equals(b.getTripEnding1HrSent())) {
            emailService.sendTripEndingSoon(userEmail, b.getId(), vehicleName,
                endDate, returnAddr, dropoffTime);
            b.setTripEndingNotificationSent(true);
            repo.save(b);
            System.out.println("[TripEndingScheduler] Sent 24hr reminder for " + b.getId());
        }
    }

    private String buildUrgentHtml(Booking b, String vehicleName,
                                    String dropoffTime, String timeLeft, String color) {
        String shortId = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
        return String.format("""
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:%s;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:%s;">⏰ %s Until Vehicle Return</h2>
                <p>Hi there,</p>
                <p>This is a reminder that your rental of <strong>%s</strong>
                (Booking <strong>#%s</strong>) is due for return in <strong>%s</strong>.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;
                  border:2px solid %s;">
                  <p style="margin:0;"><strong>Return Time:</strong> %s</p>
                  <p style="margin:8px 0 0;"><strong>Return Location:</strong>
                  900 S Preston Rd Ste 50-331, Prosper, TX 75078</p>
                </div>
                <p style="color:#555;">We hope you enjoyed your rental! Please plan to return the
                vehicle by the time shown above. If you'd like to extend your trip,
                just give us a call at <a href="tel:+14692155413">(469) 215-5413</a>
                and we'll do our best to accommodate you.</p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental · support@drivemcr.com
              </div>
            </div>""",
            color, color, timeLeft, vehicleName, shortId, timeLeft, color, dropoffTime);
    }
}
