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
    private final com.mcr.rental.booking.service.NotificationService notificationService;

    public TripEndingNotificationScheduler(BookingRepository repo,
                                            BookingEmailService emailService,
                                            UserClient userClient,
                                            VehicleClient vehicleClient,
                                            com.mcr.rental.booking.service.NotificationService notificationService) {
        this.repo                = repo;
        this.emailService        = emailService;
        this.userClient          = userClient;
        this.vehicleClient       = vehicleClient;
        this.notificationService = notificationService;
    }

    // Runs every 30 minutes
    @Scheduled(initialDelay = 60000, fixedDelay = 1800000)
    public void sendEndingSoonNotifications() {
        Instant now = Instant.now();

        // Check for overdue trips (ended but still CONFIRMED/ACTIVE)
        List<Booking> overdue = repo.findAll().stream()
            .filter(b -> "CONFIRMED".equals(b.getStatus()) || "ACTIVE".equals(b.getStatus()))
            .filter(b -> b.getEndDate() != null)
            .filter(b -> b.getEndDate().isBefore(now))
            .filter(b -> !Boolean.TRUE.equals(b.getOverdueNoticeSent()))
            .toList();

        for (Booking b : overdue) {
            try {
                String shortId   = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                String userPhone = userClient.getUserPhone(b.getUserId());
                VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName = vehicle != null
                    ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                    : "your vehicle";
                long minsOverdue = java.time.temporal.ChronoUnit.MINUTES.between(
                    b.getEndDate(), now);

                // Notify admin
                emailService.sendRawEmail("support@drivemcr.com",
                    "⚠️ Overdue Trip — Booking #" + shortId + " (" + minsOverdue + " mins)",
                    "<div style='font-family:Arial;padding:20px;max-width:600px;'>" +
                    "<h2 style='color:#c62828;'>⚠️ Trip Overdue — Action Required</h2>" +
                    "<table style='width:100%;border-collapse:collapse;'>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Booking</td><td style='padding:8px;font-weight:bold;'>#" + shortId + "</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Customer</td><td style='padding:8px;'>" + (userName != null ? userName : "N/A") + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Phone</td><td style='padding:8px;'><a href='tel:" + (userPhone != null ? userPhone : "") + "'>" + (userPhone != null ? userPhone : "N/A") + "</a></td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>" +
                    "<tr style='background:#f5f5f5;'><td style='padding:8px;color:#666;'>Was Due</td><td style='padding:8px;color:#c62828;font-weight:bold;'>" + b.getEndDate().toString().substring(0,16).replace("T"," ") + " UTC</td></tr>" +
                    "<tr><td style='padding:8px;color:#666;'>Overdue By</td><td style='padding:8px;font-weight:bold;color:#c62828;'>" + minsOverdue + " minutes</td></tr>" +
                    "</table>" +
                    "<div style='margin-top:16px;padding:12px;background:#ffebee;border-radius:6px;border:1px solid #ffcdd2;'>" +
                    "<p style='margin:0;color:#c62828;'><strong>Action needed:</strong> Contact the customer immediately to confirm return or arrange extension.</p>" +
                    "</div>" +
                    "<div style='margin-top:16px;'><a href='https://drivemcr.com/admin/bookings/" + b.getId() + "' style='background:#c62828;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Booking</a></div>" +
                    "</div>");

                // Notify customer
                if (userEmail != null && !userEmail.isBlank()) {
                    String displayName = userName != null ? userName.split(" ")[0] : "there";
                    emailService.sendRawEmail(userEmail,
                        "⚠️ Your rental period has ended — Booking #" + shortId + " | MCR Car Rental",
                        "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                        "<div style='background:#c62828;padding:24px;text-align:center;'>" +
                        "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                        "<div style='padding:32px;background:#f9f9f9;'>" +
                        "<h2 style='color:#c62828;margin-top:0;'>⚠️ Your Rental Period Has Ended</h2>" +
                        "<p>Hi " + displayName + ",</p>" +
                        "<p>Your rental of <strong>" + vehicleName + "</strong> (Booking #" + shortId + ") was due for return. " +
                        "Please return the vehicle immediately to avoid additional charges.</p>" +
                        "<div style='background:white;border-radius:8px;padding:16px;margin:16px 0;border:2px solid #c62828;'>" +
                        "<p style='margin:0;'><strong>Return Location:</strong> 900 S Preston Rd Ste 50-331, Prosper, TX 75078</p>" +
                        "<p style='margin:8px 0 0;'><strong>Contact us immediately:</strong> <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                        "</div>" +
                        "<p>If you need more time, you can request an extension directly from your dashboard:</p>" +
                        "<div style='margin:20px 0;text-align:center;'>" +
                        "<a href='https://drivemcr.com/dashboard' style='background:#1565C0;color:white;padding:14px 28px;text-decoration:none;border-radius:8px;font-weight:700;font-size:16px;display:inline-block;'>Request Extension →</a>" +
                        "</div>" +
                        "<p style='color:#666;font-size:14px;'>Or contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> if you need assistance.</p>" +
                        "</div>" +
                        "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental</div>" +
                        "</div>");
                }

                b.setOverdueNoticeSent(true);
                repo.save(b);
                System.out.println("[TripEndingScheduler] Sent overdue notice for " + b.getId());
            } catch (Exception e) {
                System.err.println("[TripEndingScheduler] Overdue check failed for " + b.getId() + ": " + e.getMessage());
            }
        }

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
            notificationService.notifyCustomer(b.getUserId(),
                "Trip ends in 1 hour",
                "Please return " + vehicleName + " by " + dropoffTime,
                "TRIP", b.getId());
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
            notificationService.notifyCustomer(b.getUserId(),
                "Trip ending tomorrow",
                vehicleName + " is due back tomorrow at " + dropoffTime,
                "TRIP", b.getId());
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
