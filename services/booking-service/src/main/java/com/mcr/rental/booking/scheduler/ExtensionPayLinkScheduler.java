package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.service.SmsService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * About one hour after an extension is waiting for payment, text the renter the pay link (once per extension).
 * The clock starts the first time this job sees the extension pending (checked every 10 minutes).
 * Texts only go out 8am to 8pm Central; anything due outside that window goes out at the next run inside it.
 */
@Component
public class ExtensionPayLinkScheduler {

    private static final ZoneId CT = ZoneId.of("America/Chicago");
    private static final DateTimeFormatter RETURN_FMT = DateTimeFormatter.ofPattern("MMM d 'at' h:mma z").withZone(CT);

    private final BookingRepository bookingRepo;
    private final UserClient userClient;
    private final SmsService smsService;

    public ExtensionPayLinkScheduler(BookingRepository bookingRepo, UserClient userClient, SmsService smsService) {
        this.bookingRepo = bookingRepo; this.userClient = userClient; this.smsService = smsService;
    }

    @Scheduled(fixedDelay = 600000, initialDelay = 120000)
    public void sendPayLinks() {
        int hour = ZonedDateTime.now(CT).getHour();
        boolean textingHours = hour >= 8 && hour < 20;
        Instant now = Instant.now();
        for (Booking b : bookingRepo.findByStatus("CONFIRMED")) {
            try {
                boolean pending = "PENDING_PAYMENT".equals(b.getExtensionPaymentStatus()) && b.getPendingExtensionTotal() > 0;
                if (!pending) {
                    // extension paid or cancelled: reset so the next extension starts fresh
                    if (b.getPendingExtSeenAt() != null || b.getPendingExtLinkSent() != null) {
                        b.setPendingExtSeenAt(null); b.setPendingExtLinkSent(null); bookingRepo.save(b);
                    }
                    continue;
                }
                if (b.getPendingExtSeenAt() == null) { b.setPendingExtSeenAt(now); b.setPendingExtLinkSent(false); bookingRepo.save(b); continue; }
                if (Boolean.TRUE.equals(b.getPendingExtLinkSent())) continue;
                if (Duration.between(b.getPendingExtSeenAt(), now).toMinutes() < 60) continue;
                if (!textingHours) continue;
                String phone = userClient.getUserPhone(b.getUserId());
                if (phone == null || phone.isBlank()) continue;
                String name  = userClient.getUserName(b.getUserId());
                String first = (name != null && !name.isBlank()) ? name.split(" ")[0] : "there";
                String ret = "";
                try { ret = " Return: " + RETURN_FMT.format(Instant.parse(b.getPendingExtensionEndDate())) + "."; } catch (Exception ignored) {}
                String body = "MCR Car Rental: Hi " + first + ", your extension ($" + String.format("%.2f", b.getPendingExtensionTotal())
                    + ") is still waiting for payment." + ret + " Pay here to confirm it: https://drivemcr.com/pay-extension/" + b.getId();
                if (smsService.send(phone, body)) {
                    b.setPendingExtLinkSent(true); bookingRepo.save(b);
                    System.out.println("[ExtPayLink] Pay link texted for booking " + b.getId());
                }
            } catch (Exception e) {
                System.err.println("[ExtPayLink] Failed for booking " + b.getId() + ": " + e.getMessage());
            }
        }
    }
}
