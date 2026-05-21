package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.InsuranceSelection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Generates a rental contract as an HTML string which SendGrid
 * can attach as an inline HTML email attachment, or we convert
 * to a byte array for PDF attachment using a lightweight approach.
 *
 * Uses pure Java string building — no extra PDF library needed.
 * SendGrid accepts HTML attachments; recipients can print/save as PDF.
 */
@Service
public class RentalContractService {

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("MMMM dd, yyyy").withZone(ZoneId.of("America/Chicago"));

    private static final DateTimeFormatter FMT_FULL =
        DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a zzz").withZone(ZoneId.of("America/Chicago"));

    /**
     * Generate the full rental contract as an HTML string.
     * This is sent as an email attachment (HTML file) that customers
     * can open and print/save as PDF from their browser.
     */
    public String generateContract(Booking booking,
                                    String customerName,
                                    String customerEmail,
                                    String customerPhone,
                                    String vehicleMake,
                                    String vehicleModel,
                                    int    vehicleYear,
                                    String vehicleLicensePlate) {

        String shortId    = booking.getId().substring(Math.max(0, booking.getId().length() - 8)).toUpperCase();
        String signedDate = FMT_FULL.format(Instant.now());
        String startDate  = FMT.format(booking.getStartDate());
        String endDate    = FMT.format(booking.getEndDate());

        // Insurance info
        InsuranceSelection ins = booking.getInsurance();
        String insuranceInfo;
        if (ins == null || ins.getType() == null) {
            insuranceInfo = "Pending selection at check-in";
        } else {
            insuranceInfo = switch (ins.getType()) {
                case "PROVIDER" -> ins.getPlanName() + " via " + ins.getProvider() +
                                   " — $" + String.format("%.2f", ins.getTotalCost()) + " total";
                case "OWN"      -> "Customer-provided insurance (policy on file)";
                case "DECLINED" -> "DECLINED — Customer assumes full liability";
                default         -> "Pending";
            };
        }

        // Mileage info
        String mileageInfo = "UNLIMITED".equals(booking.getMileageOption())
            ? "Unlimited miles included"
            : booking.getMilesPerDay() + " miles/day included" +
              (booking.getExtraMileRate() != null
               ? " — $" + String.format("%.2f", booking.getExtraMileRate()) + "/extra mile" : "");

        // Extension history
        StringBuilder extensionsHtml = new StringBuilder();
        if (booking.getExtensions() != null && !booking.getExtensions().isEmpty()) {
            extensionsHtml.append("""
                <div class="section">
                  <h3>Trip Extensions</h3>
                  <table>
                    <tr><th>Extended On</th><th>New End Date</th><th>Additional Days</th><th>Extension Cost</th></tr>
                """);
            booking.getExtensions().forEach(ext -> extensionsHtml.append("""
                    <tr>
                      <td>%s</td>
                      <td>%s</td>
                      <td>%d days</td>
                      <td>$%.2f</td>
                    </tr>
                """.formatted(
                    FMT.format(ext.getExtendedAt()),
                    FMT.format(ext.getNewEndDate()),
                    ext.getAdditionalDays(),
                    ext.getTotalCost()
                )));
            extensionsHtml.append("</table></div>");
        }

        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>MCR Car Rental — Rental Agreement #%s</title>
  <style>
    * { margin: 0; padding: 0; box-sizing: border-box; }
    body { font-family: 'Arial', sans-serif; font-size: 13px; color: #222; background: #fff; padding: 40px; max-width: 800px; margin: 0 auto; }
    .header { background: linear-gradient(135deg, #1565C0, #1976d2); color: white; padding: 32px; border-radius: 8px 8px 0 0; text-align: center; margin-bottom: 0; }
    .header h1 { font-size: 26px; font-weight: 800; letter-spacing: 1px; margin-bottom: 4px; }
    .header p { font-size: 13px; opacity: 0.85; }
    .contract-id { background: #e3f2fd; border: 2px solid #1976d2; padding: 12px 24px; text-align: center; font-size: 16px; font-weight: 700; color: #1565C0; margin-bottom: 24px; }
    .status-badge { display: inline-block; background: #e8f5e9; color: #2e7d32; border: 1px solid #4caf50; padding: 4px 14px; border-radius: 20px; font-size: 12px; font-weight: 700; margin-bottom: 24px; }
    .section { margin-bottom: 24px; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden; }
    .section h3 { background: #f5f5f5; padding: 10px 16px; font-size: 13px; font-weight: 700; color: #333; text-transform: uppercase; letter-spacing: 0.5px; border-bottom: 1px solid #e0e0e0; }
    table { width: 100%%; border-collapse: collapse; }
    table td, table th { padding: 10px 16px; border-bottom: 1px solid #f0f0f0; font-size: 13px; }
    table th { background: #fafafa; font-weight: 700; color: #555; text-align: left; }
    table tr:last-child td { border-bottom: none; }
    table td:first-child { color: #666; width: 40%%; }
    table td:last-child { font-weight: 600; color: #222; }
    .total-row td { background: #e3f2fd !important; font-size: 15px !important; font-weight: 800 !important; color: #1565C0 !important; }
    .deposit-row td { background: #fff8e1 !important; font-weight: 700 !important; color: #f57f17 !important; }
    .terms { background: #fafafa; border: 1px solid #e0e0e0; border-radius: 8px; padding: 16px; margin-bottom: 24px; font-size: 12px; line-height: 1.8; color: #444; }
    .terms h3 { font-size: 13px; font-weight: 700; color: #333; margin-bottom: 10px; text-transform: uppercase; }
    .terms ol { padding-left: 20px; }
    .terms li { margin-bottom: 6px; }
    .signature-section { border: 2px solid #1976d2; border-radius: 8px; padding: 24px; margin-bottom: 24px; background: #f8fbff; }
    .signature-section h3 { font-size: 14px; font-weight: 700; color: #1565C0; margin-bottom: 16px; }
    .signature-box { border-bottom: 2px solid #1976d2; padding-bottom: 8px; margin-bottom: 8px; }
    .signature-name { font-size: 22px; font-family: 'Georgia', serif; color: #1565C0; font-style: italic; font-weight: 700; }
    .signature-label { font-size: 11px; color: #888; margin-top: 4px; }
    .signature-date { font-size: 12px; color: #555; margin-top: 12px; }
    .warning { background: #fff3e0; border: 1px solid #ff9800; border-radius: 8px; padding: 12px 16px; margin-bottom: 24px; font-size: 12px; color: #e65100; }
    .footer { text-align: center; padding: 20px; background: #f5f5f5; border-radius: 0 0 8px 8px; font-size: 11px; color: #888; border: 1px solid #e0e0e0; border-top: none; }
    .watermark { text-align: center; color: #1976d2; font-size: 11px; font-weight: 700; margin-bottom: 16px; letter-spacing: 2px; text-transform: uppercase; }
    @media print {
      body { padding: 20px; }
      .header { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
    }
  </style>
</head>
<body>

  <div class="header">
    <h1>🚗 MCR Car Rental</h1>
    <p>Rental Agreement &amp; Contract</p>
    <p style="margin-top:8px;font-size:11px;opacity:0.7;">%s</p>
  </div>

  <div class="contract-id">Contract #%s</div>
  <div style="text-align:center;margin-bottom:20px;">
    <span class="status-badge">✅ %s</span>
  </div>

  <!-- Customer Information -->
  <div class="section">
    <h3>👤 Renter Information</h3>
    <table>
      <tr><td>Full Name</td><td>%s</td></tr>
      <tr><td>Email Address</td><td>%s</td></tr>
      <tr><td>Phone Number</td><td>%s</td></tr>
      <tr><td>Booking ID</td><td>#%s</td></tr>
    </table>
  </div>

  <!-- Vehicle Information -->
  <div class="section">
    <h3>🚗 Vehicle Information</h3>
    <table>
      <tr><td>Vehicle</td><td>%d %s %s</td></tr>
      <tr><td>License Plate</td><td>%s</td></tr>
      <tr><td>Pickup Location</td><td>Prosper, TX</td></tr>
      <tr><td>Rental Type</td><td>%s</td></tr>
    </table>
  </div>

  <!-- Rental Period -->
  <div class="section">
    <h3>📅 Rental Period</h3>
    <table>
      <tr><td>Start Date</td><td>%s</td></tr>
      <tr><td>End Date</td><td>%s</td></tr>
      <tr><td>Total Duration</td><td>%d day%s</td></tr>
      <tr><td>Mileage</td><td>%s</td></tr>
    </table>
  </div>

  <!-- Financial Summary -->
  <div class="section">
    <h3>💰 Financial Summary</h3>
    <table>
      <tr><td>Daily Rate</td><td>$%s/day</td></tr>
      <tr><td>Base Rental Cost</td><td>$%s</td></tr>
      %s
      <tr><td>Tax (%.2f%%)</td><td>$%s</td></tr>
      <tr class="total-row"><td>Total Amount</td><td>$%s</td></tr>
      <tr class="deposit-row"><td>Security Deposit</td><td>$%s (refundable upon return)</td></tr>
    </table>
  </div>

  <!-- Insurance -->
  <div class="section">
    <h3>🛡️ Insurance Coverage</h3>
    <table>
      <tr><td>Coverage Type</td><td>%s</td></tr>
      %s
    </table>
  </div>

  <!-- Extensions -->
  %s

  <!-- Terms & Conditions -->
  <div class="terms">
    <h3>📋 Terms &amp; Conditions</h3>
    <ol>
      <li><strong>Vehicle Return:</strong> The vehicle must be returned by the agreed end date and time. Late returns will be charged at the daily rate pro-rated per hour.</li>
      <li><strong>Fuel Policy:</strong> Vehicle must be returned with the same fuel level as at pickup. A refueling charge will apply otherwise.</li>
      <li><strong>Damage &amp; Liability:</strong> The renter is responsible for any damage to the vehicle during the rental period not covered by selected insurance.</li>
      <li><strong>Mileage:</strong> %s. Excess mileage charges apply as specified above.</li>
      <li><strong>Prohibited Use:</strong> Vehicle may not be used for racing, off-road driving, or any illegal activity. Rideshare use is only permitted if explicitly authorized in this contract.</li>
      <li><strong>Traffic Violations:</strong> The renter is responsible for all traffic violations, tolls, and parking fines incurred during the rental period.</li>
      <li><strong>Security Deposit:</strong> The security deposit of $%s will be refunded within 5-7 business days after vehicle inspection upon return.</li>
      <li><strong>Cancellation:</strong> Cancellations made 48+ hours before pickup receive a full refund. Cancellations within 48 hours may forfeit the deposit.</li>
      <li><strong>Insurance Requirement:</strong> Valid insurance coverage must be confirmed at vehicle pickup. Renters who declined coverage assume full financial liability.</li>
      <li><strong>Governing Law:</strong> This agreement is governed by the laws of the State of Texas.</li>
    </ol>
  </div>

  <!-- Signature -->
  <div class="signature-section">
    <h3>✍️ Electronic Signature &amp; Agreement</h3>
    <p style="font-size:12px;color:#555;margin-bottom:16px;">
      By completing this booking, the renter electronically agrees to all terms and conditions stated in this contract.
      The typed name below constitutes a legally binding electronic signature.
    </p>
    <div class="signature-box">
      <div class="signature-name">%s</div>
      <div class="signature-label">Electronic Signature — Renter</div>
    </div>
    <div class="signature-date">Signed on: %s</div>
    <div class="signature-date" style="margin-top:4px;">IP Agreement Reference: Booking #%s</div>
  </div>

  %s

  <div class="footer">
    <p><strong>MCR Car Rental</strong> · Prosper, TX · <a href="%s">%s</a></p>
    <p style="margin-top:4px;">This document serves as your official rental agreement. Please retain for your records.</p>
    <p style="margin-top:4px;">Questions? Contact us at <a href="mailto:support@drivemcr.com">support@drivemcr.com</a></p>
  </div>

</body>
</html>
""".formatted(
    // header date
    signedDate,
    // contract id
    shortId,
    // status badge
    booking.getStatus(),
    // customer info
    customerName, customerEmail,
    customerPhone != null ? customerPhone : "Not provided",
    shortId,
    // vehicle info
    vehicleYear, vehicleMake, vehicleModel,
    vehicleLicensePlate != null ? vehicleLicensePlate : "On file",
    booking.getRentalType() != null ? booking.getRentalType() : "DAILY",
    // rental period
    startDate, endDate,
    booking.getRentalDays(),
    booking.getRentalDays() != 1 ? "s" : "",
    mileageInfo,
    // financial
    String.format("%.2f", booking.getDailyRate()),
    String.format("%.2f", booking.getBasePrice()),
    booking.getDiscountPercent() > 0
        ? "<tr><td>Volume Discount</td><td>-" + booking.getDiscountPercent() + "%%</td></tr>"
        : "",
    booking.getTaxRate(),
    String.format("%.2f", booking.getTaxAmount()),
    String.format("%.2f", booking.getGrandTotal()),
    String.format("%.2f", booking.getDepositAmount()),
    // insurance
    insuranceInfo,
    ins != null && "DECLINED".equals(ins.getType())
        ? "<tr><td style='color:#d32f2f;font-weight:700;'>⚠️ Warning</td><td style='color:#d32f2f;'>Renter has declined coverage and assumes full liability for any damage.</td></tr>"
        : "",
    // extensions
    extensionsHtml.toString(),
    // terms mileage ref
    mileageInfo,
    String.format("%.2f", booking.getDepositAmount()),
    // signature
    customerName,
    signedDate,
    shortId,
    // rideshare warning if applicable
    Boolean.TRUE.equals(booking.isRideshareBooking())
        ? "<div class=\"warning\">⚠️ <strong>Rideshare Authorization:</strong> This vehicle has been authorized for rideshare use (Uber/Lyft/DoorDash) during this rental period.</div>"
        : "",
    // footer
    baseUrl, baseUrl
);
    }
}
