package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.service.SmsService;
import com.stripe.Stripe;
import com.stripe.model.Invoice;
import com.stripe.model.InvoiceItem;
import com.stripe.param.InvoiceCreateParams;
import com.stripe.param.InvoiceItemCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * AutoExtendScheduler — runs daily at 2pm CST (20:00 UTC).
 * Finds CONFIRMED DAILY bookings with autoExtend=true ending within 24 hours.
 * Generates a 1-day Stripe invoice and emails admin the payment link to text to customer.
 * When customer pays, the invoice.paid webhook auto-advances the end date.
 */
@Component
public class AutoExtendScheduler {

    private final BookingRepository   bookingRepo;
    private final BookingEmailService emailService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;
    private final SmsService          smsService;

    @Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${app.base-url:https://drivemcr.com}")
    private String baseUrl;

    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("MMM d, yyyy h:mma z")
            .withZone(ZoneId.of("America/Chicago"));

    public AutoExtendScheduler(BookingRepository bookingRepo,
                                BookingEmailService emailService,
                                UserClient userClient,
                                VehicleClient vehicleClient,
                                SmsService smsService) {
        this.bookingRepo   = bookingRepo;
        this.emailService  = emailService;
        this.userClient    = userClient;
        this.vehicleClient = vehicleClient;
        this.smsService    = smsService;
    }

    @Scheduled(cron = "0 0 20 * * *") // 2pm CST daily // run every 2 minutes for testing // 2:40pm CST = 20:40 UTC — test run
    public void generateAutoExtensionInvoices() {
        System.out.println("[AutoExtend] *** SCHEDULER FIRED ***");
        Stripe.apiKey = stripeSecretKey;
        Instant now   = Instant.now();
        Instant in24h = now.plus(24, ChronoUnit.HOURS);

        List<Booking> candidates = bookingRepo.findByStatus("CONFIRMED");
        System.out.println("[AutoExtend] Checking " + candidates.size() + " confirmed bookings...");

        for (Booking b : candidates) {
            try {
                // Only process bookings with autoExtend=true
                if (!b.isAutoExtend()) continue;
                if (!"DAILY".equals(b.getRentalType())) continue;
                if (b.getEndDate() == null) continue;

                // Only if ending within 24 hours
                if (b.getEndDate().isBefore(now) || b.getEndDate().isAfter(in24h)) continue;

                // Skip if already has pending extension
                if ("PENDING_PAYMENT".equals(b.getExtensionPaymentStatus())
                    || "BALANCE_DUE".equals(b.getExtensionPaymentStatus())) {
                    System.out.println("[AutoExtend] Booking " + b.getId()
                        + " already has pending extension — skipping");
                    continue;
                }

                // Require stripeCustomerId
                String stripeCustomerId = b.getStripeCustomerId();
                if (stripeCustomerId == null || stripeCustomerId.isBlank()) {
                    System.err.println("[AutoExtend] No stripeCustomerId for booking "
                        + b.getId() + " — skipping");
                    continue;
                }

                System.out.println("[AutoExtend] Generating invoice for booking " + b.getId());

                // Calculate 1-day cost
                double dailyRate      = b.getDailyRate();
                double taxAmount      = Math.round(dailyRate * (b.getTaxRate() / 100.0) * 100.0) / 100.0;
                double extensionTotal = Math.round((dailyRate + taxAmount) * 100.0) / 100.0;
                Instant newEndDate    = b.getEndDate().plus(1, ChronoUnit.DAYS);
                String newEndDateStr  = newEndDate.toString();
                String shortId        = b.getId().substring(Math.max(0, b.getId().length() - 8)).toUpperCase();

                VehicleDto vehicle  = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName  = vehicle != null
                    ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                    : "vehicle";

                // Step 1: Create invoice first
                InvoiceCreateParams invoiceParams = InvoiceCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setCollectionMethod(InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
                    .setDaysUntilDue(0L)
                    .putMetadata("bookingId", b.getId())
                    .putMetadata("extensionDays", "1")
                    .putMetadata("newEndDate", newEndDateStr)
                    .build();
                Invoice invoice = Invoice.create(invoiceParams);

                // Step 2: Add line item to the invoice
                InvoiceItemCreateParams itemParams = InvoiceItemCreateParams.builder()
                    .setCustomer(stripeCustomerId)
                    .setInvoice(invoice.getId())
                    .setAmount(Math.round(extensionTotal * 100.0))
                    .setCurrency("usd")
                    .setDescription("MCR Car Rental — Daily Extension #" + shortId
                        + " (" + vehicleName + ")"
                        + " → " + DATE_FMT.format(newEndDate))
                    .build();
                InvoiceItem.create(itemParams);

                // Step 3: Finalize the invoice
                invoice = invoice.finalizeInvoice();

                // Update booking with pending extension
                b.setPendingExtensionEndDate(newEndDateStr);
                b.setPendingExtensionCost(dailyRate);
                b.setPendingExtensionTax(taxAmount);
                b.setPendingExtensionTotal(extensionTotal);
                b.setExtensionPaymentStatus("PENDING_PAYMENT");
                b.setExtensionReminder1Sent(false);
                b.setExtensionReminder2Sent(false);
                bookingRepo.save(b);

                // Email admin with invoice link to text to customer
                String invoiceUrl    = invoice.getHostedInvoiceUrl();
                String customerName  = userClient.getUserName(b.getUserId());
                String customerPhone = null;
                try { customerPhone = userClient.getUserPhone(b.getUserId()); } catch (Exception ignored) {}

                emailService.sendRawEmail("support@drivemcr.com",
                    "Auto Extension Invoice — Booking #" + shortId + " ($" + String.format("%.2f", extensionTotal) + ")",
                    "<div style='font-family:Arial;padding:20px;max-width:600px;'>"
                    + "<h2 style='color:#1565C0;'>Auto Extension Invoice Generated</h2>"
                    + "<p>A daily extension invoice has been auto-generated. Text the link below to the customer.</p>"
                    + "<table style='border-collapse:collapse;width:100%;margin-bottom:16px;'>"
                    + "<tr><td style='padding:8px;color:#666;background:#f5f5f5;'>Customer</td><td style='padding:8px;font-weight:bold;'>" + customerName + "</td></tr>"
                    + "<tr><td style='padding:8px;color:#666;'>Phone</td><td style='padding:8px;'>" + (customerPhone != null ? customerPhone : "N/A") + "</td></tr>"
                    + "<tr><td style='padding:8px;color:#666;background:#f5f5f5;'>Booking</td><td style='padding:8px;'>#" + shortId + "</td></tr>"
                    + "<tr><td style='padding:8px;color:#666;'>Vehicle</td><td style='padding:8px;'>" + vehicleName + "</td></tr>"
                    + "<tr><td style='padding:8px;color:#666;background:#f5f5f5;'>Extension</td><td style='padding:8px;'>+1 day to " + DATE_FMT.format(newEndDate) + "</td></tr>"
                    + "<tr><td style='padding:8px;color:#666;'>Amount</td><td style='padding:8px;font-weight:bold;color:#2e7d32;'>$" + String.format("%.2f", extensionTotal) + "</td></tr>"
                    + "</table>"
                    + "<div style='background:#e3f2fd;border-radius:8px;padding:16px;margin-bottom:16px;'>"
                    + "<p style='margin:0 0 8px;font-weight:bold;'>Text this to " + (customerPhone != null ? customerPhone : "customer") + ":</p>"
                    + "<p style='margin:0;font-size:13px;'>Hi, your MCR rental ends today. Pay $" + String.format("%.2f", extensionTotal) + " to extend 1 more day: " + invoiceUrl + "</p>"
                    + "</div>"
                    + "<p style='color:#666;font-size:12px;'>Full invoice URL: <a href='" + invoiceUrl + "'>" + invoiceUrl + "</a></p>"
                    + "</div>");

                // Send SMS to customer with payment link
                try {
                    String smsPhone = userClient.getUserPhone(b.getUserId());
                    if (smsPhone != null && !smsPhone.isBlank()) {
                        String smsBody = "Hi " + (customerName != null ? customerName.split(" ")[0] : "there") + ", your MCR daily rental invoice of $"
                            + String.format("%.2f", extensionTotal)
                            + " is ready. Tap to pay and keep your vehicle: " + invoiceUrl;
                        boolean smsSent = smsService.send(smsPhone, smsBody);
                        if (smsSent) {
                            System.out.println("[AutoExtend] SMS sent to " + smsPhone);
                        }
                    }
                } catch (Exception smsEx) {
                    System.err.println("[AutoExtend] SMS failed: " + smsEx.getMessage());
                }

                System.out.println("[AutoExtend] Invoice generated for booking " + b.getId()
                    + " amount=$" + extensionTotal + " newEndDate=" + newEndDateStr);

            } catch (Exception e) {
                System.err.println("[AutoExtend] Failed for booking " + b.getId() + ": " + e.getMessage());
            }
        }
    }

    /**
     * Daily 10am Central: text DAILY renters whose trip ends soon so they can just reply 1 to extend.
     * Auto-extend renters are skipped here because they already get the automatic invoice text.
     */
    @Scheduled(cron = "0 0 10 * * *", zone = "America/Chicago")
    public void sendExtendPrompts() {
        Instant now  = Instant.now();
        Instant from = now.minus(1, ChronoUnit.HOURS);
        Instant to   = now.plus(26, ChronoUnit.HOURS);
        int sent = 0;
        for (Booking b : bookingRepo.findByStatus("CONFIRMED")) {
            try {
                if (!"DAILY".equals(b.getRentalType()) || b.getEndDate() == null) continue;
                if (b.isAutoExtend()) continue;
                if (b.getEndDate().isBefore(from) || b.getEndDate().isAfter(to)) continue;
                String st = b.getExtensionPaymentStatus();
                if ("PENDING_PAYMENT".equals(st) || "BALANCE_DUE".equals(st)) continue;
                String phone = userClient.getUserPhone(b.getUserId());
                if (phone == null || phone.isBlank()) continue;
                double rate  = b.getDailyRate();
                double tax   = Math.round(rate * (b.getTaxRate() / 100.0) * 100.0) / 100.0;
                double total = Math.round((rate + tax) * 100.0) / 100.0;
                String name  = userClient.getUserName(b.getUserId());
                String first = (name != null && !name.isBlank()) ? name.split(" ")[0] : "there";
                String body  = "Hi " + first + ", your MCR rental is due back " + DATE_FMT.format(b.getEndDate())
                    + ". Reply 1 to extend 1 day for $" + String.format("%.2f", total)
                    + " (tax included), or reply 2, 3 or more for extra days. Questions? Call (469) 215-5413";
                if (smsService.send(phone, body)) sent++;
            } catch (Exception e) {
                System.err.println("[AutoExtend] Prompt failed for " + b.getId() + ": " + e.getMessage());
            }
        }
        System.out.println("[AutoExtend] Extend prompts sent: " + sent);
    }
}
