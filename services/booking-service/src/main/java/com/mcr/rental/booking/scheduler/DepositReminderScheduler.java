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
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Sends deposit payment reminders for REQUESTED bookings that haven't paid yet.
 * Schedule:
 *   - 48hrs before trip: first reminder
 *   - 24hrs before trip: second reminder + admin alert
 *   - 12hrs before trip: final warning — auto-cancel if unpaid
 */
@Component
public class DepositReminderScheduler {

    private final BookingRepository   repo;
    private final BookingEmailService emailService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;

    public DepositReminderScheduler(BookingRepository repo,
                                     BookingEmailService emailService,
                                     UserClient userClient,
                                     VehicleClient vehicleClient) {
        this.repo          = repo;
        this.emailService  = emailService;
        this.userClient    = userClient;
        this.vehicleClient = vehicleClient;
    }

    // Runs every hour
    @Scheduled(initialDelay = 90000, fixedDelay = 3600000)
    public void checkPendingDeposits() {
        Instant now = Instant.now();

        List<Booking> pending = repo.findAll().stream()
            .filter(b -> "REQUESTED".equals(b.getStatus()))
            .filter(b -> b.getStartDate() != null)
            .filter(b -> b.getStartDate().isAfter(now)) // trip hasn't started
            .toList();

        for (Booking b : pending) {
            try {
                processPendingBooking(b, now);
            } catch (Exception e) {
                System.err.println("[DepositReminderScheduler] Error for "
                    + b.getId() + ": " + e.getMessage());
            }
        }

        if (!pending.isEmpty()) {
            System.out.println("[DepositReminderScheduler] Checked "
                + pending.size() + " pending booking(s)");
        }
    }

    private void processPendingBooking(Booking b, Instant now) {
        // Use CST for accurate local time calculation
        java.time.ZoneId cst = java.time.ZoneId.of("America/Chicago");
        java.time.LocalDateTime nowCst   = java.time.LocalDateTime.ofInstant(now, cst);
        java.time.LocalDateTime startCst = java.time.LocalDateTime.ofInstant(b.getStartDate(), cst);
        long hoursUntilTrip = ChronoUnit.HOURS.between(nowCst, startCst);
        String userEmail    = userClient.getUserEmail(b.getUserId());
        String userName     = userClient.getUserName(b.getUserId());
        if (userEmail == null || userEmail.isBlank()) return;

        VehicleDto vehicle  = vehicleClient.getVehicleById(b.getVehicleId());
        String vehicleName  = vehicle != null
            ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
            : "your reserved vehicle";
        String shortId      = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
        String payUrl       = "https://drivemcr.com/pay/" + b.getId();
        double deposit      = b.getDepositAmount();

        // 0hrs — auto-cancel at pickup time
        if (hoursUntilTrip <= 0 && Boolean.TRUE.equals(b.getDepositFinalNoticeSent()) && "REQUESTED".equals(b.getStatus())) {
            // Cancel the booking
            b.setStatus("CANCELLED");
            repo.save(b);

            // Notify customer
            emailService.sendRawEmail(userEmail,
                "❌ Booking Cancelled — No Payment Received | MCR #" + shortId,
                buildCancelHtml(shortId, vehicleName, userName, deposit));

            // Alert admin
            emailService.sendRawEmail("support@drivemcr.com",
                "🚨 Booking Auto-Cancelled — No Deposit | #" + shortId,
                String.format("""
                    <div style="font-family:Arial,sans-serif;padding:20px;">
                      <h2 style="color:#c62828;">🚨 Booking Auto-Cancelled</h2>
                      <p>Booking <strong>#%s</strong> for <strong>%s</strong>
                      was automatically cancelled because the deposit of
                      <strong>$%.2f</strong> was not paid within 12 hours of the trip start.</p>
                      <p>Customer: %s (%s)</p>
                      <p>Trip was scheduled to start: %s</p>
                      <p>The vehicle is now available for other bookings.</p>
                    </div>""",
                    shortId, vehicleName, deposit, userName, userEmail,
                    b.getStartDate().toString()));

            System.out.println("[DepositReminderScheduler] Auto-cancelled booking " + b.getId());

        // 24hrs — second reminder + admin alert
        } else if (hoursUntilTrip <= 2 && hoursUntilTrip > 0
                && !Boolean.TRUE.equals(b.getDepositFinalNoticeSent())) {
            // 2hr final notice
            emailService.sendRawEmail(userEmail,
                "\uD83D\uDEA8 Final Notice: Pay Now or Booking Cancelled | MCR #" + shortId,
                buildReminderHtml(shortId, vehicleName, userName, deposit, payUrl, hoursUntilTrip, true));
            emailService.sendRawEmail("support@drivemcr.com",
                "\uD83D\uDEA8 Final Notice Sent #" + shortId + " — " + vehicleName,
                "<div style=\"font-family:Arial\">Final deposit notice sent for #" + shortId + ". Auto-cancel at pickup if unpaid. Customer: " + userName + " (" + userEmail + ")</div>");
            b.setDepositFinalNoticeSent(true);
            repo.save(b);
            System.out.println("[DepositReminderScheduler] Sent 2hr final notice for " + b.getId());

        } else if (hoursUntilTrip <= 24 && hoursUntilTrip > 2
                && !Boolean.TRUE.equals(b.getDepositReminder2Sent())) {
            emailService.sendRawEmail(userEmail,
                "⚠️ Action Required: Pay Deposit to Confirm Your Booking | MCR #" + shortId,
                buildReminderHtml(shortId, vehicleName, userName, deposit, payUrl,
                    hoursUntilTrip, true));

            // Admin alert
            emailService.sendRawEmail("support@drivemcr.com",
                "⚠️ Deposit Unpaid 24hrs Before Trip — #" + shortId,
                String.format("""
                    <div style="font-family:Arial,sans-serif;padding:20px;">
                      <h2 style="color:#ed6c02;">⚠️ Deposit Still Unpaid</h2>
                      <p>Booking <strong>#%s</strong> (%s) starts in ~24 hours
                      but the deposit of <strong>$%.2f</strong> has not been paid.</p>
                      <p>Customer: %s (%s)</p>
                      <p><strong>Booking will auto-cancel in 12 hours if unpaid.</strong></p>
                    </div>""",
                    shortId, vehicleName, deposit, userName, userEmail));

            b.setDepositReminder2Sent(true);
            repo.save(b);
            System.out.println("[DepositReminderScheduler] Sent 24hr reminder for " + b.getId());

        // 48hrs — first reminder
        } else if (hoursUntilTrip <= 48 && hoursUntilTrip > 24
                && !Boolean.TRUE.equals(b.getDepositReminder1Sent())) {
            emailService.sendRawEmail(userEmail,
                "📅 Reminder: Complete Payment to Secure Your Booking | MCR #" + shortId,
                buildReminderHtml(shortId, vehicleName, userName, deposit, payUrl,
                    hoursUntilTrip, false));

            b.setDepositReminder1Sent(true);
            repo.save(b);
            System.out.println("[DepositReminderScheduler] Sent 48hr reminder for " + b.getId());
        }
    }

    private String buildReminderHtml(String shortId, String vehicleName, String userName,
                                      double deposit, String payUrl,
                                      long hoursUntilTrip, boolean urgent) {
        String color   = urgent ? "#c62828" : "#1976d2";
        String heading = urgent
            ? "⚠️ Your booking will be cancelled in 12 hours if unpaid"
            : "📅 Complete your deposit to confirm your booking";
        String urgencyMsg = urgent
            ? "<div style=\"background:#fff3cd;border-radius:8px;padding:14px;margin:16px 0;"
              + "border-left:4px solid #ffc107;\">"
              + "<strong>⚠️ Important:</strong> Your booking will be automatically cancelled "
              + "if the deposit is not paid within the next 12 hours.</div>"
            : "";

        return String.format("""
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:%s;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:%s;">%s</h2>
                <p>Hi %s,</p>
                <p>Your booking for <strong>%s</strong> (Booking <strong>#%s</strong>)
                is coming up in approximately <strong>%d hours</strong>.</p>
                <p>To confirm your booking, please complete your deposit payment of
                <strong>$%.2f</strong>.</p>
                %s
                <div style="text-align:center;margin:28px 0;">
                  <a href="%s" style="background:%s;color:white;padding:16px 40px;
                    border-radius:8px;text-decoration:none;font-weight:bold;font-size:16px;">
                    Pay Deposit Now →
                  </a>
                </div>
                <p style="color:#888;font-size:13px;text-align:center;">
                  Questions? Call us at (469) 215-5413 or email support@drivemcr.com
                </p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental
              </div>
            </div>""",
            color, color, heading,
            userName != null ? userName : "there",
            vehicleName, shortId, hoursUntilTrip, deposit,
            urgencyMsg, payUrl, color);
    }

    private String buildCancelHtml(String shortId, String vehicleName,
                                    String userName, double deposit) {
        return String.format("""
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#c62828;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#c62828;">❌ Booking Cancelled</h2>
                <p>Hi %s,</p>
                <p>Unfortunately, your booking for <strong>%s</strong>
                (Booking <strong>#%s</strong>) has been cancelled because the
                required deposit of <strong>$%.2f</strong> was not received.</p>
                <p>If you'd still like to rent a vehicle, please visit
                <a href="https://drivemcr.com">drivemcr.com</a> to make a new booking.</p>
                <p>Questions? Contact us at (469) 215-5413 or support@drivemcr.com</p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental
              </div>
            </div>""",
            userName != null ? userName : "there",
            vehicleName, shortId, deposit);
    }
}
