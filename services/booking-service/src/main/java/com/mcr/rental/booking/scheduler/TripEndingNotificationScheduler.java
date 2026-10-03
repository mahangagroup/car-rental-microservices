package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.service.SmsService;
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
    private final SmsService          smsService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;
    private final com.mcr.rental.booking.service.NotificationService notificationService;

    public TripEndingNotificationScheduler(BookingRepository repo,
                                            BookingEmailService emailService,
                                            SmsService smsService,
                                            UserClient userClient,
                                            VehicleClient vehicleClient,
                                            com.mcr.rental.booking.service.NotificationService notificationService) {
        this.repo                = repo;
        this.emailService        = emailService;
        this.smsService          = smsService;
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
                        (("PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()) || "BALANCE_DUE".equals(b.getExtensionPaymentStatus()))
                            ? "<p>Your rental of <strong>" + vehicleName + "</strong> (Booking #" + shortId + ") has an outstanding extension payment. " +
                              "Please pay your invoice to keep the vehicle active and avoid recovery.</p>" +
                              "<div style='margin:20px 0;text-align:center;'>" +
                              "<a href='https://drivemcr.com/dashboard' style='background:#1565C0;color:white;padding:14px 28px;text-decoration:none;border-radius:8px;font-weight:700;font-size:16px;display:inline-block;'>Pay Invoice Now →</a>" +
                              "</div>"
                            : "<p>Your rental of <strong>" + vehicleName + "</strong> (Booking #" + shortId + ") was due for return. " +
                              "Please return the vehicle immediately to avoid additional charges.</p>" +
                              "<div style='background:white;border-radius:8px;padding:16px;margin:16px 0;border:2px solid #c62828;'>" +
                              "<p style='margin:0;'><strong>Return Location:</strong> 900 S Preston Rd Ste 50-331, Prosper, TX 75078</p>" +
                              "<p style='margin:8px 0 0;'><strong>Contact us immediately:</strong> <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                              "</div>" +
                              "<p>If you need more time, you can request an extension directly from your dashboard:</p>" +
                              "<div style='margin:20px 0;text-align:center;'>" +
                              "<a href='https://drivemcr.com/dashboard' style='background:#1565C0;color:white;padding:14px 28px;text-decoration:none;border-radius:8px;font-weight:700;font-size:16px;display:inline-block;'>Request Extension →</a>" +
                              "</div>") +
                        "<p style='color:#666;font-size:14px;'>Or contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a> if you need assistance.</p>" +
                        "</div>" +
                        "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>© 2026 MCR Car Rental</div>" +
                        "</div>");
                }

                b.setOverdueNoticeSent(true);
                repo.save(b);
                try {
                    String op = userClient.getUserPhone(b.getUserId());
                    if (op != null && !op.isBlank()) {
                        String fn = userName != null ? userName.split(" ")[0] : "there";
                        boolean ip = "PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()) || "BALANCE_DUE".equals(b.getExtensionPaymentStatus());
                        boolean isSub = "WEEKLY_SUBSCRIPTION".equals(b.getRentalType()) || b.getStripeSubscriptionId() != null;
                        smsService.send(op, ip
                            ? "Hi " + fn + ", MCR: Your extension payment is overdue. Pay now: drivemcr.com/dashboard."
                                + (isSub ? " Call (469) 215-5413" : " Switch to weekly auto-pay and never fall behind again!")
                            : "Hi " + fn + ", MCR: Your rental has ended. Return vehicle to 900 S Preston Rd, Prosper TX. Call (469) 215-5413");
                    }
                } catch (Exception sx) { System.err.println("[TripEndingScheduler] Overdue SMS failed: " + sx.getMessage()); }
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
        String userPhone = null;
        try { userPhone = userClient.getUserPhone(b.getUserId()); } catch (Exception ignored) {}
        String firstName = userClient.getUserName(b.getUserId());
        firstName = firstName != null ? firstName.split(" ")[0] : "there";

        VehicleDto vehicle  = vehicleClient.getVehicleById(b.getVehicleId());
        String vehicleName  = vehicle != null
            ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
            : "your vehicle";
        String dropoffTime  = b.getDropoffTime() != null ? b.getDropoffTime() : "End of day";
        String returnAddr   = "900 S Preston Rd Ste 50-331, Prosper, TX 75078";

        // 30-minute reminder (between 20-40 mins before)
        if (minsUntilEnd <= 40 && minsUntilEnd >= 20
                && !Boolean.TRUE.equals(b.getTripEnding1HrSent())) {
            emailService.sendRawEmail(userEmail,
                "🚨 30 Minutes Until Vehicle Return | MCR #"
                    + b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase(),
                buildUrgentHtml(b, vehicleName, dropoffTime, "30 minutes", "#b71c1c"));
            notificationService.notifyCustomer(b.getUserId(),
                "Trip ends in 30 minutes",
                "Please return " + vehicleName + " by " + dropoffTime,
                "TRIP", b.getId());
            b.setTripEnding1HrSent(true);
            b.setTripEndingNotificationSent(true);
            repo.save(b);
            if (userPhone != null && !userPhone.isBlank()) smsService.send(userPhone, "Hi " + firstName + ", MCR here — your vehicle is due back in 30 minutes. Return to 900 S Preston Rd, Prosper TX. Questions? (469) 215-5413");
            System.out.println("[TripEndingScheduler] Sent 30min reminder for " + b.getId());

        // 1-hour reminder (between 55-75 mins before)
        } else if (minsUntilEnd <= 75 && minsUntilEnd >= 45
                && !Boolean.TRUE.equals(b.getTripEnding1HrSent())) {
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
            if (userPhone != null && !userPhone.isBlank()) smsService.send(userPhone, "Hi " + firstName + ", MCR here — your vehicle is due back in 1 hour at " + dropoffTime + ". Return to 900 S Preston Rd, Prosper TX. Questions? (469) 215-5413");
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
            if (userPhone != null && !userPhone.isBlank()) smsService.send(userPhone, "Hi " + firstName + ", MCR here — your vehicle is due back today at " + dropoffTime + ". To extend your trip: drivemcr.com/dashboard");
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
            if (userPhone != null && !userPhone.isBlank()) smsService.send(userPhone,
                "Hi " + firstName + ", MCR here — your vehicle is due back tomorrow at " + dropoffTime
                + (("WEEKLY_SUBSCRIPTION".equals(b.getRentalType()) || b.getStripeSubscriptionId() != null) ? ". To extend: drivemcr.com/dashboard"
                : ". Tired of daily invoices? Switch to weekly auto-pay at drivemcr.com/dashboard!"));
            // Subscription upsell email for non-subscribers
            if (!"WEEKLY_SUBSCRIPTION".equals(b.getRentalType()) && b.getStripeSubscriptionId() == null && userEmail != null) {
                try {
                    double weeklyRate = (b.getCustomWeeklyRate() != null && b.getCustomWeeklyRate() > 0) ? b.getCustomWeeklyRate() : b.getDailyRate() * 7;
                    emailService.sendRawEmail(userEmail,
                        "Tip: Switch to weekly and never miss a payment | MCR",
                        "<div style='font-family:Arial;padding:20px;max-width:600px;'>"
                        + "<div style='background:#1565C0;padding:20px;text-align:center;'><h1 style='color:white;margin:0;'>MCR Car Rental</h1></div>"
                        + "<div style='padding:24px;'><h2 style='color:#1565C0;'>Skip daily invoices!</h2>"
                        + "<p>Hi " + firstName + "! Switch to weekly auto-pay at just <strong>$" + String.format("%.2f", weeklyRate) + "/week</strong> — charged automatically, no more daily reminders.</p>"
                        + "<div style='text-align:center;margin:20px 0;'><a href='https://drivemcr.com/dashboard' style='background:#F59E0B;color:#0f172a;padding:14px 32px;text-decoration:none;border-radius:8px;font-weight:bold;display:inline-block;'>Switch to Weekly →</a></div>"
                        + "</div></div>");
                } catch (Exception ignored) {}
            }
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
                vehicle by the time shown above.</p>
                <div style="text-align:center;margin:24px 0;">
                  <a href="https://drivemcr.com/dashboard"
                    style="background:#1565C0;color:white;padding:14px 32px;text-decoration:none;
                    border-radius:8px;font-weight:700;font-size:16px;display:inline-block;">
                    🔄 Extend My Trip →
                  </a>
                </div>
                <p style="color:#888;font-size:13px;text-align:center;">
                  Tap the button above to extend directly from your dashboard — no call needed.<br/>
                  Questions? <a href="tel:+14692155413" style="color:#1565C0;">(469) 215-5413</a>
                  or <a href="mailto:support@drivemcr.com" style="color:#1565C0;">support@drivemcr.com</a>
                </p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental · support@drivemcr.com
              </div>
            </div>""",
            color, color, timeLeft, vehicleName, shortId, timeLeft, color, dropoffTime);
    }
}
