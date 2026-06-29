package com.mcr.rental.booking.service;

import com.sendgrid.*;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;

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

    private final RentalContractService contractService;

    public BookingEmailService(RentalContractService contractService) {
        this.contractService = contractService;
    }

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("MMM dd, yyyy").withZone(ZoneId.of("America/Chicago"));

    // ── Booking Requested ──────────────────────────────────────────────────
    public void sendBookingRequested(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end,
                                      double grandTotal, double deposit) {
        String shortId = shortId(bookingId);
        String html = bookingHtml("📋 Booking Request Received", "#1976d2",
            "Your booking request has been received and is <strong>pending approval</strong>. We will notify you once reviewed.",
            bookingId, vehicleName, start, end, grandTotal, deposit);
        sendEmail(toEmail, "Booking Request Received — MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail, "📋 New Booking Request #" + shortId + " — " + vehicleName,
            adminHtml("New Booking Request", toEmail, bookingId, vehicleName, start, end, grandTotal, deposit, "REQUESTED"), null, null);
    }

    // ── Booking Confirmed — attaches contract ──────────────────────────────
    public void sendBookingConfirmed(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end,
                                      double grandTotal, double deposit,
                                      String customerName, String customerPhone,
                                      String vehicleMake, String vehicleModel, int vehicleYear,
                                      com.mcr.rental.booking.model.Booking booking) {
        String shortId = shortId(bookingId);
        String html = bookingHtml("✅ Booking Confirmed!", "#2e7d32",
            "Great news! Your booking has been <strong>confirmed</strong>. Please find your rental contract attached.",
            bookingId, vehicleName, start, end, grandTotal, deposit);

        String contractHtml    = contractService.generateContract(booking, customerName, toEmail,
            customerPhone, vehicleMake, vehicleModel, vehicleYear, null);
        byte[] contractPdfBytes = htmlToPdf(contractHtml);
        String contractBase64  = contractPdfBytes != null
            ? Base64.getEncoder().encodeToString(contractPdfBytes)
            : Base64.getEncoder().encodeToString(contractHtml.getBytes(StandardCharsets.UTF_8));
        String contractFilename = contractPdfBytes != null
            ? "MCR_Rental_Contract_" + shortId + ".pdf"
            : "MCR_Rental_Contract_" + shortId + ".html";

        sendEmail(toEmail,     "✅ Booking Confirmed — MCR Car Rental #" + shortId, html, contractBase64, contractFilename);
        sendEmail(supportEmail,"✅ Booking Confirmed #" + shortId + " — " + vehicleName,
            adminHtml("Booking Confirmed", toEmail, bookingId, vehicleName, start, end, grandTotal, deposit, "CONFIRMED"),
            contractBase64, contractFilename);
    }

    // ── Booking Cancelled ──────────────────────────────────────────────────
    public void sendBookingCancelled(String toEmail, String bookingId,
                                      String vehicleName, Instant start, Instant end) {
        String shortId = shortId(bookingId);
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#d32f2f;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#d32f2f;">Booking Cancelled</h2>
                <p style="color:#555;">Your booking has been <strong>cancelled</strong>.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Was Scheduled</td><td style="padding:8px;">%s → %s</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="https://drivemcr.com/pay-extension/%s" style="background:#1976d2;color:white;padding:14px 32px;border-radius:8px;text-decoration:none;font-weight:bold;font-size:16px;">
                    Choose Payment Method →
                  </a>
                </div>
                <p style="color:#888;font-size:13px;text-align:center;">Pay by card, use your deposit, or pay cash to confirm your extension.</p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName, FMT.format(start), FMT.format(end));
        sendEmail(toEmail,     "Booking Cancelled — MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail,"🚫 Booking Cancelled #" + shortId + " — " + vehicleName,
            simpleAdminHtml("🚫 Booking Cancelled", toEmail, bookingId, vehicleName,
                "Was scheduled: " + FMT.format(start) + " → " + FMT.format(end)), null, null);
    }

    // ── Booking Rejected ───────────────────────────────────────────────────
    public void sendBookingRejected(String toEmail, String bookingId,
                                     String vehicleName, Instant start, Instant end) {
        String shortId = shortId(bookingId);
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#e65100;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#e65100;">Booking Request Declined</h2>
                <p style="color:#555;">Your booking request has been <strong>declined</strong>.</p>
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
        sendEmail(toEmail,     "Booking Request Declined — MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail,"❌ Booking Rejected #" + shortId + " — " + vehicleName,
            adminHtml("Booking Rejected", toEmail, bookingId, vehicleName, start, end, 0, 0, "REJECTED"), null, null);
    }

    // ── Trip Started ───────────────────────────────────────────────────────
    public void sendTripStarted(String toEmail, String bookingId,
                                 String vehicleName, Instant endDate) {
        String shortId = shortId(bookingId);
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
        sendEmail(toEmail,     "🚗 Trip Started — MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail,"🚗 Trip Started #" + shortId + " — " + vehicleName,
            simpleAdminHtml("🚗 Trip Started", toEmail, bookingId, vehicleName,
                "Return expected: " + FMT.format(endDate)), null, null);
    }


    // ── Trip Ending Soon (24hr reminder) ────────────────────────────────────
    public void sendTripEndingSoon(String toEmail, String bookingId,
                                    String vehicleName, Instant endDate,
                                    String dropoffLocation, String dropoffTime) {
        String shortId = shortId(bookingId);
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#f57c00;">⏰ Your Trip Ends Tomorrow</h2>
                <p style="color:#555;">Just a friendly reminder — your rental period is ending soon. Please plan to return the vehicle on time to avoid late fees.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Return By</td><td style="padding:8px;font-weight:bold;color:#d32f2f;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Drop-off Location</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Drop-off Time</td><td style="padding:8px;">%s</td></tr>
                  </table>
                </div>
                <p style="color:#555;">Need more time? You can extend your trip directly from your dashboard if the vehicle is available.</p>
                <div style="text-align:center;margin:24px 0;">
                  <a href="https://drivemcr.com/dashboard" style="background:#1976d2;color:white;padding:12px 28px;border-radius:6px;text-decoration:none;font-weight:bold;">View My Booking</a>
                </div>
                <p style="color:#888;font-size:13px;">Questions? Contact us at support@drivemcr.com.</p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName, FMT.format(endDate),
                dropoffLocation, dropoffTime);
        sendEmail(toEmail, "⏰ Trip Ending Tomorrow — MCR Car Rental #" + shortId, html, null, null);
    }

    // ── Trip Completed ─────────────────────────────────────────────────────
    public void sendTripCompleted(String toEmail, String bookingId, String vehicleName) {
        String shortId = shortId(bookingId);
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#2e7d32;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#2e7d32;">Trip Completed — Thank You!</h2>
                <p style="color:#555;">Your rental is complete. Deposit refunded within 5-7 business days after inspection.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                  </table>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName);
        sendEmail(toEmail,     "Trip Completed — Thank You! MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail,"✅ Trip Completed #" + shortId + " — " + vehicleName,
            simpleAdminHtml("✅ Trip Completed", toEmail, bookingId, vehicleName, "Vehicle returned."), null, null);
    }

    // ── Booking Extended — attaches updated contract ───────────────────────
    public void sendBookingExtended(String toEmail, String bookingId,
                                     String vehicleName, Instant newEndDate, double additionalCost,
                                     String customerName, String customerPhone,
                                     String vehicleMake, String vehicleModel, int vehicleYear,
                                     com.mcr.rental.booking.model.Booking booking) {
        String shortId = shortId(bookingId);
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1976d2;">📅 Trip Extension Request</h2>
                <p style="color:#555;">Your trip has been approved for extension. Please select your payment method to confirm.</p>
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
            </div>""".formatted(shortId, vehicleName, FMT.format(newEndDate), additionalCost, bookingId);

        String contractHtml    = contractService.generateContract(booking, customerName, toEmail,
            customerPhone, vehicleMake, vehicleModel, vehicleYear, null);
        String contractBase64  = Base64.getEncoder()
            .encodeToString(contractHtml.getBytes(StandardCharsets.UTF_8));
        String contractFilename = "MCR_Rental_Contract_UPDATED_" + shortId + ".html";

        sendEmail(toEmail,     "📅 Booking Extended — MCR Car Rental #" + shortId, html, contractBase64, contractFilename);
        sendEmail(supportEmail,"📅 Booking Extended #" + shortId + " — " + vehicleName,
            simpleAdminHtml("📅 Booking Extended", toEmail, bookingId, vehicleName,
                "New return: " + FMT.format(newEndDate) + " | Cost: $" + String.format("%.2f", additionalCost)),
            contractBase64, contractFilename);
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private String shortId(String id) {
        return id.substring(Math.max(0, id.length() - 8)).toUpperCase();
    }

    private String bookingHtml(String title, String color, String message,
                                String bookingId, String vehicleName,
                                Instant start, Instant end, double grandTotal, double deposit) {
        String shortId = shortId(bookingId);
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
                    <tr><td style="padding:8px;color:#888;">Total</td><td style="padding:8px;font-weight:bold;color:%s;">$%.2f</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Deposit</td><td style="padding:8px;">$%.2f</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s" style="background:%s;color:white;padding:12px 28px;text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">View Booking</a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(color, color, title, message, shortId, vehicleName,
                FMT.format(start), FMT.format(end), color, grandTotal, deposit, baseUrl, color);
    }

    private String adminHtml(String eventType, String customerEmail, String bookingId,
                              String vehicleName, Instant start, Instant end,
                              double grandTotal, double deposit, String status) {
        String shortId     = shortId(bookingId);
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
                  <tr><td style="padding:8px;color:#888;">Total</td><td style="padding:8px;font-weight:bold;color:#1976d2;">$%.2f</td></tr>
                  <tr style="background:#eee;"><td style="padding:8px;color:#888;">Deposit</td><td style="padding:8px;">$%.2f</td></tr>
                  <tr><td style="padding:8px;color:#888;">Status</td><td style="padding:8px;font-weight:bold;color:%s;">%s</td></tr>
                </table>
                <div style="margin-top:16px;text-align:center;">
                  <a href="%s/admin" style="background:#1976d2;color:white;padding:10px 24px;text-decoration:none;border-radius:6px;font-weight:bold;">Open Admin Dashboard</a>
                </div>
              </div>
            </div>""".formatted(eventType, shortId, customerEmail, vehicleName,
                FMT.format(start), FMT.format(end), grandTotal, deposit, statusColor, status, baseUrl);
    }

    private String simpleAdminHtml(String eventType, String customerEmail,
                                    String bookingId, String vehicleName, String details) {
        String shortId = shortId(bookingId);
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


    // ── DL Review Required — notifies admin + confirms to customer ────────
    public void sendDlReviewRequired(String customerEmail, String customerName,
                                      String bookingId, String vehicleName,
                                      String dlPhotoUrl,
                                      Instant startDate, Instant endDate) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy")
            .withZone(ZoneId.of("America/Chicago"));

        // Admin notification
        String adminHtml = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
                <p style="color:rgba(255,255,255,0.85);margin:6px 0 0;">Driver License Review Required</p>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#f57c00;margin-top:0;">&#x1FAA9; New DL Review &mdash; Booking #%s</h2>
                <p><strong>Customer:</strong> %s (%s)</p>
                <p><strong>Vehicle:</strong> %s</p>
                <p><strong>Dates:</strong> %s &mdash; %s</p>
                <div style="margin:20px 0;padding:16px;background:#fff8e1;border-left:4px solid #f57c00;border-radius:4px;">
                  <p style="margin:0;font-weight:700;">Driver License Photo:</p>
                  <a href="%s" target="_blank" style="color:#1565C0;">&#x1F517; View Driver License</a>
                </div>
                <a href="https://drivemcr.com/admin"
                   style="display:inline-block;background:#2e7d32;color:white;padding:12px 24px;
                          text-decoration:none;border-radius:6px;font-weight:700;margin-top:8px;">
                  Review in Admin Dashboard &#x2192;
                </a>
                <p style="color:#666;font-size:13px;margin-top:16px;">
                  Find booking #%s and click <strong>Approve DL</strong> or <strong>Reject DL</strong>.
                </p>
              </div>
            </div>
            """.formatted(shortId, customerName, customerEmail, vehicleName,
                fmt.format(startDate), fmt.format(endDate), dlPhotoUrl, shortId);

        sendEmail(supportEmail,
            "🪪 DL Review Required — Booking #" + shortId + " — " + customerName,
            adminHtml, null, null);

        // Customer confirmation
        String customerHtml = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#f57c00;margin-top:0;">&#x1FAA9; Driver License Received &mdash; Under Review</h2>
                <p>Hi %s,</p>
                <p>Thank you for uploading your driver license for booking <strong>#%s</strong>.</p>
                <p>Our team will review it shortly. Once approved, you&#x27;ll receive an email
                   with instructions to pay the security deposit and confirm your booking.</p>
                <div style="background:#f5f5f5;padding:16px;border-radius:8px;margin:16px 0;">
                  <p style="margin:0;"><strong>Vehicle:</strong> %s</p>
                  <p style="margin:8px 0 0;"><strong>Dates:</strong> %s &mdash; %s</p>
                </div>
                <p style="color:#666;font-size:13px;">
                  Questions? Contact us at <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
                </p>
              </div>
            </div>
            """.formatted(customerName, shortId, vehicleName,
                fmt.format(startDate), fmt.format(endDate));

        sendEmail(customerEmail,
            "&#x2705; Driver License Received &mdash; MCR Car Rental #" + shortId,
            customerHtml, null, null);
    }

    // ── DL Approved — customer notified to pay deposit ───────────────────
    public void sendDlApproved(String toEmail, String customerName,
                                String bookingId, Instant startDate,
                                Instant endDate, double depositAmount) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM dd, yyyy")
            .withZone(ZoneId.of("America/Chicago"));

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#2e7d32;margin-top:0;">&#x2705; Driver License Approved!</h2>
                <p>Hi %s,</p>
                <p>Your driver license for booking <strong>#%s</strong> has been
                   <strong style="color:#2e7d32;">approved</strong>.</p>
                <p>To confirm your booking, please log in and pay the security deposit:</p>
                <div style="background:#e8f5e9;padding:16px;border-radius:8px;margin:16px 0;border-left:4px solid #2e7d32;">
                  <p style="margin:0;font-size:20px;font-weight:800;color:#2e7d32;">
                    Security Deposit: $%.2f
                  </p>
                  <p style="margin:8px 0 0;color:#555;">Dates: %s &mdash; %s</p>
                </div>
                <a href="https://drivemcr.com/profile"
                   style="display:inline-block;background:#1565C0;color:white;padding:14px 28px;
                          text-decoration:none;border-radius:8px;font-weight:700;margin:16px 0;">
                  Pay Deposit &amp; Confirm Booking &#x2192;
                </a>
                <p style="color:#666;font-size:13px;">Your booking will be confirmed once the deposit is received.</p>
              </div>
            </div>
            """.formatted(customerName, shortId, depositAmount,
                fmt.format(startDate), fmt.format(endDate));

        sendEmail(toEmail,
            "&#x2705; DL Approved &mdash; Pay Deposit to Confirm Booking #" + shortId,
            html, null, null);
    }

    // ── DL Rejected — customer notified ──────────────────────────────────
    public void sendDlRejected(String toEmail, String customerName,
                                String bookingId, String reason) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#c62828;margin-top:0;">&#x274C; Driver License Not Accepted</h2>
                <p>Hi %s,</p>
                <p>Unfortunately we were unable to accept the driver license submitted for booking
                   <strong>#%s</strong>.</p>
                <div style="background:#ffebee;padding:16px;border-radius:8px;margin:16px 0;border-left:4px solid #c62828;">
                  <p style="margin:0;font-weight:700;">Reason:</p>
                  <p style="margin:8px 0 0;">%s</p>
                </div>
                <p>Please contact us at
                   <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
                   or make a new booking with an updated driver license.</p>
              </div>
            </div>
            """.formatted(customerName, shortId, reason);

        sendEmail(toEmail,
            "&#x274C; Driver License Not Accepted &mdash; MCR Car Rental #" + shortId,
            html, null, null);
    }


    // ── Referral Credit — sent to referrer when friend books ─────────────
    public void sendReferralCredit(String toEmail, String referrerName,
                                    String creditCode, double creditAmount,
                                    String newUserEmail) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#2e7d32;margin-top:0;">&#x1F389; You earned a referral credit!</h2>
                <p>Hi %s,</p>
                <p>Great news! Someone you referred just completed a booking on MCR Car Rental.</p>
                <div style="background:#e8f5e9;padding:20px;border-radius:8px;margin:20px 0;
                            border-left:4px solid #2e7d32;text-align:center;">
                  <p style="margin:0;font-size:14px;color:#555;">Your referral credit</p>
                  <p style="margin:8px 0;font-size:32px;font-weight:800;color:#2e7d32;">$%.2f OFF</p>
                  <p style="margin:0;font-size:20px;font-weight:700;letter-spacing:2px;
                            background:white;padding:8px 16px;border-radius:4px;
                            border:2px dashed #2e7d32;display:inline-block;">%s</p>
                </div>
                <p>Use this code on your next booking at MCR Car Rental. Valid for 1 year.</p>
                <a href="https://drivemcr.com"
                   style="display:inline-block;background:#1565C0;color:white;padding:14px 28px;
                          text-decoration:none;border-radius:8px;font-weight:700;margin:8px 0;">
                  Book Now &#x2192;
                </a>
                <p style="color:#666;font-size:13px;margin-top:16px;">
                  Keep sharing your referral link to earn more credits!
                  Every friend who books earns you a reward.
                </p>
              </div>
            </div>
            """.formatted(referrerName, creditAmount, creditCode);

        sendEmail(toEmail, "&#x1F389; You earned $" + String.format("%.0f", creditAmount) +
            " referral credit — MCR Car Rental", html, null, null);
    }

    // ── Referral Welcome — sent to new customer who used a referral code ──
    public void sendReferralWelcome(String toEmail, String newUserName,
                                     String referrerName, double discountAmount) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#1565C0;margin-top:0;">Welcome to MCR Car Rental!</h2>
                <p>Hi %s,</p>
                <p>%s referred you to MCR Car Rental and you saved
                   <strong style="color:#2e7d32;">$%.2f</strong> on your booking!</p>
                <p>After your trip, you&#x27;ll get your own referral link to share with friends
                   and earn credits for future bookings.</p>
                <a href="https://drivemcr.com"
                   style="display:inline-block;background:#1565C0;color:white;padding:14px 28px;
                          text-decoration:none;border-radius:8px;font-weight:700;margin:8px 0;">
                  View Our Fleet &#x2192;
                </a>
              </div>
            </div>
            """.formatted(newUserName, referrerName, discountAmount);

        sendEmail(toEmail, "Welcome to MCR Car Rental — referred by " + referrerName, html, null, null);
    }


    // ── Review Request — sent after booking is confirmed ─────────────────
    public void sendReviewRequest(String toEmail, String customerName,
                                   String bookingId, String vehicleName,
                                   String vehicleId) {
        String shortId    = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String reviewUrl  = "https://drivemcr.com/review/" + vehicleId + "/" + bookingId;
        String googleUrl  = "https://share.google/bjzQzS5yVprDHJA0U";

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#1565C0;margin-top:0;">&#x2B50; How was your rental?</h2>
                <p>Hi %s,</p>
                <p>Thank you for choosing MCR Car Rental for your recent trip in the
                   <strong>%s</strong> (Booking #%s).</p>
                <p>We hope you had a great experience! Your feedback helps us improve and
                   helps other customers make informed decisions.</p>

                <div style="margin:24px 0;">
                  <p style="font-weight:700;margin-bottom:12px;">Please take 1 minute to leave a review:</p>

                  <table style="width:100%%;border-spacing:0 8px;">
                    <tr>
                      <td style="padding:4px;">
                        <a href="%s"
                           style="display:block;background:#1565C0;color:white;padding:14px 20px;
                                  text-decoration:none;border-radius:8px;font-weight:700;
                                  text-align:center;">
                          &#x2B50; Review on MCR Car Rental
                        </a>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:4px;">
                        <a href="%s"
                           style="display:block;background:#EA4335;color:white;padding:14px 20px;
                                  text-decoration:none;border-radius:8px;font-weight:700;
                                  text-align:center;">
                          &#x1F4CD; Review on Google
                        </a>
                      </td>
                    </tr>
                  </table>
                </div>

                <p style="color:#666;font-size:13px;">
                  Both reviews take less than a minute and make a huge difference for our small business.
                  Thank you for your support!
                </p>
                <p style="color:#666;font-size:13px;">
                  Questions or concerns about your rental? Reply to this email or
                  reach us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a>.
                </p>
              </div>
            </div>
            """.formatted(customerName, vehicleName, shortId, reviewUrl, googleUrl);

        sendEmail(toEmail, "How was your " + vehicleName + " rental? Leave a review &#x2B50;",
            html, null, null);
    }

    private byte[] htmlToPdf(String html) {
        try {
            ByteArrayOutputStream os = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, null);
            builder.toStream(os);
            builder.run();
            return os.toByteArray();
        } catch (Exception e) {
            System.err.println("PDF conversion failed: " + e.getMessage());
            return null;
        }
    }

    private void sendEmail(String toEmail, String subject, String htmlContent,
                            String attachmentBase64, String attachmentFilename) {
        if (toEmail == null || toEmail.isBlank()) return;
        Email from      = new Email(fromEmail, "MCR Car Rental");
        Email to        = new Email(toEmail);
        Content content = new Content("text/html", htmlContent);
        Mail mail       = new Mail(from, subject, to, content);
        if (supportEmail != null && !supportEmail.isBlank() && !supportEmail.equalsIgnoreCase(toEmail)) {
            mail.personalization.get(0).addBcc(new Email(supportEmail));
        }

        if (attachmentBase64 != null && attachmentFilename != null) {
            Attachments attachment = new Attachments();
            attachment.setContent(attachmentBase64);
            attachment.setType("text/html");
            attachment.setFilename(attachmentFilename);
            attachment.setDisposition("attachment");
            mail.addAttachments(attachment);
        }

        SendGrid sg     = new SendGrid(sendGridApiKey);
        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            Response response = sg.api(request);
            System.out.println("BookingEmail [" + subject.substring(0, Math.min(50, subject.length())) +
                               "] status: " + response.getStatusCode());
        } catch (IOException e) {
            System.err.println("Failed to send booking email: " + e.getMessage());
        }
    }

    public void sendDepositRefundedWithReview(String toEmail, String customerName,
                                               String bookingId, String vehicleName,
                                               String vehicleId, double depositAmount) {
        String shortId   = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String reviewUrl = "https://drivemcr.com/review/" + vehicleId + "/" + bookingId;
        String googleUrl = "https://share.google/bjzQzS5yVprDHJA0U";

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#2e7d32;margin-top:0;">&#x2705; Security Deposit Released</h2>
                <p>Hi %s,</p>
                <p>Your security deposit of <strong>$%.2f</strong> for booking <strong>#%s</strong>
                   (%s) has been released. Depending on your bank, funds typically appear
                   within 5-7 business days.</p>
                <p>Thank you for taking great care of the vehicle!</p>

                <hr style="border:none;border-top:1px solid #eee;margin:24px 0;"/>

                <h2 style="color:#1565C0;margin-top:0;">&#x2B50; How was your rental?</h2>
                <p>We hope you had a great experience. Your feedback helps us improve and
                   helps other customers make informed decisions.</p>

                <table style="width:100%%;border-spacing:0 8px;">
                  <tr>
                    <td style="padding:4px;">
                      <a href="%s"
                         style="display:block;background:#1565C0;color:white;padding:14px 20px;
                                text-decoration:none;border-radius:8px;font-weight:700;text-align:center;">
                        &#x2B50; Review on MCR Car Rental
                      </a>
                    </td>
                  </tr>
                  <tr>
                    <td style="padding:4px;">
                      <a href="%s"
                         style="display:block;background:#EA4335;color:white;padding:14px 20px;
                                text-decoration:none;border-radius:8px;font-weight:700;text-align:center;">
                        &#x1F4CD; Review on Google
                      </a>
                    </td>
                  </tr>
                </table>

                <p style="color:#666;font-size:13px;margin-top:20px;">
                  Both reviews take less than a minute and make a huge difference for our small business.
                  Thank you for your support!
                </p>
                <p style="color:#666;font-size:13px;">
                  Questions? Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a>.
                </p>
              </div>
            </div>
            """.formatted(customerName, depositAmount, shortId, vehicleName, reviewUrl, googleUrl);

        sendEmail(toEmail,
            "Your security deposit has been released ✅ — How was your rental?",
            html, null, null);
    }

    public void sendAdditionalCharge(String toEmail, String customerName,
                                      String bookingId, String vehicleName,
                                      String chargeType, String description,
                                      double amount, String paymentLinkUrl) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        boolean hasLink = paymentLinkUrl != null && !paymentLinkUrl.isBlank();

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#d32f2f;margin-top:0;">&#x26A0;&#xFE0F; Additional Charge — Booking #%s</h2>
                <p>Hi %s,</p>
                <p>An additional charge has been applied to your recent rental of the <strong>%s</strong>.</p>
                <table style="width:100%%;border-collapse:collapse;margin:16px 0;">
                  <tr style="background:#f5f5f5;">
                    <td style="padding:10px;font-weight:bold;border:1px solid #ddd;">Charge Type</td>
                    <td style="padding:10px;border:1px solid #ddd;">%s</td>
                  </tr>
                  <tr>
                    <td style="padding:10px;font-weight:bold;border:1px solid #ddd;">Description</td>
                    <td style="padding:10px;border:1px solid #ddd;">%s</td>
                  </tr>
                  <tr style="background:#f5f5f5;">
                    <td style="padding:10px;font-weight:bold;border:1px solid #ddd;">Amount Due</td>
                    <td style="padding:10px;border:1px solid #ddd;color:#d32f2f;font-weight:bold;">$%.2f</td>
                  </tr>
                </table>
                %s
                <p style="color:#666;font-size:13px;margin-top:20px;">
                  Questions? Contact us at <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a>.
                </p>
              </div>
            </div>
            """.formatted(
                shortId, customerName, vehicleName,
                chargeType.replace("_", " "),
                description,
                amount,
                hasLink
                    ? "<a href=\"" + paymentLinkUrl + "\" style=\"display:block;background:#d32f2f;color:white;padding:14px 20px;text-decoration:none;border-radius:8px;font-weight:700;text-align:center;margin:16px 0;\">Pay $" + String.format("%.2f", amount) + " Now</a>"
                    : "<p style=\"color:#2e7d32;font-weight:600;\">&#x2705; This charge has been automatically applied to your card on file.</p>"
            );

        sendEmail(toEmail,
            "Additional charge for your MCR rental #" + shortId + " — $" + String.format("%.2f", amount),
            html, null, null);
    }

    public void sendRawEmail(String toEmail, String subject, String htmlBody) {
        String recipient = (toEmail != null && !toEmail.isBlank()) ? toEmail : supportEmail;
        sendEmail(recipient, subject, htmlBody, null, null);
    }


    public void sendExtensionPaymentRequest(String toEmail, String bookingId,
                                             String vehicleName, java.time.Instant newEndDate,
                                             double totalCost, double extensionCost, double taxAmount,
                                             String customerName, String customerPhone,
                                             String vehicleMake, String vehicleModel, int vehicleYear,
                                             com.mcr.rental.booking.model.Booking booking) {
        String shortId    = shortId(bookingId);
        String paymentUrl = "https://drivemcr.com/pay-extension/" + bookingId;
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1976d2;">📅 Trip Extension Available</h2>
                <p style="color:#555;">Good news! Your trip extension has been approved.
                Please review the details below and choose your payment method to confirm.</p>

                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td>
                        <td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td>
                        <td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">New Return Date</td>
                        <td style="padding:8px;font-weight:bold;color:#1976d2;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Extension Cost</td>
                        <td style="padding:8px;">$%.2f</td></tr>
                    <tr><td style="padding:8px;color:#888;">Tax (8.25%%)</td>
                        <td style="padding:8px;">$%.2f</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;"><strong>Total Due</strong></td>
                        <td style="padding:8px;font-weight:bold;color:#2e7d32;font-size:16px;">$%.2f</td></tr>
                  </table>
                </div>

                <div style="background:#fff3cd;border-radius:8px;padding:16px;margin:16px 0;border-left:4px solid #ffc107;">
                  <strong>⚠️ Action Required</strong><br/>
                  <span style="color:#555;">Please complete payment within 24 hours to confirm your extension.
                  Your return date will be updated once payment is received.</span>
                </div>

                <div style="text-align:center;margin:28px 0;">
                  <a href="%s" style="background:#1976d2;color:white;padding:16px 40px;
                    border-radius:8px;text-decoration:none;font-weight:bold;font-size:16px;display:inline-block;">
                    Choose Payment Method →
                  </a>
                </div>

                <p style="color:#888;font-size:13px;text-align:center;">
                  Pay by credit card, use your security deposit, or pay cash to MCR agent.<br/>
                  An updated rental contract will be sent upon payment confirmation.
                </p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental · support@drivemcr.com
              </div>
            </div>""".formatted(shortId, vehicleName, FMT.format(newEndDate),
                extensionCost, taxAmount, totalCost, paymentUrl);

        sendEmail(toEmail, "📅 Trip Extension Payment Required — MCR #" + shortId, html, null, null);
        sendEmail(supportEmail, "📅 Extension Payment Requested #" + shortId + " — " + vehicleName,
            simpleAdminHtml("📅 Extension Payment Sent", toEmail, bookingId, vehicleName,
                "New return: " + FMT.format(newEndDate) + " | Due: $" + String.format("%.2f", totalCost)),
            null, null);
    }

}