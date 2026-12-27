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

        String contractHtml     = contractService.generateContract(booking, customerName, toEmail,
            customerPhone, vehicleMake, vehicleModel, vehicleYear, null);
        byte[] contractPdfBytes = htmlToPdf(contractHtml);
        String contractBase64   = contractPdfBytes != null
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
                <p style="color:#888;font-size:13px;text-align:center;">Contact us at support@drivemcr.com if you have questions.</p>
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

    // ── Trip Ending Soon (24hr reminder) ──────────────────────────────────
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
                <p style="color:#555;">Just a friendly reminder — your rental period is ending soon.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td><td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Return By</td><td style="padding:8px;font-weight:bold;color:#d32f2f;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Drop-off Location</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Drop-off Time</td><td style="padding:8px;">%s</td></tr>
                  </table>
                </div>
                <p style="color:#555;">Need more time? You can extend your trip from your dashboard.</p>
                <div style="text-align:center;margin:24px 0;">
                  <a href="https://drivemcr.com/dashboard" style="background:#1976d2;color:white;padding:12px 28px;border-radius:6px;text-decoration:none;font-weight:bold;">View My Booking</a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>""".formatted(shortId, vehicleName, FMT.format(endDate), dropoffLocation, dropoffTime);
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

    // ── Booking Extended ──────────────────────────────────────────────────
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
                <p style="color:#555;">Your trip has been approved for extension.</p>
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

        String contractHtml   = contractService.generateContract(booking, customerName, toEmail,
            customerPhone, vehicleMake, vehicleModel, vehicleYear, null);
        String contractBase64 = Base64.getEncoder()
            .encodeToString(contractHtml.getBytes(StandardCharsets.UTF_8));
        String contractFilename = "MCR_Rental_Contract_UPDATED_" + shortId + ".html";

        sendEmail(toEmail,     "📅 Booking Extended — MCR Car Rental #" + shortId, html, contractBase64, contractFilename);
        sendEmail(supportEmail,"📅 Booking Extended #" + shortId + " — " + vehicleName,
            simpleAdminHtml("📅 Booking Extended", toEmail, bookingId, vehicleName,
                "New return: " + FMT.format(newEndDate) + " | Cost: $" + String.format("%.2f", additionalCost)),
            contractBase64, contractFilename);
    }

    // ── DL Review Required ────────────────────────────────────────────────
    public void sendDlReviewRequired(String customerEmail, String customerName,
                                      String bookingId, String vehicleName,
                                      String dlPhotoUrl,
                                      Instant startDate, Instant endDate) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();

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
              </div>
            </div>
            """.formatted(shortId, customerName, customerEmail, vehicleName,
                FMT.format(startDate), FMT.format(endDate), dlPhotoUrl);

        sendEmail(supportEmail,
            "🪪 DL Review Required — Booking #" + shortId + " — " + customerName,
            adminHtml, null, null);

        String customerHtml = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#f57c00;margin-top:0;">&#x1FAA9; Driver License Received &mdash; Under Review</h2>
                <p>Hi %s,</p>
                <p>Thank you for uploading your driver license for booking <strong>#%s</strong>.
                   Our team will review it shortly. Once approved, you'll receive an email
                   with instructions to pay the security deposit.</p>
                <div style="background:#f5f5f5;padding:16px;border-radius:8px;margin:16px 0;">
                  <p style="margin:0;"><strong>Vehicle:</strong> %s</p>
                  <p style="margin:8px 0 0;"><strong>Dates:</strong> %s &mdash; %s</p>
                </div>
                <p style="color:#666;font-size:13px;">
                  Questions? Contact us at <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
                </p>
              </div>
            </div>
            """.formatted(customerName, shortId, vehicleName, FMT.format(startDate), FMT.format(endDate));

        sendEmail(customerEmail,
            "✅ Driver License Received — MCR Car Rental #" + shortId,
            customerHtml, null, null);
    }

    // ── DL Approved ───────────────────────────────────────────────────────
    public void sendDlApproved(String toEmail, String customerName,
                                String bookingId, Instant startDate,
                                Instant endDate, double depositAmount) {
        String shortId = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#2e7d32;margin-top:0;">&#x2705; Driver License Approved!</h2>
                <p>Hi %s,</p>
                <p>Your driver license for booking <strong>#%s</strong> has been
                   <strong style="color:#2e7d32;">approved</strong>.
                   To confirm your booking, please log in and pay the security deposit:</p>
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
              </div>
            </div>
            """.formatted(customerName, shortId, depositAmount, FMT.format(startDate), FMT.format(endDate));

        sendEmail(toEmail,
            "✅ DL Approved — Pay Deposit to Confirm Booking #" + shortId,
            html, null, null);
    }

    // ── DL Rejected ───────────────────────────────────────────────────────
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
                   <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>.</p>
              </div>
            </div>
            """.formatted(customerName, shortId, reason);

        sendEmail(toEmail,
            "❌ Driver License Not Accepted — MCR Car Rental #" + shortId,
            html, null, null);
    }

    // ── No Vehicle Available ──────────────────────────────────────────────
    public void sendNoVehicleAvailable(String toEmail, String customerName,
                                        String bookingId, String vehicleName,
                                        Instant startDate, Instant endDate,
                                        String customNote) {
        String shortId = shortId(bookingId);
        String noteHtml = (customNote != null && !customNote.isBlank())
            ? "<div style='background:#fff3e0;padding:14px;border-radius:8px;margin:16px 0;border-left:4px solid #ff9800;'>" +
              "<p style='margin:0;color:#e65100;'>" + customNote + "</p></div>"
            : "";
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#e65100;margin-top:0;">We're Sorry — Vehicle Unavailable</h2>
                <p>Hi %s,</p>
                <p>We sincerely apologize, but unfortunately the <strong>%s</strong> you requested
                   for <strong>%s – %s</strong> (Booking #%s) is no longer available for those dates.</p>
                %s
                <p>This is not a reflection of your account — we value your business and hope to
                   serve you again very soon.</p>
                <div style="background:white;border-radius:8px;padding:16px;margin:20px 0;border:1px solid #e0e0e0;text-align:center;">
                  <p style="margin:0 0 12px;font-weight:600;color:#333;">Check availability for new dates:</p>
                  <a href="https://drivemcr.com"
                     style="background:#1565C0;color:white;padding:12px 28px;text-decoration:none;
                            border-radius:6px;font-weight:bold;display:inline-block;">
                    Browse Available Vehicles →
                  </a>
                </div>
                <p style="color:#666;font-size:13px;">
                  Questions? Call us at <a href="tel:+14692155413">(469) 215-5413</a>
                  or email <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
                </p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>
            """.formatted(customerName, vehicleName, FMT.format(startDate), FMT.format(endDate), shortId, noteHtml);

        sendEmail(toEmail, "Update on Your Booking #" + shortId + " — MCR Car Rental", html, null, null);
        sendEmail(supportEmail, "🚫 No Vehicle — Booking #" + shortId + " (" + customerName + ")",
            simpleAdminHtml("🚫 No Vehicle Available", toEmail, bookingId, vehicleName,
                FMT.format(startDate) + " → " + FMT.format(endDate)), null, null);
    }

    // ── Waitlisted ────────────────────────────────────────────────────────
    public void sendWaitlisted(String toEmail, String customerName,
                                String bookingId, String vehicleName,
                                Instant startDate, Instant endDate,
                                String customNote) {
        String shortId = shortId(bookingId);
        String noteHtml = (customNote != null && !customNote.isBlank())
            ? "<div style='background:#fff8e1;padding:14px;border-radius:8px;margin:16px 0;border-left:4px solid #ffc107;'>" +
              "<p style='margin:0;color:#555;'>" + customNote + "</p></div>"
            : "";
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#f57c00;margin-top:0;">⏳ You're on the Waitlist!</h2>
                <p>Hi %s,</p>
                <p>Thank you for your patience. We've added you to our waitlist for
                   <strong>%s</strong> — Booking #%s.</p>
                %s
                <div style="background:white;border-radius:8px;padding:16px;margin:20px 0;border:1px solid #e0e0e0;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;">Booking ID</td>
                        <td style="padding:8px;font-weight:bold;">#%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Vehicle</td>
                        <td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Requested Dates</td>
                        <td style="padding:8px;">%s → %s</td></tr>
                  </table>
                </div>
                <p>We'll contact you as soon as availability opens up.</p>
                <div style="text-align:center;margin:20px 0;">
                  <a href="https://drivemcr.com"
                     style="background:#1565C0;color:white;padding:12px 28px;text-decoration:none;
                            border-radius:6px;font-weight:bold;display:inline-block;">
                    Browse Available Vehicles →
                  </a>
                </div>
                <p style="color:#666;font-size:13px;">
                  Questions? Call us at <a href="tel:+14692155413">(469) 215-5413</a>
                  or email <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
                </p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>
            """.formatted(customerName, vehicleName, shortId, noteHtml,
                shortId, vehicleName, FMT.format(startDate), FMT.format(endDate));

        sendEmail(toEmail, "You're on the Waitlist — MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail, "⏳ Waitlisted — Booking #" + shortId + " (" + customerName + ")",
            simpleAdminHtml("⏳ Waitlisted", toEmail, bookingId, vehicleName,
                FMT.format(startDate) + " → " + FMT.format(endDate)), null, null);
    }

    // ── Reschedule Request ────────────────────────────────────────────────
    public void sendRescheduleRequest(String toEmail, String customerName,
                                       String bookingId, String vehicleName,
                                       Instant startDate, Instant endDate,
                                       String customNote) {
        String shortId = shortId(bookingId);
        String noteHtml = (customNote != null && !customNote.isBlank())
            ? "<div style='background:#e3f2fd;padding:14px;border-radius:8px;margin:16px 0;border-left:4px solid #1976d2;'>" +
              "<p style='margin:0;color:#333;'>" + customNote + "</p></div>"
            : "";
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#1565C0;margin-top:0;">📅 Let's Find You New Dates</h2>
                <p>Hi %s,</p>
                <p>We're sorry, but we're unable to accommodate your booking for
                   <strong>%s</strong> on the requested dates of
                   <strong>%s – %s</strong> (Booking #%s).</p>
                %s
                <p>We'd love to keep your business! Please visit our site to pick new available dates.</p>
                <div style="text-align:center;margin:24px 0;">
                  <a href="https://drivemcr.com"
                     style="background:#1565C0;color:white;padding:14px 32px;text-decoration:none;
                            border-radius:8px;font-weight:bold;font-size:15px;display:inline-block;">
                    Choose New Dates →
                  </a>
                </div>
                <p style="color:#666;font-size:13px;">
                  Need help? Call us at <a href="tel:+14692155413">(469) 215-5413</a>
                  or email <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
                </p>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">© 2026 MCR Car Rental</div>
            </div>
            """.formatted(customerName, vehicleName, FMT.format(startDate), FMT.format(endDate), shortId, noteHtml);

        sendEmail(toEmail, "Let's Find You New Dates — MCR Car Rental #" + shortId, html, null, null);
        sendEmail(supportEmail, "📅 Reschedule — Booking #" + shortId + " (" + customerName + ")",
            simpleAdminHtml("📅 Reschedule Requested", toEmail, bookingId, vehicleName,
                FMT.format(startDate) + " → " + FMT.format(endDate)), null, null);
    }

    // ── Referral Credit ───────────────────────────────────────────────────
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
                <p>Someone you referred just completed a booking on MCR Car Rental.</p>
                <div style="background:#e8f5e9;padding:20px;border-radius:8px;margin:20px 0;
                            border-left:4px solid #2e7d32;text-align:center;">
                  <p style="margin:0;font-size:14px;color:#555;">Your referral credit</p>
                  <p style="margin:8px 0;font-size:32px;font-weight:800;color:#2e7d32;">$%.2f OFF</p>
                  <p style="margin:0;font-size:20px;font-weight:700;letter-spacing:2px;
                            background:white;padding:8px 16px;border-radius:4px;
                            border:2px dashed #2e7d32;display:inline-block;">%s</p>
                </div>
                <a href="https://drivemcr.com"
                   style="display:inline-block;background:#1565C0;color:white;padding:14px 28px;
                          text-decoration:none;border-radius:8px;font-weight:700;margin:8px 0;">
                  Book Now &#x2192;
                </a>
              </div>
            </div>
            """.formatted(referrerName, creditAmount, creditCode);

        sendEmail(toEmail, "🎉 You earned $" + String.format("%.0f", creditAmount) +
            " referral credit — MCR Car Rental", html, null, null);
    }

    // ── Referral Welcome ──────────────────────────────────────────────────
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

    // ── Review Request ────────────────────────────────────────────────────
    public void sendReviewRequest(String toEmail, String customerName,
                                   String bookingId, String vehicleName,
                                   String vehicleId) {
        String shortId   = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        String reviewUrl = "https://drivemcr.com/review/" + vehicleId + "/" + bookingId;
        String googleUrl = "https://share.google/bjzQzS5yVprDHJA0U";

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#1565C0;margin-top:0;">⭐ How was your rental?</h2>
                <p>Hi %s,</p>
                <p>Thank you for choosing MCR Car Rental for your recent trip in the
                   <strong>%s</strong> (Booking #%s).</p>
                <table style="width:100%%;border-spacing:0 8px;">
                  <tr><td style="padding:4px;">
                    <a href="%s" style="display:block;background:#1565C0;color:white;padding:14px 20px;
                       text-decoration:none;border-radius:8px;font-weight:700;text-align:center;">
                      ⭐ Review on MCR Car Rental
                    </a>
                  </td></tr>
                  <tr><td style="padding:4px;">
                    <a href="%s" style="display:block;background:#EA4335;color:white;padding:14px 20px;
                       text-decoration:none;border-radius:8px;font-weight:700;text-align:center;">
                      📍 Review on Google
                    </a>
                  </td></tr>
                </table>
              </div>
            </div>
            """.formatted(customerName, vehicleName, shortId, reviewUrl, googleUrl);

        sendEmail(toEmail, "How was your " + vehicleName + " rental? Leave a review ⭐", html, null, null);
    }

    // ── Deposit Refunded + Review Request ────────────────────────────────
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
                <h2 style="color:#2e7d32;margin-top:0;">✅ Security Deposit Released</h2>
                <p>Hi %s,</p>
                <p>Your security deposit of <strong>$%.2f</strong> for booking <strong>#%s</strong>
                   (%s) has been released. Funds typically appear within 5-7 business days.</p>
                <hr style="border:none;border-top:1px solid #eee;margin:24px 0;"/>
                <h2 style="color:#1565C0;margin-top:0;">⭐ How was your rental?</h2>
                <table style="width:100%%;border-spacing:0 8px;">
                  <tr><td style="padding:4px;">
                    <a href="%s" style="display:block;background:#1565C0;color:white;padding:14px 20px;
                       text-decoration:none;border-radius:8px;font-weight:700;text-align:center;">
                      ⭐ Review on MCR Car Rental
                    </a>
                  </td></tr>
                  <tr><td style="padding:4px;">
                    <a href="%s" style="display:block;background:#EA4335;color:white;padding:14px 20px;
                       text-decoration:none;border-radius:8px;font-weight:700;text-align:center;">
                      📍 Review on Google
                    </a>
                  </td></tr>
                </table>
              </div>
            </div>
            """.formatted(customerName, depositAmount, shortId, vehicleName, reviewUrl, googleUrl);

        sendEmail(toEmail, "Your security deposit has been released ✅ — How was your rental?", html, null, null);
    }

    // ── Additional Charge ─────────────────────────────────────────────────
    public void sendAdditionalCharge(String toEmail, String customerName,
                                      String bookingId, String vehicleName,
                                      String chargeType, String description,
                                      double amount, String paymentLinkUrl) {
        String shortId  = bookingId.substring(Math.max(0, bookingId.length()-8)).toUpperCase();
        boolean hasLink = paymentLinkUrl != null && !paymentLinkUrl.isBlank();

        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
              </div>
              <div style="padding:24px;">
                <h2 style="color:#d32f2f;margin-top:0;">⚠️ Additional Charge — Booking #%s</h2>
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
              </div>
            </div>
            """.formatted(
                shortId, customerName, vehicleName,
                chargeType.replace("_", " "), description, amount,
                hasLink
                    ? "<a href=\"" + paymentLinkUrl + "\" style=\"display:block;background:#d32f2f;color:white;padding:14px 20px;text-decoration:none;border-radius:8px;font-weight:700;text-align:center;margin:16px 0;\">Pay $" + String.format("%.2f", amount) + " Now</a>"
                    : "<p style=\"color:#2e7d32;font-weight:600;\">✅ This charge has been automatically applied to your card on file.</p>"
            );

        sendEmail(toEmail,
            "Additional charge for your MCR rental #" + shortId + " — $" + String.format("%.2f", amount),
            html, null, null);
    }

    // ── Raw Email ─────────────────────────────────────────────────────────
    public void sendRawEmail(String toEmail, String subject, String htmlBody) {
        String recipient = (toEmail != null && !toEmail.isBlank()) ? toEmail : supportEmail;
        sendEmail(recipient, subject, htmlBody, null, null);
    }

    // ── Extension Payment Request ─────────────────────────────────────────
    public void sendExtensionPaymentRequest(String toEmail, String bookingId,
                                             String vehicleName, Instant newEndDate,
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
                <p style="color:#555;">Your trip extension has been approved. Please choose your payment method to confirm.</p>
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
                  <span style="color:#555;">Please complete payment within 24 hours to confirm your extension.</span>
                </div>
                <div style="text-align:center;margin:28px 0;">
                  <a href="%s" style="background:#1976d2;color:white;padding:16px 40px;
                    border-radius:8px;text-decoration:none;font-weight:bold;font-size:16px;display:inline-block;">
                    Choose Payment Method →
                  </a>
                </div>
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

    // ── Private Helpers ───────────────────────────────────────────────────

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

    // The PDF renderer parses XHTML, which does not know named HTML entities like &nbsp;
    private static String htmlEntitiesToNumeric(String html) {
        if (html == null) return null;
        String[][] m = {
            {"&nbsp;","&#160;"},{"&copy;","&#169;"},{"&reg;","&#174;"},{"&middot;","&#183;"},
            {"&mdash;","&#8212;"},{"&ndash;","&#8211;"},{"&bull;","&#8226;"},{"&hellip;","&#8230;"},
            {"&rarr;","&#8594;"},{"&larr;","&#8592;"},{"&trade;","&#8482;"},{"&deg;","&#176;"},
            {"&times;","&#215;"},{"&lsquo;","&#8216;"},{"&rsquo;","&#8217;"},{"&ldquo;","&#8220;"},{"&rdquo;","&#8221;"}
        };
        for (String[] e : m) html = html.replace(e[0], e[1]);
        return html;
    }

    private byte[] htmlToPdf(String html) {
        try {
            ByteArrayOutputStream os = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(htmlEntitiesToNumeric(html), null);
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
}
