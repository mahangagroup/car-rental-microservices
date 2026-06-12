package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repository.BookingRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Sends a "trip ending soon" reminder email 24 hours before a booking's end date.
 * Runs every hour. Marks tripEndingNotificationSent=true to avoid duplicates.
 */
@Component
public class TripEndingNotificationScheduler {

    private final BookingRepository  repo;
    private final BookingEmailService emailService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;

    public TripEndingNotificationScheduler(BookingRepository repo,
                                            BookingEmailService emailService,
                                            UserClient userClient,
                                            VehicleClient vehicleClient) {
        this.repo          = repo;
        this.emailService  = emailService;
        this.userClient    = userClient;
        this.vehicleClient = vehicleClient;
    }

    /**
     * Runs every hour. Checks for CONFIRMED bookings ending within the next 24 hours
     * that haven't yet received the reminder.
     */
    @Scheduled(initialDelay = 60000, fixedDelay = 3600000)
    public void sendEndingSoonNotifications() {
        Instant now    = Instant.now();
        Instant window = now.plus(24, ChronoUnit.HOURS);

        List<Booking> candidates = repo.findAll().stream()
            .filter(b -> "CONFIRMED".equals(b.getStatus()))
            .filter(b -> !b.isTripEndingNotificationSent())
            .filter(b -> b.getEndDate() != null)
            .filter(b -> !b.getEndDate().isBefore(now) && !b.getEndDate().isAfter(window))
            .toList();

        for (Booking b : candidates) {
            try {
                String userEmail = userClient.getUserEmail(b.getUserId());
                if (userEmail == null || userEmail.isBlank()) continue;

                VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName = vehicle != null
                    ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                    : "your vehicle";

                String dropoffTime = b.getDropoffTime() != null ? b.getDropoffTime() : "End of day";

                emailService.sendTripEndingSoon(
                    userEmail, b.getId(), vehicleName, b.getEndDate(),
                    "900 S Preston Rd Ste 50-331, Prosper, TX 75078", dropoffTime
                );

                b.setTripEndingNotificationSent(true);
                repo.save(b);
                System.out.println("[TripEndingScheduler] Sent reminder for booking " + b.getId());
            } catch (Exception e) {
                System.err.println("[TripEndingScheduler] Failed for booking " + b.getId() + ": " + e.getMessage());
            }
        }
    }
}
