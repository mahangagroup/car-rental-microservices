package com.mcr.rental.booking.service;

import com.sendgrid.*;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class BookingEmailService {

    @Value("${sendgrid.api-key}")
    private String sendGridApiKey;

    @Value("${sendgrid.from-email}")
    private String fromEmail;

    @Value("${sendgrid.support-email:support@drivemcr.com}")
    private String supportEmail;

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("MMM dd, yyyy").withZone(ZoneId.of("America/Chicago"));

    // ── Booking Requested ──────────────────────────────────────────────────
    public void sendBookingRequested(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end,
                                      double grandTotal, double deposit) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = bookingHtml("📋 Booking Request Received", "#1976d2",
            "Your booking request has been received and is <strong>pending approval</strong>. We will notify you once reviewed.",
            bookingId, vehicleName, start, end, grandTotal, deposit);
        sendEmail(toEmail, "Booking Request Received — MCR Car Rental", html);
        // Admin notification
        sendEmail(supportEmail, "📋 New Booking Request #" + shortId + " — " + vehicleName,
            adminHtml("New Booking Request", toEmail, bookingId, vehicleName, start, end, grandTotal, deposit, "REQUESTED"));
    }

    // ── Booking Confirmed ──────────────────────────────────────────────────
    public void sendBookingConfirmed(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end,
                                      double grandTotal, double deposit) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = bookingHtml("✅ Booking Confirmed!", "#2e7d32",
            "Great news! Your booking has been <strong>confirmed</strong>. Please prepare for your rental.",
            bookingId, vehicleName, start, end, grandTotal, deposit);
        sendEmail(toEmail, "✅ Booking Confirmed — MCR Car Rental", html);
        sendEmail(supportEmail, "✅ Booking Confirmed #" + shortId + " — " + vehicleName,
            adminHtml("Booking Confirmed", toEmail, bookingId, vehicleName, start, end, grandTotal, deposit, "CONFIRMED"));
    }

    // ── Booking Cancelled ──────────────────────────────────────────────────
    public void sendBookingCancelled(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#d32f2f;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#d32f2f;">Booking Cancelled</h2>
                <p style="color:#555;">Your booking has been <strong>cancelled</strong>. Contact us if you need assistance.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Was Scheduled</td><td style="padding:8px;">%s → %s</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName, FMT.format(start), FMT.format(end));
        sendEmail(toEmail, "Booking Cancelled — MCR Car Rental", html);
        // Admin notification
        String adminHtml = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#d32f2f;padding:20px;text-align:center;">
                <h1 style="color:white;margin:0;">🚫 Booking Cancelled</h1>
              </div>
              <div style="padding:24px;background:#f9f9f9;">
                <table style="width:100%%;border-collapse:collapse;">
                  <tr><td style="padding:8px;color:#888;width:140px;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Customer</td><td style="padding:8px;">%s</td></tr>
                  <tr><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Was Scheduled</td><td style="padding:8px;">%s → %s</td></tr>
                </table>
                <div style="margin-top:16px;padding:12px;background:#fff3e0;border-radius:8px;">
                  <a href="%s/admin" style="color:#1976d2;">View in Admin Dashboard</a>
                </div>
              </div>
            </div>""".formatted(shortId, toEmail, vehicleName, FMT.format(start), FMT.format(end), baseUrl);
        sendEmail(supportEmail, "🚫 Booking Cancelled #" + shortId + " — " + vehicleName, adminHtml);
    }

    // ── Booking Rejected ───────────────────────────────────────────────────
    public void sendBookingRejected(String toEmail, String bookingId,
                                     String vehicleName, Instant start, Instant end) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#e65100;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#e65100;">Booking Request Declined</h2>
                <p style="color:#555;">Your booking request has been <strong>declined</strong>. Please contact us for assistance.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Requested</td><td style="padding:8px;">%s → %s</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s" style="background:#e65100;color:white;padding:12px 28px;text-decoration:none;border-radius:6px;font-weight:bold;">Browse Available Vehicles</a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName, FMT.format(start), FMT.format(end), baseUrl);
        sendEmail(toEmail, "Booking Request Declined — MCR Car Rental", html);
        sendEmail(supportEmail, "❌ Booking Rejected #" + shortId + " — " + vehicleName,
            adminHtml("Booking Rejected", toEmail, bookingId, vehicleName, start, end, 0, 0, "REJECTED"));
    }

    // ── Trip Started (Check-in) ────────────────────────────────────────────
    public void sendTripStarted(String toEmail, String bookingId,
                                 String vehicleName, Instant endDate) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1976d2;">🚗 Your Trip Has Started!</h2>
                <p style="color:#555;">Check-in complete. Enjoy your rental! Return by <strong>%s</strong>.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Return By</td><td style="padding:8px;font-weight:bold;color:#d32f2f;">%s</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(FMT.format(endDate), shortId, vehicleName, FMT.format(endDate));
        sendEmail(toEmail, "🚗 Trip Started — MCR Car Rental", html);
        // Admin notification
        String adminHtml = simpleAdminHtml("🚗 Trip Started", toEmail, bookingId, vehicleName,
            "Check-in complete. Vehicle is now on trip. Return expected: " + FMT.format(endDate));
        sendEmail(supportEmail, "🚗 Trip Started #" + shortId + " — " + vehicleName + " — Customer: " + toEmail, adminHtml);
    }

    // ── Trip Completed (Check-out) ─────────────────────────────────────────
    public void sendTripCompleted(String toEmail, String bookingId, String vehicleName) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#2e7d32;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#2e7d32;">Trip Completed — Thank You!</h2>
                <p style="color:#555;">Your rental has been completed. Thank you for choosing MCR Car Rental!</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName);
        sendEmail(toEmail, "Trip Completed — Thank You! MCR Car Rental", html);
        sendEmail(supportEmail, "✅ Trip Completed #" + shortId + " — " + vehicleName + " — Customer: " + toEmail,
            simpleAdminHtml("✅ Trip Completed", toEmail, bookingId, vehicleName, "Vehicle returned. Trip is complete."));
    }

    // ── New Message ────────────────────────────────────────────────────────
    public void sendNewMessage(String toEmail, String bookingId,
                                String senderName, String messageText) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#333;">New Message from %s</h2>
                <div style="background:white;border-left:4px solid #1976d2;border-radius:4px;padding:16px;margin:16px 0;">
                  <p style="color:#555;font-size:15px;margin:0;">%s</p>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:#1976d2;color:white;padding:12px 28px;text-decoration:none;border-radius:6px;font-weight:bold;">Reply to Message</a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(senderName, messageText, baseUrl, bookingId);
        sendEmail(toEmail, "New Message — MCR Car Rental Booking #" + shortId, html);
    }

    // ── Booking Extended ──────────────────────────────────────────────────
    public void sendBookingExtended(String toEmail, String bookingId,
                                     String vehicleName, Instant newEndDate, double additionalCost) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1976d2;">Booking Extended</h2>
                <p style="color:#555;">Your booking has been extended. Updated details below.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">New Return Date</td><td style="padding:8px;font-weight:bold;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Extension Cost</td><td style="padding:8px;font-weight:bold;color:#1976d2;">$%.2f</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName, FMT.format(newEndDate), additionalCost);
        sendEmail(toEmail, "Booking Extended — MCR Car Rental", html);
        // Admin notification
        String adminHtml = simpleAdminHtml("📅 Booking Extended", toEmail, bookingId, vehicleName,
            "New return date: " + FMT.format(newEndDate) + " | Extension cost: $" + String.format("%.2f", additionalCost));
        sendEmail(supportEmail, "📅 Booking Extended #" + shortId + " — " + vehicleName + " — Customer: " + toEmail, adminHtml);
    }

    // ── Helper: Standard booking email ────────────────────────────────────
    private String bookingHtml(String title, String color, String message,
                                String bookingId, String vehicleName,
                                Instant start, Instant end, double grandTotal, double deposit) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        return """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:%s;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:%s;">%s</h2>
                <p style="color:#555;font-size:16px;">%s</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;font-weight:bold;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Start Date</td><td style="padding:8px;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">End Date</td><td style="padding:8px;">%s</td></tr>
                    %s
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:%s;color:white;padding:12px 28px;text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">View Booking Details</a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(
                color, color, title, message, shortId, vehicleName,
                FMT.format(start), FMT.format(end),
                grandTotal > 0 ? "<tr><td style='padding:8px;color:#888;'>Total</td><td style='padding:8px;font-weight:bold;color:" + color + ";'>$" + String.format("%.2f", grandTotal) + "</td></tr><tr style='background:#f5f5f5;'><td style='padding:8px;color:#888;'>Deposit</td><td style='padding:8px;'>$" + String.format("%.2f", deposit) + "</td></tr>" : "",
                baseUrl, bookingId, color);
    }

    // ── Helper: Admin notification email ──────────────────────────────────
    private String adminHtml(String eventType, String customerEmail, String bookingId,
                              String vehicleName, Instant start, Instant end,
                              double grandTotal, double deposit, String status) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String statusColor = "CONFIRMED".equals(status) ? "#2e7d32" :
                             "REJECTED".equals(status) || "CANCELLED".equals(status) ? "#d32f2f" : "#e65100";
        return """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1a1a2e;padding:20px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Admin — %s</h1>
              </div>
              <div style="padding:24px;background:#f9f9f9;">
                <table style="width:100%%;border-collapse:collapse;">
                  <tr><td style="padding:8px;color:#888;width:140px;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Customer</td><td style="padding:8px;">%s</td></tr>
                  <tr><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Period</td><td style="padding:8px;">%s → %s</td></tr>
                  %s
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Status</td><td style="padding:8px;font-weight:bold;color:%s;">%s</td></tr>
                </table>
                <div style="margin-top:16px;text-align:center;">
                  <a href="%s/admin" style="background:#1976d2;color:white;padding:10px 24px;text-decoration:none;border-radius:6px;font-weight:bold;">Open Admin Dashboard</a>
                </div>
              </div>
            </div>""".formatted(
                eventType, shortId, customerEmail, vehicleName,
                FMT.format(start), FMT.format(end),
                grandTotal > 0 ? "<tr><td style='padding:8px;color:#888;'>Total</td><td style='padding:8px;font-weight:bold;color:#1976d2;'>$" + String.format("%.2f", grandTotal) + "</td></tr><tr style='background:#eee;'><td style='padding:8px;color:#888;'>Deposit</td><td style='padding:8px;'>$" + String.format("%.2f", deposit) + "</td></tr>" : "",
                statusColor, status, baseUrl);
    }

    // ── Helper: Simple admin notification ─────────────────────────────────
    private String simpleAdminHtml(String eventType, String customerEmail,
                                    String bookingId, String vehicleName, String details) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        return """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1a1a2e;padding:20px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Admin — %s</h1>
              </div>
              <div style="padding:24px;background:#f9f9f9;">
                <table style="width:100%%;border-collapse:collapse;">
                  <tr><td style="padding:8px;color:#888;width:140px;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Customer</td><td style="padding:8px;">%s</td></tr>
                  <tr><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Details</td><td style="padding:8px;">%s</td></tr>
                </table>
                <div style="margin-top:16px;text-align:center;">
                  <a href="%s/admin" style="background:#1976d2;color:white;padding:10px 24px;text-decoration:none;border-radius:6px;font-weight:bold;">Open Admin Dashboard</a>
                </div>
              </div>
            </div>""".formatted(eventType, shortId, customerEmail, vehicleName, details, baseUrl);
    }

    // ── Shared send helper ─────────────────────────────────────────────────
    private void sendEmail(String toEmail, String subject, String htmlContent) {
        if (toEmail == null || toEmail.isBlank()) return;
        Email from      = new Email(fromEmail, "MCR Car Rental");
        Email to        = new Email(toEmail);
        Content content = new Content("text/html", htmlContent);
        Mail mail       = new Mail(from, subject, to, content);
        SendGrid sg     = new SendGrid(sendGridApiKey);
        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            Response response = sg.api(request);
            System.out.println("BookingEmail [" + subject + "] status: " + response.getStatusCode());
        } catch (IOException e) {
            System.err.println("Failed to send booking email: " + e.getMessage());
        }
    }
}
