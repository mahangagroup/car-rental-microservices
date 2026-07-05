package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.Duration;
import java.util.List;

@Component
public class ExtensionPaymentScheduler {

    private final BookingRepository    repo;
    private final BookingEmailService  emailService;
    private final UserClient           userClient;
    private final VehicleClient        vehicleClient;

    public ExtensionPaymentScheduler(BookingRepository repo,
                                      BookingEmailService emailService,
                                      UserClient userClient,
                                      VehicleClient vehicleClient) {
        this.repo         = repo;
        this.emailService = emailService;
        this.userClient   = userClient;
        this.vehicleClient = vehicleClient;
    }

    // Runs every 30 minutes
    @Scheduled(initialDelay = 120000, fixedDelay = 1800000)
    public void checkExtensionPayments() {
        Instant now = Instant.now();
        List<Booking> pending = repo.findAll().stream()
            .filter(b -> "PENDING_PAYMENT".equals(b.getExtensionPaymentStatus())
                      || "PENDING_CASH".equals(b.getExtensionPaymentStatus()))
            .toList();

        for (Booking b : pending) {
            try {
                processExtension(b, now);
            } catch (Exception e) {
                System.err.println("[ExtensionScheduler] Error for booking "
                    + b.getId() + ": " + e.getMessage());
            }
        }

        if (!pending.isEmpty()) {
            System.out.println("[ExtensionScheduler] Processed " + pending.size()
                + " pending extension(s)");
        }
    }

    private void processExtension(Booking b, Instant now) {
        Instant originalEnd = b.getEndDate();
        if (originalEnd == null) return;

        long hoursOverdue = Duration.between(originalEnd, now).toHours();
        String userEmail  = userClient.getUserEmail(b.getUserId());
        String userName   = userClient.getUserName(b.getUserId());
        VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
        String vehicleName = vehicle != null ? vehicle.getMake() + " " + vehicle.getModel() : "your vehicle";
        String paymentUrl  = "https://drivemcr.com/pay-extension/" + b.getId();
        double total       = b.getPendingExtensionTotal();

        if (hoursOverdue >= 24 && !"ESCALATED".equals(b.getExtensionPaymentStatus())) {
            // 24hr — admin escalation + auto-apply deposit or mark balance due
            handleEscalation(b, now, userEmail, userName, vehicleName, total, vehicle);

        } else if (hoursOverdue >= 6 && !Boolean.TRUE.equals(b.getExtensionReminder2Sent())) {
            // 6hr — second reminder: deposit will be applied in 2 hours
            sendReminder(b, userEmail, userName, vehicleName, paymentUrl, total, 2);
            b.setExtensionReminder2Sent(true);
            repo.save(b);
            // Notify admin too
            String shortId2 = b.getId().substring(Math.max(0, b.getId().length()-8)).toUpperCase();
            emailService.sendRawEmail("support@drivemcr.com",
                "⚠️ Extension Payment Still Unpaid — #" + shortId2 + " (6hrs overdue)",
                "<div style='font-family:Arial;padding:20px;'>" +
                "<h2 style='color:#e65100;'>⚠️ Extension Payment 6hrs Overdue</h2>" +
                "<p>Customer <strong>" + (userName != null ? userName : "N/A") + "</strong> " +
                "has not paid their extension of <strong>$" + String.format("%.2f", total) + "</strong> " +
                "for booking <strong>#" + shortId2 + "</strong>.</p>" +
                "<p>Phone: " + (userClient.getUserPhone(b.getUserId()) != null ? userClient.getUserPhone(b.getUserId()) : "N/A") + "</p>" +
                "<p>A final notice has been sent to the customer. If no payment in 18hrs, booking will be escalated.</p>" +
                "<a href='https://drivemcr.com/admin/bookings/" + b.getId() + "' style='background:#e65100;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Booking</a>" +
                "</div>");
            System.out.println("[ExtensionScheduler] Sent 6hr reminder for " + b.getId());

        } else if (hoursOverdue >= 2 && !Boolean.TRUE.equals(b.getExtensionReminder1Sent())) {
            // 2hr — first reminder
            sendReminder(b, userEmail, userName, vehicleName, paymentUrl, total, 1);
            b.setExtensionReminder1Sent(true);
            repo.save(b);
            System.out.println("[ExtensionScheduler] Sent 2hr reminder for " + b.getId());
        }
    }

    private void sendReminder(Booking b, String toEmail, String userName,
                               String vehicleName, String paymentUrl,
                               double total, int reminderNum) {
        String shortId  = b.getId().substring(Math.max(0, b.getId().length() - 8)).toUpperCase();
        String urgency  = reminderNum == 1
            ? "Please complete your extension payment immediately to keep your booking active."
            : "⚠️ This is your final notice. Failure to pay may result in your booking being flagged and the vehicle being recalled.";
        String subject  = reminderNum == 1
            ? "⏰ Action Required: Extension Payment Pending — MCR #" + shortId
            : "🚨 Final Notice: Extension Payment Due — MCR #" + shortId;

        String html = String.format("""
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:%s;">%s Trip Extension Payment</h2>
                <p>Hi %s,</p>
                <p>%s</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking</td>
                        <td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td>
                        <td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Amount Due</td>
                        <td style="padding:8px;font-weight:bold;color:#c62828;">$%.2f</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s" style="background:#1976d2;color:white;padding:14px 32px;
                    border-radius:8px;text-decoration:none;font-weight:bold;font-size:16px;">
                    Pay Now →
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental · support@drivemcr.com
              </div>
            </div>""",
            reminderNum == 1 ? "#ed6c02" : "#c62828",
            reminderNum == 1 ? "⏰ Reminder:" : "🚨 Final Notice:",
            userName != null ? userName : "there",
            urgency, shortId, vehicleName, total, paymentUrl);

        emailService.sendRawEmail(toEmail, subject, html);
    }

    private void handleEscalation(Booking b, Instant now, String userEmail,
                                   String userName, String vehicleName, double total,
                                   com.mcr.rental.booking.client.VehicleDto vehicle) {
        String shortId = b.getId().substring(Math.max(0, b.getId().length() - 8)).toUpperCase();

        // Check deposit — for customers with no deposit just escalate
        double deposit = b.getDepositAmount();
        if (deposit <= 0) {
            // No deposit — mark balance due and alert admin urgently
            b.setExtensionPaymentStatus("BALANCE_DUE");
            repo.save(b);
            emailService.sendRawEmail("support@drivemcr.com",
                "🚨 URGENT: Extension Payment 24hrs Overdue — #" + shortId,
                "<div style='font-family:Arial;padding:20px;'>" +
                "<h2 style='color:#c62828;'>🚨 URGENT — No Deposit, Payment Overdue 24hrs</h2>" +
                "<p>Booking <strong>#" + shortId + "</strong> (" + vehicleName + ") has an unpaid extension of " +
                "<strong>$" + String.format("%.2f", total) + "</strong> that is 24+ hours overdue.</p>" +
                "<p><strong>No security deposit on file.</strong> Contact customer immediately.</p>" +
                "<p>Customer: " + (userName != null ? userName : "Unknown") + " | " + userEmail + "</p>" +
                "<p>Phone: " + (userClient.getUserPhone(b.getUserId()) != null ? userClient.getUserPhone(b.getUserId()) : "N/A") + "</p>" +
                "<div style='background:#ffebee;padding:12px;border-radius:6px;margin:12px 0;border:1px solid #ffcdd2;'>" +
                "<p style='margin:0;color:#c62828;'><strong>Recommended actions:</strong><br>" +
                "1. Call/text customer immediately<br>" +
                "2. Request payment via CashApp/card<br>" +
                "3. If no response, prepare to retrieve vehicle</p>" +
                "</div>" +
                "<a href='https://drivemcr.com/admin/bookings/" + b.getId() + "' style='background:#c62828;color:white;padding:12px 24px;text-decoration:none;border-radius:6px;display:inline-block;'>View Booking →</a>" +
                "</div>");
            // Also send final warning to customer
            if (userEmail != null && !userEmail.isBlank()) {
                emailService.sendRawEmail(userEmail,
                    "🚨 Urgent: Extension Payment Required — MCR #" + shortId,
                    "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
                    "<div style='background:#c62828;padding:24px;text-align:center;'>" +
                    "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
                    "<div style='padding:32px;background:#f9f9f9;'>" +
                    "<h2 style='color:#c62828;margin-top:0;'>🚨 Urgent Payment Required</h2>" +
                    "<p>Hi " + (userName != null ? userName.split(" ")[0] : "there") + ",</p>" +
                    "<p>Your extension payment of <strong>$" + String.format("%.2f", total) + "</strong> " +
                    "for booking <strong>#" + shortId + "</strong> is now <strong>24 hours overdue</strong>.</p>" +
                    "<p>Please pay immediately to avoid your booking being cancelled and the vehicle being recalled.</p>" +
                    "<div style='text-align:center;margin:24px 0;'>" +
                    "<a href='" + "https://drivemcr.com/pay-extension/" + b.getId() + "' " +
                    "style='background:#c62828;color:white;padding:16px 32px;text-decoration:none;" +
                    "border-radius:8px;font-weight:700;font-size:18px;display:inline-block;'>Pay $" +
                    String.format("%.2f", total) + " Now →</a></div>" +
                    "<p style='color:#666;font-size:14px;'>Contact us immediately: " +
                    "<a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p>" +
                    "</div></div>");
            }
            return;
        }
        if (deposit >= total && total > 0) {
            // Enough deposit — auto-confirm extension
            try {
                java.time.Instant newEnd = java.time.Instant.parse(b.getPendingExtensionEndDate());
                java.time.Instant currentEnd = b.getEndDate();
                int addDays = (int) java.time.Duration.between(currentEnd, newEnd).toDays();

                com.mcr.rental.booking.model.BookingExtension ext =
                    new com.mcr.rental.booking.model.BookingExtension(
                        currentEnd, newEnd, addDays,
                        b.getPendingExtensionCost(), b.getPendingExtensionTax(),
                        b.getPendingExtensionTotal(), "SCHEDULER", (String) null);
                ext.setPaymentMethod("DEPOSIT");
                b.getExtensions().add(ext);
                b.setEndDate(newEnd);
                b.setRentalDays(b.getRentalDays() + addDays);
                b.setTotalPrice(b.getTotalPrice() + b.getPendingExtensionCost());
                b.setTaxAmount(b.getTaxAmount() + b.getPendingExtensionTax());
                b.setGrandTotal(b.getGrandTotal() + b.getPendingExtensionTotal());
                b.setDepositAmount(Math.max(0, deposit - total));

                b.setExtensionPaymentStatus("PAID_DEPOSIT");
                b.setTripEndingNotificationSent(false);
                b.setTripEnding4HrSent(false);
                b.setTripEnding1HrSent(false);
                b.setExtensionAmountDue(0);
                b.setPendingExtensionEndDate(null);
                b.setPendingExtensionCost(0);
                b.setPendingExtensionTax(0);
                b.setPendingExtensionTotal(0);
                repo.save(b);

                // Send updated contract email via sendBookingExtended
                String userPhone = userClient.getUserPhone(b.getUserId());
                emailService.sendBookingExtended(
                    userEmail, b.getId(), vehicleName, b.getEndDate(), total,
                    userName, userPhone,
                    vehicle != null ? vehicle.getMake() : "",
                    vehicle != null ? vehicle.getModel() : "",
                    vehicle != null ? vehicle.getYear() : 0,
                    b);
                System.out.println("[ExtensionScheduler] Auto-applied deposit for " + b.getId());

            } catch (Exception e) {
                System.err.println("[ExtensionScheduler] Failed to auto-apply deposit: " + e.getMessage());
            }
        } else {
            // Insufficient deposit — mark as BALANCE_DUE and alert admin
            b.setExtensionPaymentStatus("BALANCE_DUE");
            repo.save(b);

            // Admin alert
            emailService.sendRawEmail("support@drivemcr.com",
                "🚨 Extension Payment Overdue — #" + shortId,
                String.format("""
                    <div style="font-family:Arial,sans-serif;padding:20px;">
                      <h2 style="color:#c62828;">🚨 Extension Payment Overdue</h2>
                      <p>Booking <strong>#%s</strong> (%s) has an unpaid extension of
                      <strong>$%.2f</strong> that is 24+ hours overdue.</p>
                      <p>Deposit on file: <strong>$%.2f</strong> (insufficient to cover extension).</p>
                      <p>Customer: %s (%s)</p>
                      <p><strong>Action required:</strong> Contact customer directly or collect on return.</p>
                    </div>""",
                    shortId, vehicleName, total, deposit,
                    userName != null ? userName : "Unknown", userEmail));
            System.out.println("[ExtensionScheduler] Escalated to admin for " + b.getId());
        }

        b.setExtensionReminder2Sent(true);
        repo.save(b);
    }
}
