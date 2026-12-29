package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.SmsService;
import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.stripe.Stripe;
import com.stripe.model.Invoice;
import com.stripe.model.InvoiceItem;
import com.stripe.param.InvoiceCreateParams;
import com.stripe.param.InvoiceItemCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/sms")
public class SmsWebhookController {
    private final BookingRepository bookingRepo;
    private final SmsService smsService;
    private final UserClient userClient;
    private final VehicleClient vehicleClient;
    @org.springframework.beans.factory.annotation.Autowired
    private com.mcr.rental.booking.service.WeeklyRenewalService weeklyRenewal;
    @Value("${stripe.secret-key}") private String stripeSecretKey;
    @Value("${twilio.admin-number:+19047186455}") private String adminNumber;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM d 'at' h:mma z").withZone(ZoneId.of("America/Chicago"));

    public SmsWebhookController(BookingRepository bookingRepo, SmsService smsService, UserClient userClient, VehicleClient vehicleClient) {
        this.bookingRepo = bookingRepo; this.smsService = smsService; this.userClient = userClient; this.vehicleClient = vehicleClient;
    }

    @PostMapping(value = "/incoming", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> handleIncoming(@RequestParam(value="From",required=false) String fromNumber, @RequestParam(value="Body",required=false) String body) {
        System.out.println("[SmsWebhook] Incoming from " + fromNumber + ": " + body);
        if (fromNumber == null || body == null) return ResponseEntity.ok("<Response/>");
        String phoneDigits = fromNumber.replaceAll("[^0-9]","");
        if (phoneDigits.length()==11 && phoneDigits.startsWith("1")) phoneDigits = phoneDigits.substring(1);

        // If message is FROM admin — forward to last active customer
        String adminDigits = adminNumber != null ? adminNumber.replaceAll("[^0-9]","") : "";
        if (adminDigits.length()==11 && adminDigits.startsWith("1")) adminDigits = adminDigits.substring(1);
        if (phoneDigits.equals(adminDigits)) {
            // Find the most recent active booking and forward to that customer
            java.util.List<Booking> active = bookingRepo.findByStatus("CONFIRMED");
            // Check if body starts with a phone number to target specific customer e.g. "14053169902: your message"
            String targetPhone = null;
            String parsedBody = body.trim();
            String parsedTarget = null;
            if (parsedBody.contains(":")) {
                String[] parts = parsedBody.split(":", 2);
                String possiblePhone = parts[0].trim().replaceAll("[^0-9]","");
                if (possiblePhone.length() >= 10) {
                    parsedTarget = parts[0].trim();
                    parsedBody = parts[1].trim();
                }
            }
            final String finalReplyBody = parsedBody;
            final String finalTarget = parsedTarget;
            if (finalTarget != null) {
                smsService.send(finalTarget, finalReplyBody);
                System.out.println("[SmsWebhook] Admin reply forwarded to " + finalTarget);
            } else {
                active.stream().findFirst().ifPresent(b -> {
                    try {
                        String cp = userClient.getUserPhone(b.getUserId());
                        if (cp != null) {
                            smsService.send(cp, finalReplyBody);
                            System.out.println("[SmsWebhook] Admin reply forwarded to " + cp);
                        }
                    } catch (Exception ex) { System.err.println("[SmsWebhook] Forward failed: " + ex.getMessage()); }
                });
            }
            return ResponseEntity.ok("<Response/>");
        }
        String reply = body.trim().toUpperCase();

        // Handle STOP opt-out — Twilio handles this automatically but we log it
        if (reply.equals("STOP") || reply.equals("UNSUBSCRIBE") || reply.equals("CANCEL") || reply.equals("QUIT")) {
            System.out.println("[SmsWebhook] STOP received from " + fromNumber + " — Twilio will handle opt-out");
            smsService.send(adminNumber, "[MCR] Customer " + fromNumber + " opted out of SMS (STOP)");
            return ResponseEntity.ok("<Response/>");
        }
        // Weekly renter replying to a renewal text: 1 = full, 2 = half, or an amount
        if (weeklyRenewal.handleReply(fromNumber, phoneDigits, body)) return ResponseEntity.ok("<Response/>");
        int days = 0;
        if (reply.equals("YES")||reply.equals("Y")||reply.equals("1")) { days=1; }
        else { try { int p=Integer.parseInt(reply.replaceAll("[^0-9]","")); if(p>=1&&p<=14) days=p; } catch(Exception ignored){} }
        if (days==0) { smsService.send(adminNumber, "[MCR] Reply from " + fromNumber + ": " + body); smsService.send(fromNumber,"MCR Car Rental: Reply YES to extend 1 day, or reply with number of days (e.g. 2). To speak with us call (469) 215-5413"); return ResponseEntity.ok("<Response/>"); }
        final String pd = phoneDigits; final int extensionDays = days;
        List<Booking> confirmed = bookingRepo.findByStatus("CONFIRMED");
        Optional<Booking> bookingOpt = confirmed.stream().filter(b->phoneMatches(b.getUserId(),pd)).filter(b->"DAILY".equals(b.getRentalType())&&b.isAutoExtend()).findFirst();
        if (bookingOpt.isEmpty()) bookingOpt = confirmed.stream().filter(b->phoneMatches(b.getUserId(),pd)).findFirst();
        if (bookingOpt.isEmpty()) { smsService.send(fromNumber,"MCR Car Rental: No active booking found. Pay at drivemcr.com/dashboard or call (469) 215-5413"); return ResponseEntity.ok("<Response/>"); }
        Booking booking = bookingOpt.get();
        String shortId = booking.getId().substring(Math.max(0,booking.getId().length()-8)).toUpperCase();
        if ("PENDING_PAYMENT".equals(booking.getExtensionPaymentStatus()) || "BALANCE_DUE".equals(booking.getExtensionPaymentStatus())) { smsService.send(fromNumber,"MCR Car Rental: You already have an extension waiting for payment. Pay here: https://drivemcr.com/pay-extension/"+booking.getId()); return ResponseEntity.ok("<Response/>"); }
        double dailyRate = booking.getDailyRate();
        double taxAmount = Math.round(dailyRate*extensionDays*(booking.getTaxRate()/100.0)*100.0)/100.0;
        double extensionTotal = Math.round((dailyRate*extensionDays+taxAmount)*100.0)/100.0;
        Instant newEndDate = booking.getEndDate().plus(extensionDays,ChronoUnit.DAYS);
        try {
            Stripe.apiKey = stripeSecretKey;
            String stripeCustomerId = booking.getStripeCustomerId();
            if (stripeCustomerId==null||stripeCustomerId.isBlank()) { smsService.send(fromNumber,"MCR Car Rental: Please pay at drivemcr.com/dashboard or call (469) 215-5413"); return ResponseEntity.ok("<Response/>"); }
            VehicleDto vehicle = vehicleClient.getVehicleById(booking.getVehicleId());
            String vehicleName = vehicle!=null ? vehicle.getYear()+" "+vehicle.getMake()+" "+vehicle.getModel() : "vehicle";
            Invoice invoice = Invoice.create(InvoiceCreateParams.builder().setCustomer(stripeCustomerId).setCollectionMethod(InvoiceCreateParams.CollectionMethod.SEND_INVOICE).setDaysUntilDue(0L).putMetadata("bookingId",booking.getId()).putMetadata("extensionDays",String.valueOf(extensionDays)).putMetadata("newEndDate",newEndDate.toString()).build());
            InvoiceItem.create(InvoiceItemCreateParams.builder().setCustomer(stripeCustomerId).setInvoice(invoice.getId()).setAmount(Math.round(extensionTotal * 100.0)).setCurrency("usd").setDescription("MCR Car Rental "+extensionDays+"-day extension #"+shortId+" ("+vehicleName+") to "+DATE_FMT.format(newEndDate)).build());
            invoice = invoice.finalizeInvoice();
            String invoiceUrl = invoice.getHostedInvoiceUrl();
            booking.setPendingExtensionEndDate(newEndDate.toString()); booking.setPendingExtensionCost(dailyRate*extensionDays); booking.setPendingExtensionTax(taxAmount); booking.setPendingExtensionTotal(extensionTotal); booking.setExtensionPaymentStatus("PENDING_PAYMENT"); bookingRepo.save(booking);
            String dayWord = extensionDays==1?"1 day":extensionDays+" days";
            smsService.send(fromNumber,"MCR Car Rental: Your "+dayWord+" extension ($"+String.format("%.2f",extensionTotal)+") is ready. New return: "+DATE_FMT.format(newEndDate)+". Pay: "+invoiceUrl);
            String custName = userClient.getUserName(booking.getUserId());
            smsService.send("+14692155413","MCR Admin: "+(custName!=null?custName:"Customer")+" requested "+dayWord+" extension on #"+shortId+". Invoice $"+String.format("%.2f",extensionTotal)+" sent.");
            System.out.println("[SmsWebhook] Extension created booking="+booking.getId()+" days="+extensionDays+" total=$"+extensionTotal);
        } catch(Exception e) { System.err.println("[SmsWebhook] Failed: "+e.getMessage()); smsService.send(fromNumber,"MCR Car Rental: Something went wrong. Pay at drivemcr.com/dashboard or call (469) 215-5413"); }
        return ResponseEntity.ok("<Response/>");
    }

    private boolean phoneMatches(String userId, String phoneDigits) {
        try { String p=userClient.getUserPhone(userId); if(p==null) return false; String pd=p.replaceAll("[^0-9]",""); if(pd.length()==11&&pd.startsWith("1")) pd=pd.substring(1); return pd.equals(phoneDigits); } catch(Exception e){return false;}
    }
}
