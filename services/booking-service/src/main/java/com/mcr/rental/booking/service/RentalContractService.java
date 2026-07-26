package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.RentalContract;
import com.mcr.rental.booking.repo.RentalContractRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class RentalContractService {

    private final RentalContractRepository contractRepo;

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("MM/dd/yyyy").withZone(ZoneId.of("America/Chicago"));
    private static final DateTimeFormatter DATETIME_FMT =
        DateTimeFormatter.ofPattern("MM/dd/yyyy h:mma").withZone(ZoneId.of("America/Chicago"));

    public RentalContractService(RentalContractRepository contractRepo) {
        this.contractRepo = contractRepo;
    }

    public String generateSigningToken(RentalContract c) {
        String token = UUID.randomUUID().toString();
        c.setSigningToken(token);
        c.setStatus("PENDING_SIGNATURE");
        c.setSentAt(Instant.now());
        contractRepo.save(c);
        return baseUrl + "/sign-contract/" + token;
    }

    public String generateContractHtml(RentalContract c) {
        String startDate  = c.getStartDate()  != null ? formatDate(c.getStartDate())  : "___________";
        String endDate    = c.getEndDate()    != null ? formatDate(c.getEndDate())    : "___________";
        String startTime  = c.getPickupTime() != null ? formatTime(c.getPickupTime()) : "___________";
        String endTime    = c.getDropoffTime()!= null ? formatTime(c.getDropoffTime()): "___________";
        String signedName = c.getSignedName() != null ? c.getSignedName() : "";
        String signedAt   = c.getSignedAt()   != null ? DATETIME_FMT.format(c.getSignedAt()) : "";
        boolean isSigned  = "SIGNED".equals(c.getStatus()) || "SIGNED_OFFLINE".equals(c.getStatus());

        String sigBox = isSigned
            ? "<div style=\'font-family:cursive;font-size:22px;color:#1a237e;border-bottom:2px solid #333;padding:4px 0;min-width:180px;display:inline-block;\'>" + signedName + "</div>"
            + (signedAt.isBlank() ? "" : "<div style=\'font-size:10px;color:#666;margin-top:2px;\'>Signed: " + signedAt + "</div>")
            : "<div style=\'border-bottom:2px solid #333;min-width:180px;height:28px;display:inline-block;\'></div>";

        double cashPaid  = c.getCashPaid();
        double cardPaid  = c.getCardPaid();
        double totalPaid = cashPaid + cardPaid;
        double balance   = Math.max(0, c.getTotalAmount() - totalPaid);
        double deposit   = c.getDepositAmount();
        double baseRate  = c.getDailyRate();

        int rentalDays = 1;
        try {
            if (c.getStartDate() != null && c.getEndDate() != null) {
                Instant s = Instant.parse(c.getStartDate());
                Instant e = Instant.parse(c.getEndDate());
                rentalDays = (int) Math.max(1, java.time.Duration.between(s, e).toDays());
            }
        } catch (Exception ignored) {}

        String milesPolicy    = c.getMileageOption() != null && c.getMileageOption().contains("UNLIMITED")
            ? "Unlimited" : (c.getMilesPerDay() != null ? c.getMilesPerDay() + " miles/day" : "Unlimited");
        String overMileCharge = (c.getExtraMileRate() != null && c.getExtraMileRate() > 0)
            ? "$" + String.format("%.2f", c.getExtraMileRate()) + "/mile" : "N/A";
        String rideshareText  = c.isRideshareAllowed()
            ? "<span style=\'color:#2e7d32;font-weight:bold;\'>PERMITTED</span> — Uber/Lyft/DoorDash allowed"
            : "<span style=\'color:#c62828;font-weight:bold;\'>NOT PERMITTED</span> — No rideshare use";
        String rideshareTC    = c.isRideshareAllowed()
            ? "Rideshare use (Uber, Lyft, DoorDash) is PERMITTED under this agreement. Renter must maintain active rideshare platform insurance during use."
            : "Rideshare, ride-hailing, or any commercial transportation use is STRICTLY PROHIBITED. Any violation voids this agreement.";
        String specialTermsHtml = (c.getSpecialTerms() != null && !c.getSpecialTerms().isBlank())
            ? "<div style=\'background:#fff8e1;border:1px solid #ffc107;padding:10px;font-size:11px;margin:8px 0;\'><strong>Special Terms:</strong> " + c.getSpecialTerms() + "</div>"
            : "";
        String bookingShortId = c.getBookingId() != null
            ? c.getBookingId().substring(Math.max(0, c.getBookingId().length()-8)).toUpperCase() : "N/A";
        String renterName  = c.getRenterName()  != null ? c.getRenterName()  : "";
        String renterEmail = c.getRenterEmail() != null ? c.getRenterEmail() : "";
        String renterPhone = c.getRenterPhone() != null ? c.getRenterPhone() : "";
        String licNum      = c.getRenterLicenseNumber() != null ? c.getRenterLicenseNumber() : "";
        String licState    = c.getRenterLicenseState()  != null ? c.getRenterLicenseState()  : "TX";
        String vehName     = c.getVehicleName() != null ? c.getVehicleName() : "";
        String dayS        = rentalDays == 1 ? "" : "s";
        String balColor    = balance > 0.01 ? "#c62828" : "#2e7d32";
        String todayStr    = DATE_FMT.format(Instant.now());
        String nowStr      = DATETIME_FMT.format(Instant.now());

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"/><style>");
        sb.append("*{margin:0;padding:0;box-sizing:border-box;}");
        sb.append("body{font-family:Arial,sans-serif;font-size:11px;color:#222;background:white;}");
        sb.append(".page{max-width:820px;margin:0 auto;padding:20px;}");
        sb.append(".hdr{background:#1565C0;color:white;padding:12px 20px;display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;}");
        sb.append(".hdr h1{font-size:20px;font-weight:800;}");
        sb.append(".sec{background:#f5f5f5;border-left:4px solid #1565C0;padding:5px 10px;font-weight:700;font-size:12px;margin:12px 0 6px;text-transform:uppercase;letter-spacing:0.5px;}");
        sb.append("table.d{width:100%;border-collapse:collapse;}");
        sb.append("table.d td{padding:4px 8px;border:1px solid #e0e0e0;vertical-align:top;}");
        sb.append("table.d td.l{background:#fafafa;font-weight:600;width:140px;color:#444;}");
        sb.append(".two{display:grid;grid-template-columns:1fr 1fr;gap:16px;}");
        sb.append(".ins-row{display:flex;align-items:flex-start;gap:8px;padding:6px 0;border-bottom:1px solid #f0f0f0;}");
        sb.append(".ins-box{width:20px;height:20px;border:2px solid #333;flex-shrink:0;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:14px;}");
        sb.append(".ct{width:100%;border-collapse:collapse;}");
        sb.append(".ct td{padding:4px 8px;border:1px solid #e0e0e0;}");
        sb.append(".ct .tr td{font-weight:700;background:#e3f2fd;}");
        sb.append(".sig{display:flex;gap:24px;align-items:flex-end;margin:8px 0;}");
        sb.append(".sb{flex:1;} .sb .lbl{font-size:10px;color:#666;margin-bottom:4px;}");
        sb.append(".db{border:2px solid #333;padding:8px 16px;text-align:center;min-width:80px;}");
        sb.append(".tc-s{margin-top:24px;border-top:3px solid #1565C0;padding-top:16px;}");
        sb.append(".tc-t{font-size:16px;font-weight:800;text-align:center;text-transform:uppercase;letter-spacing:1px;margin-bottom:12px;}");
        sb.append(".tc-i{margin-bottom:8px;} .tc-i h4{font-size:11px;font-weight:700;margin-bottom:3px;text-decoration:underline;}");
        sb.append(".tc-i p{font-size:10px;line-height:1.5;color:#333;}");
        sb.append(".nb{border:2px solid #1565C0;padding:10px;margin:10px 0;font-size:10px;line-height:1.5;}");
        sb.append(".ex{background:#fff8e1;border:1px solid #ffc107;padding:10px;margin:10px 0;}");
        sb.append(".ex h4{color:#e65100;font-size:11px;margin-bottom:6px;text-decoration:underline;}");
        sb.append(".ex ol{padding-left:16px;font-size:10px;line-height:1.8;}");
        sb.append(".pf{text-align:center;font-size:10px;color:#888;margin-top:20px;padding-top:8px;border-top:1px solid #eee;}");
        sb.append("</style></head><body><div class=\"page\">");

        // Header
        sb.append("<div class=\"hdr\">");
        sb.append("<div><h1>MCR Car Rental</h1>");
        sb.append("<div style=\"font-size:11px;opacity:0.85;\">900 S Preston Rd Ste 50-331, Prosper, TX 75078</div>");
        sb.append("<div style=\"font-size:11px;opacity:0.85;\">(469) 215-5413 | support@drivemcr.com</div></div>");
        sb.append("<div style=\"text-align:right;\">");
        sb.append("<div style=\"font-size:13px;font-weight:700;\">RENTAL AGREEMENT</div>");
        sb.append("<div style=\"font-size:18px;font-weight:800;\">#").append(bookingShortId).append("</div>");
        sb.append("<div style=\"font-size:10px;opacity:0.85;\">Printed: ").append(nowStr).append("</div></div></div>");

        // Driver details
        sb.append("<div class=\"sec\">Driver / Account Holder Details</div>");
        sb.append("<table class=\"d\">");
        sb.append("<tr><td class=\"l\">Full Name</td><td><strong>").append(renterName).append("</strong></td>");
        sb.append("<td class=\"l\">Email</td><td>").append(renterEmail).append("</td></tr>");
        sb.append("<tr><td class=\"l\">Telephone</td><td>").append(renterPhone).append("</td>");
        sb.append("<td class=\"l\">Licence No</td><td>").append(licNum).append(" State: ").append(licState).append("</td></tr>");
        sb.append("<tr><td class=\"l\">Rental Start</td><td><strong>").append(startDate).append(" ").append(startTime).append("</strong></td>");
        sb.append("<td class=\"l\">Rental End</td><td><strong>").append(endDate).append(" ").append(endTime).append("</strong></td></tr>");
        sb.append("<tr><td class=\"l\">Rental Days</td><td><strong>").append(rentalDays).append(" day").append(dayS).append("</strong></td>");
        sb.append("<td class=\"l\">Agreement Date</td><td>").append(todayStr).append("</td></tr>");
        sb.append("</table>");

        // Two column: vehicle + charges
        sb.append("<div class=\"two\" style=\"margin-top:12px;\">");

        // Vehicle details
        sb.append("<div><div class=\"sec\">Vehicle / Rental Details</div>");
        sb.append("<table class=\"d\">");
        sb.append("<tr><td class=\"l\">Vehicle</td><td><strong>").append(vehName).append("</strong></td></tr>");
        sb.append("<tr><td class=\"l\">Fuel Type</td><td>GASOLINE</td></tr>");
        sb.append("<tr><td class=\"l\">Mileage</td><td>").append(milesPolicy).append("</td></tr>");
        sb.append("<tr><td class=\"l\">Over Mile Charge</td><td>").append(overMileCharge).append("</td></tr>");
        sb.append("<tr><td class=\"l\">Start Miles</td><td>_______________</td></tr>");
        sb.append("<tr><td class=\"l\">End Miles</td><td>_______________</td></tr>");
        sb.append("<tr><td class=\"l\">Miles Driven</td><td>_______________</td></tr>");
        sb.append("<tr><td class=\"l\">Rideshare</td><td>").append(rideshareText).append("</td></tr>");
        sb.append("</table></div>");

        // Charges
        sb.append("<div><div class=\"sec\">Charges</div>");
        sb.append("<table class=\"ct\">");
        sb.append("<tr><td>Daily Rate (").append(rentalDays).append(" day").append(dayS).append(" x $").append(String.format("%.2f", baseRate)).append(")</td>");
        sb.append("<td style=\"text-align:right;\">$").append(String.format("%.2f", baseRate * rentalDays)).append("</td></tr>");
        sb.append("<tr><td>Security Deposit</td><td style=\"text-align:right;\">$").append(String.format("%.2f", deposit)).append("</td></tr>");
        sb.append("<tr><td>Tax</td><td style=\"text-align:right;color:#666;\">Included</td></tr>");
        sb.append("<tr class=\"tr\"><td>TOTAL</td><td style=\"text-align:right;font-size:13px;\">$").append(String.format("%.2f", c.getTotalAmount())).append("</td></tr>");
        sb.append("<tr><td>Cash Paid</td><td style=\"text-align:right;color:#2e7d32;\">$").append(String.format("%.2f", cashPaid)).append("</td></tr>");
        sb.append("<tr><td>Card Paid</td><td style=\"text-align:right;color:#1565C0;\">$").append(String.format("%.2f", cardPaid)).append("</td></tr>");
        sb.append("<tr class=\"tr\"><td>Balance Due</td><td style=\"text-align:right;color:").append(balColor).append(";\">$").append(String.format("%.2f", balance)).append("</td></tr>");
        sb.append("</table></div></div>");

        // Insurance
        sb.append("<div class=\"sec\">Insurance &amp; Coverage Options</div><div style=\"padding:6px 0;\">");
        sb.append("<div class=\"ins-row\"><div class=\"ins-box\">N</div><div><strong>COLLISION DAMAGE WAIVER (CDW)</strong><br/>");
        sb.append("<span style=\"font-size:10px;color:#555;\">Declining CDW means you are fully responsible for all damage to or loss of the vehicle. CDW does not cover glass, tires, keys, theft or acts of nature.</span></div></div>");
        sb.append("<div class=\"ins-row\"><div class=\"ins-box\">N</div><div><strong>RENTAL CAR LIABILITY INSURANCE (RCLI)</strong><br/>");
        sb.append("<span style=\"font-size:10px;color:#555;\">Renter must maintain their own valid insurance at all times. MCR Car Rental does not provide insurance under this agreement unless specifically purchased.</span></div></div>");
        sb.append("<div class=\"ins-row\"><div class=\"ins-box\">N</div><div><strong>TOLLS</strong><br/>");
        sb.append("<span style=\"font-size:10px;color:#555;\">All tolls during the rental are the renter's responsibility. Any toll violations will result in a $25 admin fee plus the toll amount.</span></div></div></div>");

        // Damage liability
        sb.append("<div class=\"sec\">Damage Liability</div>");
        sb.append("<p style=\"font-size:10px;color:#444;margin-bottom:8px;\">Initial below to indicate whether you accept or refuse the damage waiver.</p>");
        sb.append("<div style=\"display:flex;gap:16px;margin:8px 0;\">");
        sb.append("<div class=\"db\"><div style=\"height:28px;\"></div><div style=\"font-size:10px;\">Accepted</div></div>");
        sb.append("<div class=\"db\"><div style=\"height:28px;\"></div><div style=\"font-size:10px;\">Refused</div></div>");
        sb.append("<div class=\"db\" style=\"min-width:200px;\"><div style=\"height:28px;\"></div><div style=\"font-size:10px;\">Excess / Full Replacement Value</div></div></div>");

        // Additional drivers
        sb.append("<div class=\"sec\">Additional Drivers</div>");
        sb.append("<table class=\"d\" style=\"margin-bottom:8px;\">");
        sb.append("<tr><td class=\"l\">Driver 2 Name</td><td>&nbsp;</td><td class=\"l\">Licence No</td><td>&nbsp;</td></tr></table>");

        // Special terms
        sb.append(specialTermsHtml);

        // Signatures
        sb.append("<div class=\"sec\">Signatures</div>");
        sb.append("<div class=\"sig\">");
        sb.append("<div class=\"sb\"><div class=\"lbl\">Signature of Driver</div>").append(sigBox).append("</div>");
        sb.append("<div class=\"sb\"><div class=\"lbl\">Print Name</div><div style=\"border-bottom:2px solid #333;padding:4px 0;min-width:180px;\">").append(renterName).append("</div></div>");
        sb.append("<div class=\"sb\"><div class=\"lbl\">Date</div><div style=\"border-bottom:2px solid #333;padding:4px 0;min-width:120px;\">").append(isSigned ? signedAt : "").append("</div></div></div>");
        sb.append("<div style=\"margin-top:8px;font-size:10px;\"><strong>MCR Representative:</strong>");
        sb.append("<span style=\"border-bottom:1px solid #333;display:inline-block;min-width:150px;margin-left:8px;\">&nbsp;</span>");
        sb.append("&nbsp;&nbsp;<strong>Initials:</strong><span style=\"border-bottom:1px solid #333;display:inline-block;min-width:60px;margin-left:4px;\">&nbsp;</span></div>");

        // Legal notice
        sb.append("<div class=\"nb\" style=\"margin-top:12px;\">");
        sb.append("<strong>The valid and collectible liability insurance and personal injury protection insurance of any authorized ");
        sb.append("rental or leasing driver is primary for the limits of liability and personal injury protection coverage ");
        sb.append("required by Texas Transportation Code and applicable state statutes.</strong></div>");

        // CDW Exclusions
        sb.append("<div class=\"ex\">");
        sb.append("<h4>EXCLUDED FROM CDW — RENTER IS TOTALLY RESPONSIBLE FOR THE FOLLOWING:</h4><ol>");
        sb.append("<li>Windshield and all other glass.</li>");
        sb.append("<li>Loss/damage/theft of radio/stereo equipment and antenna.</li>");
        sb.append("<li>Interior damage including burns to seats, carpets or other damage.</li>");
        sb.append("<li>Damage to wheels, tires, rims or hubcaps.</li>");
        sb.append("<li>Vandalism damage of any kind to the vehicle.</li>");
        sb.append("<li>Personal effects within or from the vehicle.</li>");
        sb.append("<li>All overhead damage resulting from any incident (roof, roof bars, antenna, etc.).</li>");
        sb.append("<li>Damage to the underside of the vehicle.</li>");
        sb.append("<li>Recovery and storage costs.</li>");
        sb.append("<li>Keys, theft or acts of nature.</li></ol></div>");

        // T&C
        sb.append("<div class=\"tc-s\">");
        sb.append("<div class=\"tc-t\">Terms &amp; Conditions</div>");
        sb.append("<div class=\"tc-i\"><h4>1. Drivers</h4><p>In no event shall the vehicle be used or driven by any person other than the Renter named on this agreement, or a qualified licensed driver over 21 years of age added as an additional driver.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>2. Prohibited Use</h4><p>Prohibited uses include: driving under the influence; off-road use; towing anything; transporting hazardous materials; use for illegal purposes; and re-renting the vehicle to any other person. IN NO EVENT SHALL RENTER SUB-RENT OR RE-LEASE THE VEHICLE TO ANOTHER PERSON OR CORPORATION.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>3. Return of Vehicle</h4><p>The vehicle shall be returned to MCR Car Rental on the date and time shown on this agreement. A LATE RETURN FEE and RATE CHANGE MAY APPLY if the vehicle is not returned on time. In no event may Renter keep the vehicle for more than thirty (30) days without written permission.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>4. Responsibility for Loss or Damage</h4><p>Regardless of fault, Renter is responsible for all loss or damage to the vehicle including mechanical damage, vandalism, weather, road conditions, acts of nature and diminution of value; except for ordinary wear and tear.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>5. Payment of Charges</h4><p>RENTER AUTHORIZES MCR CAR RENTAL TO PROCESS A CREDIT CARD VOUCHER IN HIS/HER NAME FOR ALL CHARGES MADE UNDER THIS AGREEMENT, including mileage charges, taxes, permits, tolls, fines, penalties, court costs, attorney fees, and all charges for damage or loss of the vehicle.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>6. Vehicle Insurance</h4><p>Renter represents and warrants that he/she is currently insured with at least minimum coverage required by state law. MCR Car Rental is not providing any insurance coverage under this agreement unless specifically purchased.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>7. Accidents</h4><p>Renter shall immediately report any accident to MCR Car Rental at (469) 215-5413. A police report must be obtained within 24 hours of any road traffic incident. Failure to produce such report will void any CDW/LDW taken.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>8. Repairs</h4><p>Renter shall not permit any repairs to the vehicle or suffer any lien to be placed upon it without Lessor's written consent.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>9. Default</h4><p>In the event Renter breaches any provision of this Agreement, MCR Car Rental may terminate this Agreement without notice and repossess the vehicle. Renter shall be liable for all damages, costs, claims and liabilities incurred.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>10. Additional Charges</h4><p>Renter agrees to pay additional charges including: late fees; toll violations ($25 admin fee + toll); traffic offenses ($50 admin fee + penalty); lost keys (at cost + admin fee); cleaning fee up to $250 for excessively dirty vehicle; fuel charges if returned with less fuel.</p></div>");
        sb.append("<div class=\"tc-i\"><h4>11. Rideshare Policy</h4><p>").append(rideshareTC).append("</p></div>");
        sb.append("<div class=\"tc-i\"><h4>12. Indemnity</h4><p>Renter releases and holds MCR Car Rental, its agents and employees, harmless from all claims and loss or damage to any property left in, on, or about the vehicle, either before or after its return.</p></div>");
        sb.append("</div>");

        // Emergency contact
        sb.append("<div style=\"border:2px solid #1565C0;padding:10px;margin:12px 0;text-align:center;font-size:11px;\">");
        sb.append("<strong>Emergency / Breakdown: (469) 215-5413</strong><br/>");
        sb.append("<span style=\"font-size:10px;\">In the event of an accident, call immediately and exchange details with all third parties.</span></div>");

        // Final signature
        sb.append("<div style=\"margin-top:20px;padding-top:12px;border-top:2px solid #333;\">");
        sb.append("<p style=\"font-size:10px;margin-bottom:8px;\">I have fully read the above and understand my responsibilities and conditions of rental whilst I have the rental vehicle.</p>");
        sb.append("<div class=\"sig\">");
        sb.append("<div class=\"sb\"><div class=\"lbl\">Rental/Driver Signature</div>").append(sigBox).append("</div>");
        sb.append("<div class=\"sb\"><div class=\"lbl\">Name</div><div style=\"border-bottom:2px solid #333;padding:4px 0;min-width:180px;font-weight:700;\">").append(renterName).append("</div></div>");
        sb.append("<div class=\"sb\"><div class=\"lbl\">Date</div><div style=\"border-bottom:2px solid #333;padding:4px 0;min-width:120px;\">").append(isSigned ? signedAt : "").append("</div></div></div>");
        sb.append("<div style=\"margin-top:8px;font-size:10px;\">");
        sb.append("<strong>MCR Representative Initials:</strong><span style=\"border-bottom:1px solid #333;display:inline-block;min-width:80px;margin-left:8px;\">&nbsp;</span>");
        sb.append("&nbsp;&nbsp;<strong>RA No.:</strong> #").append(bookingShortId).append("</div></div>");

        sb.append("<div class=\"pf\">&copy; MCR Car Rental | 900 S Preston Rd Ste 50-331, Prosper, TX 75078 | (469) 215-5413 | drivemcr.com</div>");
        sb.append("</div></body></html>");
        return sb.toString();
    }

    private String formatDate(String isoStr) {
        try { return DATE_FMT.format(Instant.parse(isoStr)); }
        catch (Exception e) { return isoStr; }
    }

    private String formatTime(String time) {
        if (time == null || time.isBlank()) return "";
        try {
            String[] parts = time.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            String ampm = h >= 12 ? "PM" : "AM";
            int h12 = h % 12; if (h12 == 0) h12 = 12;
            return String.format("%d:%02d%s", h12, m, ampm);
        } catch (Exception e) { return time; }
    }

    public String generateContract(com.mcr.rental.booking.model.Booking booking,
                                    String customerName, String customerEmail,
                                    String customerPhone, String vehicleMake,
                                    String vehicleModel, int vehicleYear,
                                    String specialTerms) {
        RentalContract c = new RentalContract();
        c.setBookingId(booking.getId());
        c.setUserId(booking.getUserId());
        c.setVehicleId(booking.getVehicleId());
        c.setVehicleName(vehicleYear + " " + vehicleMake + " " + vehicleModel);
        c.setRenterName(customerName);
        c.setRenterEmail(customerEmail);
        c.setRenterPhone(customerPhone);
        c.setStartDate(booking.getStartDate() != null ? booking.getStartDate().toString() : null);
        c.setEndDate(booking.getEndDate()     != null ? booking.getEndDate().toString()   : null);
        c.setPickupTime(booking.getPickupTime());
        c.setDropoffTime(booking.getDropoffTime());
        c.setDailyRate(booking.getDailyRate());
        c.setTotalAmount(booking.getGrandTotal());
        c.setDepositAmount(booking.getDepositAmount());
        c.setMileageOption(booking.getMileageOption());
        c.setMilesPerDay(booking.getMilesPerDay());
        c.setExtraMileRate(booking.getExtraMileRate() != null ? booking.getExtraMileRate() : 0);
        c.setRideshareAllowed(booking.isRideshareBooking());
        c.setSpecialTerms(specialTerms != null ? specialTerms : "");
        return generateContractHtml(c);
    }
}
