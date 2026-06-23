package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.RentalContract;
import com.mcr.rental.booking.repo.RentalContractRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * RentalContractService
 *
 * Handles:
 *  1. Generating HTML contract from booking data
 *  2. Creating signing tokens
 *  3. Recording signatures
 *
 * Note: PDF generation uses iText/OpenPDF if available, otherwise
 * falls back to HTML contract served as a web page for signing.
 * The signing page is a simple React form that captures:
 *   - Typed full name
 *   - Canvas signature drawing
 *   - IP + timestamp for legal record
 */
@Service
public class RentalContractService {

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    @Value("${mcr.business.name:MCR Car Rental}")
    private String businessName;

    @Value("${mcr.business.address:900 S Preston Rd Ste 50-331, Prosper, TX 75078}")
    private String businessAddress;

    @Value("${mcr.business.phone:(469) 215-5413}")
    private String businessPhone;

    @Value("${mcr.business.email:support@drivemcr.com}")
    private String businessEmail;

    private final RentalContractRepository repo;

    public RentalContractService(RentalContractRepository repo) {
        this.repo = repo;
    }

    /**
     * Generate a signing token for a contract.
     * Returns the signing URL to send to the customer.
     */
    public String generateSigningToken(RentalContract contract) {
        String token = UUID.randomUUID().toString().replace("-", "");
        contract.setSigningToken(token);
        contract.setStatus("PENDING_SIGNATURE");
        contract.setUpdatedAt(Instant.now());
        repo.save(contract);
        return baseUrl + "/sign-contract/" + token;
    }

    /**
     * Generate the full HTML contract content.
     * Used both for display and PDF generation.
     */
    public String generateContractHtml(RentalContract c) {
        String fmt = "MMM d, yyyy";
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern(fmt).withZone(ZoneId.of("America/Chicago"));

        String startFmt = "—", endFmt = "—";
        try {
            if (c.getStartDate() != null) {
                String sd = c.getStartDate().contains("T") ? c.getStartDate() : c.getStartDate() + "T12:00:00Z";
                startFmt = dtf.format(Instant.parse(sd));
            }
        } catch (Exception ignored) { startFmt = c.getStartDate(); }
        try {
            if (c.getEndDate() != null) {
                String ed = c.getEndDate().contains("T") ? c.getEndDate() : c.getEndDate() + "T12:00:00Z";
                endFmt = dtf.format(Instant.parse(ed));
            }
        } catch (Exception ignored) { endFmt = c.getEndDate(); }

        String mileageText = "UNLIMITED".equals(c.getMileageOption())
            ? "Unlimited miles included"
            : (c.getMilesPerDay() != null ? c.getMilesPerDay() + " miles/day · $" + c.getExtraMileRate() + "/extra mile" : "Standard mileage");

        String signatureSection = ("SIGNED".equals(c.getStatus()) || "SIGNED_OFFLINE".equals(c.getStatus())) ? """
            <div style="margin-top:40px; padding:20px; border:2px solid #2e7d32; border-radius:8px; background:#f1f8e9;">
                <h3 style="color:#2e7d32; margin:0 0 10px 0;">✅ Electronically Signed</h3>
                <p><strong>Signed by:</strong> %s</p>
                <p><strong>Date:</strong> %s</p>
                <p><strong>IP Address:</strong> %s</p>
                <p style="font-size:12px; color:#666;">This electronic signature is legally binding under the Electronic Signatures in Global and National Commerce Act (E-SIGN Act).</p>
                %s
            </div>
            """.formatted(
                c.getSignedName(),
                c.getSignedAt() != null ? dtf.format(c.getSignedAt()) : "—",
                c.getSignerIp() != null ? c.getSignerIp() : "—",
                c.getSignatureData() != null
                    ? "<img src='" + c.getSignatureData() + "' style='border:1px solid #ccc; max-width:300px; margin-top:10px;' alt='Signature'/>"
                    : ""
            ) : """
            <div style="margin-top:40px; padding:20px; border:1px dashed #ccc; border-radius:8px;">
                <p style="color:#666;">⏳ Awaiting customer signature</p>
            </div>
            """;

        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8"/>
                <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                <title>MCR Car Rental Agreement</title>
                <style>
                    body { font-family: Arial, sans-serif; max-width: 800px; margin: 0 auto; padding: 20px; color: #333; }
                    h1 { color: #1976d2; border-bottom: 3px solid #1976d2; padding-bottom: 10px; }
                    h2 { color: #1565c0; margin-top: 30px; }
                    table { width: 100%%; border-collapse: collapse; margin: 10px 0; }
                    td { padding: 8px 12px; border: 1px solid #ddd; }
                    td:first-child { font-weight: bold; background: #f5f5f5; width: 40%%; }
                    .amount { font-size: 1.1em; font-weight: bold; color: #1976d2; }
                    .terms { font-size: 13px; line-height: 1.6; color: #555; }
                    .header { display: flex; justify-content: space-between; align-items: flex-start; }
                    .logo { font-size: 24px; font-weight: bold; color: #1976d2; }
                    .tag { display: inline-block; background: #e3f2fd; color: #1976d2; padding: 2px 8px; border-radius: 4px; font-size: 12px; }
                </style>
            </head>
            <body>
                <div class="header">
                    <div>
                        <div class="logo">MCR Car Rental</div>
                        <div style="font-size:13px; color:#666;">%s</div>
                        <div style="font-size:13px; color:#666;">%s | %s</div>
                    </div>
                    <div style="text-align:right;">
                        <div style="font-size:20px; font-weight:bold;">RENTAL AGREEMENT</div>
                        <div style="color:#666;">Contract #%s</div>
                        <div><span class="tag" style="background:%s;color:white;">%s</span></div>
                    </div>
                </div>

                <h2>Renter Information</h2>
                <table>
                    <tr><td>Full Name</td><td>%s</td></tr>
                    <tr><td>Email</td><td>%s</td></tr>
                    <tr><td>Phone</td><td>%s</td></tr>
                    <tr><td>Address</td><td>%s</td></tr>
                    <tr><td>Driver License</td><td>%s (%s)</td></tr>
                </table>

                <h2>Vehicle & Rental Details</h2>
                <table>
                    <tr><td>Vehicle</td><td>%s</td></tr>
                    <tr><td>Pickup Date & Time</td><td>%s at %s</td></tr>
                    <tr><td>Return Date & Time</td><td>%s at %s</td></tr>
                    <tr><td>Mileage</td><td>%s</td></tr>
                    %s
                    %s
                </table>

                <h2>Payment Summary</h2>
                <table>
                    <tr><td>Daily Rate</td><td>$%.2f/day</td></tr>
                    <tr><td>Total Rental Amount</td><td class="amount">$%.2f</td></tr>
                    <tr><td>Security Deposit</td><td>$%.2f (refundable)</td></tr>
                    <tr><td>Cash Paid</td><td>$%.2f</td></tr>
                    <tr><td>Card/Online Paid</td><td>$%.2f</td></tr>
                    <tr><td>Balance Due</td><td class="amount">$%.2f</td></tr>
                </table>

                %s

                <h2>Terms & Conditions</h2>
                <div class="terms">
                    <p><strong>1. VEHICLE USE:</strong> The renter agrees to use the vehicle only for lawful purposes and in a careful and prudent manner. The vehicle shall not be used for racing, off-road driving, or any illegal activity.</p>
                    <p><strong>2. RIDESHARE:</strong> %s</p>
                    <p><strong>3. FUEL:</strong> Vehicle must be returned with the same fuel level as at pickup. Failure to do so will result in a refueling charge of $5.00/gallon.</p>
                    <p><strong>4. DAMAGE:</strong> The renter is responsible for all damage to the vehicle during the rental period, including but not limited to collision damage, theft, vandalism, and weather damage.</p>
                    <p><strong>5. TRAFFIC VIOLATIONS:</strong> The renter is responsible for all traffic violations, parking tickets, tolls, and related fees incurred during the rental period.</p>
                    <p><strong>6. RETURN:</strong> The vehicle must be returned at the agreed location and time. Late returns will be charged at the daily rate pro-rated hourly.</p>
                    <p><strong>7. SECURITY DEPOSIT:</strong> The security deposit will be refunded within 5-7 business days after vehicle inspection, provided no damage or violations are found.</p>
                    <p><strong>8. INSURANCE:</strong> The renter represents that they have adequate personal auto insurance coverage. MCR Car Rental is not responsible for personal injuries or third-party property damage.</p>
                    <p><strong>9. MILEAGE:</strong> %s</p>
                    <p><strong>10. GOVERNING LAW:</strong> This agreement shall be governed by the laws of the State of Texas.</p>
                </div>

                %s

                <div style="margin-top:40px; font-size:12px; color:#999; border-top:1px solid #eee; padding-top:10px;">
                    Generated by MCR Car Rental · %s · %s
                </div>
            </body>
            </html>
            """.formatted(
                businessAddress,
                businessPhone, businessEmail,
                c.getId() != null ? c.getId().substring(0, 8).toUpperCase() : "PENDING",
                "SIGNED_OFFLINE".equals(c.getStatus()) ? "#2e7d32" : "PENDING_SIGNATURE".equals(c.getStatus()) ? "#ed6c02" : "#1976d2",
                "SIGNED_OFFLINE".equals(c.getStatus()) ? "INFORMATIONAL COPY — SIGNED OFFLINE" : c.getStatus(),
                // Renter
                nvl(c.getRenterName()), nvl(c.getRenterEmail()), nvl(c.getRenterPhone()),
                nvl(c.getRenterAddress()),
                nvl(c.getRenterLicenseNumber()), nvl(c.getRenterLicenseState()),
                // Vehicle
                nvl(c.getVehicleName()),
                startFmt, nvl(c.getPickupTime()),
                endFmt, nvl(c.getDropoffTime()),
                mileageText,
                c.isRideshareAllowed() ? "<tr><td>Rideshare Use</td><td>✅ Rideshare use (Uber/Lyft/DoorDash) is PERMITTED</td></tr>" : "",
                c.getSpecialTerms() != null && !c.getSpecialTerms().isBlank()
                    ? "<tr><td>Special Terms</td><td>" + c.getSpecialTerms() + "</td></tr>" : "",
                // Payment
                c.getDailyRate(), c.getTotalAmount(), c.getDepositAmount(),
                c.getCashPaid(), c.getCardPaid(), c.getBalanceDue(),
                // Terms
                c.isRideshareAllowed()
                    ? "Rideshare use is permitted on this vehicle under the terms agreed. Renter must maintain active rideshare platform insurance during use."
                    : "Rideshare, ride-hailing, or commercial transportation use is strictly prohibited.",
                mileageText,
                // Signature
                signatureSection,
                // Extension addendum
                buildExtensionAddendum(c),
                // Footer
                businessName,
                dtf.format(Instant.now())
            );
    }

    private String nvl(String s) { return s != null ? s : "—"; }

    public String generateContract(
            com.mcr.rental.booking.model.Booking booking,
            String customerName, String customerEmail,
            String customerPhone, String vehicleMake,
            String vehicleModel, int vehicleYear, Object unused) {

        RentalContract c = new RentalContract();
        c.setBookingId(booking.getId());
        c.setUserId(booking.getUserId());
        c.setVehicleId(booking.getVehicleId());
        c.setVehicleName(vehicleYear + " " + vehicleMake + " " + vehicleModel);
        c.setRenterName(customerName);
        c.setRenterEmail(customerEmail);
        c.setRenterPhone(customerPhone != null ? customerPhone : "");
        String addr = booking.getRenterAddress() != null ? booking.getRenterAddress() : "";
        if (booking.getRenterCity() != null && !booking.getRenterCity().isBlank())
            addr += ", " + booking.getRenterCity();
        if (booking.getRenterState() != null && !booking.getRenterState().isBlank())
            addr += ", " + booking.getRenterState();
        if (booking.getRenterZip() != null && !booking.getRenterZip().isBlank())
            addr += " " + booking.getRenterZip();
        c.setRenterAddress(addr);
        c.setExtensions(booking.getExtensions() != null ? booking.getExtensions() : new java.util.ArrayList<>());
        c.setStartDate(booking.getStartDate() != null ? booking.getStartDate().toString() : "");
        c.setEndDate(booking.getEndDate() != null ? booking.getEndDate().toString() : "");
        c.setPickupTime(booking.getPickupTime());
        c.setDropoffTime(booking.getDropoffTime());
        c.setDailyRate(booking.getDailyRate());
        c.setTotalAmount(booking.getGrandTotal());
        c.setDepositAmount(booking.getDepositAmount());
        c.setMileageOption(booking.getMileageOption() != null ? booking.getMileageOption() : "UNLIMITED");
        c.setMilesPerDay(booking.getMilesPerDay());
        c.setExtraMileRate(booking.getExtraMileRate() != null ? booking.getExtraMileRate() : 0);
        c.setRideshareAllowed(booking.isRideshareBooking());
        c.setStatus("PENDING_SIGNATURE");
        return generateContractHtml(c);
    }


    private String buildExtensionAddendum(RentalContract c) {
        if (c.getExtensions() == null || c.getExtensions().isEmpty()) return "";
        java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter
            .ofPattern("MMM d, yyyy h:mm a")
            .withZone(java.time.ZoneId.of("America/Chicago"));
        StringBuilder sb = new StringBuilder();
        sb.append("""
            <div style="margin-top:30px;border:2px solid #1976d2;border-radius:8px;padding:20px;">
              <h2 style="color:#1976d2;margin-top:0;">📋 Extension Addendum</h2>
              <p style="color:#555;font-size:13px;">This addendum reflects approved extensions to the original rental agreement.
              All original terms and conditions remain in effect. No re-signing required.</p>
        """);
        int i = 1;
        for (com.mcr.rental.booking.model.BookingExtension ext : c.getExtensions()) {
            sb.append(String.format("""
              <div style="background:#f5f8ff;border-radius:6px;padding:14px;margin-bottom:12px;border-left:4px solid #1976d2;">
                <strong>Extension #%d</strong>
                <table style="width:100%%;border-collapse:collapse;margin-top:8px;">
                  <tr><td style="padding:4px 8px;color:#888;width:45%%;">Original Return Date</td>
                      <td style="padding:4px 8px;font-weight:bold;">%s</td></tr>
                  <tr style="background:#fff;"><td style="padding:4px 8px;color:#888;">New Return Date</td>
                      <td style="padding:4px 8px;font-weight:bold;color:#1976d2;">%s</td></tr>
                  <tr><td style="padding:4px 8px;color:#888;">Additional Days</td>
                      <td style="padding:4px 8px;">%d day%s</td></tr>
                  <tr style="background:#fff;"><td style="padding:4px 8px;color:#888;">Extension Cost</td>
                      <td style="padding:4px 8px;">$%.2f</td></tr>
                  <tr><td style="padding:4px 8px;color:#888;">Tax</td>
                      <td style="padding:4px 8px;">$%.2f</td></tr>
                  <tr style="background:#fff;"><td style="padding:4px 8px;color:#888;">Extension Total</td>
                      <td style="padding:4px 8px;font-weight:bold;color:#2e7d32;">$%.2f</td></tr>
                  <tr><td style="padding:4px 8px;color:#888;">Payment Method</td>
                      <td style="padding:4px 8px;"><span style="background:#e3f2fd;padding:2px 8px;border-radius:4px;font-size:12px;">%s</span></td></tr>
                </table>
              </div>
            """,
                i++,
                ext.getOriginalEndDate() != null ? dtf.format(ext.getOriginalEndDate()) : "—",
                ext.getNewEndDate()      != null ? dtf.format(ext.getNewEndDate())      : "—",
                ext.getAdditionalDays(),
                ext.getAdditionalDays() != 1 ? "s" : "",
                ext.getExtensionCost(),
                ext.getTaxAmount(),
                ext.getTotalCost(),
                ext.getPaymentMethod() != null ? ext.getPaymentMethod() : "—"
            ));
        }
        sb.append("</div>");
        return sb.toString();
    }

}