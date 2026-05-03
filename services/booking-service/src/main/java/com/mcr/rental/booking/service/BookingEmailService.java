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

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("MMM dd, yyyy").withZone(ZoneId.of("America/Chicago"));

    // ── Booking Requested ──
    public void sendBookingRequested(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end,
                                      double grandTotal, double deposit) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#333;">Booking Request Received</h2>
                <p style="color:#555;font-size:16px;">
                  Your booking request has been received and is <strong>pending approval</strong>.
                  We will notify you once it has been reviewed.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;font-weight:bold;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Start Date</td><td style="padding:8px;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">End Date</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Total</td><td style="padding:8px;font-weight:bold;color:#1976d2;">$%.2f</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Deposit</td><td style="padding:8px;">$%.2f</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:#1976d2;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    View Booking
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, FMT.format(start), FMT.format(end),
                grandTotal, deposit, baseUrl, bookingId);
        sendEmail(toEmail, "Booking Request Received — MCR Car Rental", html);
    }

    // ── Booking Confirmed ──
    public void sendBookingConfirmed(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end,
                                      double grandTotal, double deposit) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#2e7d32;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#2e7d32;">✅ Booking Confirmed!</h2>
                <p style="color:#555;font-size:16px;">
                  Great news! Your booking has been <strong>confirmed</strong>.
                  Please review the details below and prepare for your rental.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;font-weight:bold;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Start Date</td><td style="padding:8px;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">End Date</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Total</td><td style="padding:8px;font-weight:bold;color:#2e7d32;">$%.2f</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Deposit</td><td style="padding:8px;">$%.2f</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:#2e7d32;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    View Booking Details
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, FMT.format(start), FMT.format(end),
                grandTotal, deposit, baseUrl, bookingId);
        sendEmail(toEmail, "✅ Booking Confirmed — MCR Car Rental", html);
    }

    // ── Booking Cancelled ──
    public void sendBookingCancelled(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#d32f2f;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#d32f2f;">Booking Cancelled</h2>
                <p style="color:#555;font-size:16px;">
                  Your booking has been <strong>cancelled</strong>. If you believe this is an error
                  or need assistance, please contact our support team.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Was Scheduled</td><td style="padding:8px;">%s → %s</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, FMT.format(start), FMT.format(end));
        sendEmail(toEmail, "Booking Cancelled — MCR Car Rental", html);
    }

    // ── Booking Rejected ──
    public void sendBookingRejected(String toEmail, String bookingId,
                                     String vehicleName, Instant start, Instant end) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#e65100;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#e65100;">Booking Request Declined</h2>
                <p style="color:#555;font-size:16px;">
                  Unfortunately your booking request has been <strong>declined</strong>.
                  Please contact us if you have questions or would like to request a different vehicle or dates.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Requested Dates</td><td style="padding:8px;">%s → %s</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s" style="background:#e65100;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    Browse Available Vehicles
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, FMT.format(start), FMT.format(end), baseUrl);
        sendEmail(toEmail, "Booking Request Declined — MCR Car Rental", html);
    }

    // ── Trip Started (Check-in Complete) ──
    public void sendTripStarted(String toEmail, String bookingId,
                                 String vehicleName, Instant endDate) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1976d2;">🚗 Your Trip Has Started!</h2>
                <p style="color:#555;font-size:16px;">
                  Check-in is complete. Enjoy your rental! Your vehicle is due back by
                  <strong>%s</strong>.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Return By</td><td style="padding:8px;font-weight:bold;color:#d32f2f;">%s</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:#1976d2;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    View Trip Details
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(FMT.format(endDate),
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, FMT.format(endDate), baseUrl, bookingId);
        sendEmail(toEmail, "🚗 Trip Started — MCR Car Rental", html);
    }

    // ── Trip Completed (Check-out Complete) ──
    public void sendTripCompleted(String toEmail, String bookingId, String vehicleName) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#2e7d32;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#2e7d32;">Trip Completed — Thank You!</h2>
                <p style="color:#555;font-size:16px;">
                  Your rental has been completed. Thank you for choosing MCR Car Rental!
                  We hope you had a great experience.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:#2e7d32;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    View Trip Summary
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, baseUrl, bookingId);
        sendEmail(toEmail, "Trip Completed — Thank You! MCR Car Rental", html);
    }

    // ── New Message ──
    public void sendNewMessage(String toEmail, String bookingId,
                                String senderName, String messageText) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#333;">New Message from %s</h2>
                <div style="background:white;border-left:4px solid #1976d2;border-radius:4px;
                     padding:16px;margin:16px 0;">
                  <p style="color:#555;font-size:15px;margin:0;">%s</p>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/bookings/%s/audit" style="background:#1976d2;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    Reply to Message
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(senderName, messageText, baseUrl, bookingId);
        sendEmail(toEmail, "New Message — MCR Car Rental Booking #" +
            bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(), html);
    }

    // ── Booking Extended ──
    public void sendBookingExtended(String toEmail, String bookingId,
                                     String vehicleName, Instant newEndDate, double additionalCost) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1976d2;">Booking Extended</h2>
                <p style="color:#555;font-size:16px;">
                  Your booking has been extended. Here are the updated details.
                </p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">New Return Date</td><td style="padding:8px;font-weight:bold;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Extension Cost</td><td style="padding:8px;font-weight:bold;color:#1976d2;">$%.2f</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase(),
                vehicleName, FMT.format(newEndDate), additionalCost);
        sendEmail(toEmail, "Booking Extended — MCR Car Rental", html);
    }

    // ── Shared send helper ──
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
