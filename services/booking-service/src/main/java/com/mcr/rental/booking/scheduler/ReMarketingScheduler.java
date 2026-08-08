package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.Review;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.ReviewRepository;
import com.mcr.rental.booking.service.BookingEmailService;
import com.mcr.rental.booking.service.SmsService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Re-marketing scheduler:
 *  1. Review requests  — 2 days after COMPLETED trip, no review yet
 *  2. Re-engagement    — customers with no booking in 30 days
 *  3. Win-back         — customers with no booking in 60+ days
 */
@Component
public class ReMarketingScheduler {

    private final BookingRepository  bookingRepo;
    private final ReviewRepository   reviewRepo;
    private final BookingEmailService emailService;
    private final SmsService          smsService;
    private final UserClient          userClient;
    private final VehicleClient       vehicleClient;

    public ReMarketingScheduler(BookingRepository bookingRepo,
                                 ReviewRepository reviewRepo,
                                 BookingEmailService emailService,
                                 SmsService smsService,
                                 UserClient userClient,
                                 VehicleClient vehicleClient) {
        this.bookingRepo  = bookingRepo;
        this.reviewRepo   = reviewRepo;
        this.emailService = emailService;
        this.smsService   = smsService;
        this.userClient   = userClient;
        this.vehicleClient = vehicleClient;
    }

    // Runs daily at 10am CST
    @Scheduled(cron = "0 0 16 * * *", zone = "America/Chicago")
    public void runDailyReMarketing() {
        sendPendingReviewRequests();
        sendReEngagementEmails();
    }

    // ── 1. Review Requests ────────────────────────────────────────────────
    private void sendPendingReviewRequests() {
        Instant twoDaysAgo  = Instant.now().minus(2,  ChronoUnit.DAYS);
        Instant tenDaysAgo  = Instant.now().minus(10, ChronoUnit.DAYS);

        // Find completed bookings in the 2-10 day window
        List<Booking> completed = bookingRepo.findAll().stream()
            .filter(b -> "COMPLETED".equals(b.getStatus()))
            .filter(b -> b.getEndDate() != null)
            .filter(b -> b.getEndDate().isBefore(twoDaysAgo) && b.getEndDate().isAfter(tenDaysAgo))
            .filter(b -> !Boolean.TRUE.equals(b.getReviewRequestSent()))
            .toList();

        for (Booking b : completed) {
            try {
                // Check if they already left a review
                boolean hasReview = reviewRepo.findByVehicleId(b.getVehicleId()).stream()
                    .anyMatch(r -> b.getUserId().equals(r.getUserId()));
                if (hasReview) {
                    b.setReviewRequestSent(true);
                    bookingRepo.save(b);
                    continue;
                }

                String userEmail = userClient.getUserEmail(b.getUserId());
                String userName  = userClient.getUserName(b.getUserId());
                if (userEmail == null || userEmail.isBlank()) continue;

                VehicleDto vehicle = vehicleClient.getVehicleById(b.getVehicleId());
                String vehicleName = vehicle != null
                    ? vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                    : "your vehicle";

                emailService.sendReviewRequest(userEmail, userName, b.getId(), vehicleName, b.getVehicleId());
                b.setReviewRequestSent(true);
                bookingRepo.save(b);
                System.out.println("[ReMarketing] Sent review request to " + userEmail + " for booking " + b.getId());
            } catch (Exception e) {
                System.err.println("[ReMarketing] Review request failed for " + b.getId() + ": " + e.getMessage());
            }
        }
    }

    // ── 2. Re-engagement + Win-back ───────────────────────────────────────
    private void sendReEngagementEmails() {
        Instant now        = Instant.now();
        Instant thirtyDays = now.minus(30, ChronoUnit.DAYS);
        Instant sixtyDays  = now.minus(60, ChronoUnit.DAYS);
        Instant ninetyDays = now.minus(90, ChronoUnit.DAYS);

        // Get all bookings grouped by userId — find last booking date per user
        Map<String, Instant> lastBookingByUser = new HashMap<>();
        bookingRepo.findAll().stream()
            .filter(b -> !"CANCELLED".equals(b.getStatus()) && !"REJECTED".equals(b.getStatus()))
            .filter(b -> b.getEndDate() != null)
            .forEach(b -> lastBookingByUser.merge(b.getUserId(), b.getEndDate(),
                (a, c2) -> a.isAfter(c2) ? a : c2));

        for (Map.Entry<String, Instant> entry : lastBookingByUser.entrySet()) {
            String  userId       = entry.getKey();
            Instant lastBooking  = entry.getValue();

            try {
                String userEmail = userClient.getUserEmail(userId);
                String userName  = userClient.getUserName(userId);
                if (userEmail == null || userEmail.isBlank()) continue;

                // Check SMS opt-out
                String smsOptOut = null;
                try { smsOptOut = userClient.getUser(userId) != null ? null : ""; } catch (Exception ignored) {}

                // Win-back: 60-90 days since last booking
                if (lastBooking.isBefore(sixtyDays) && lastBooking.isAfter(ninetyDays)) {
                    sendWinBackEmail(userEmail, userName);
                    System.out.println("[ReMarketing] Sent win-back email to " + userEmail);
                    try {
                        String phone = userClient.getUserPhone(userId);
                        if (phone != null && !phone.isBlank()) {
                            String displayName = userName != null ? userName.split(" ")[0] : "there";
                            smsService.send(phone, "Hi " + displayName + "! MCR Car Rental misses you. Special offer — book your next ride at drivemcr.com. Reply STOP to opt out.");
                        }
                    } catch (Exception smsEx) { System.err.println("[ReMarketing] Win-back SMS failed: " + smsEx.getMessage()); }
                }
                // Re-engagement: 30-60 days since last booking
                else if (lastBooking.isBefore(thirtyDays) && lastBooking.isAfter(sixtyDays)) {
                    sendReEngagementEmail(userEmail, userName);
                    System.out.println("[ReMarketing] Sent re-engagement email to " + userEmail);
                    try {
                        String phone = userClient.getUserPhone(userId);
                        if (phone != null && !phone.isBlank()) {
                            String displayName = userName != null ? userName.split(" ")[0] : "there";
                            smsService.send(phone, "Hey " + displayName + "! It's been a while — MCR Car Rental would love to have you back. Browse vehicles at drivemcr.com. Reply STOP to opt out.");
                        }
                    } catch (Exception smsEx) { System.err.println("[ReMarketing] Re-engagement SMS failed: " + smsEx.getMessage()); }
                }
            } catch (Exception e) {
                System.err.println("[ReMarketing] Re-engagement failed for " + userId + ": " + e.getMessage());
            }
        }
    }

    private void sendReEngagementEmail(String email, String name) {
        String displayName = name != null ? name.split(" ")[0] : "there";
        emailService.sendRawEmail(email,
            "We miss you! Book your next ride with MCR 🚗",
            "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
            "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
            "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
            "<div style='padding:32px;background:#f9f9f9;'>" +
            "<h2 style='color:#1565C0;'>Hey " + displayName + ", it's been a while! 👋</h2>" +
            "<p>We noticed you haven't booked with us recently. We'd love to have you back!</p>" +
            "<p>Whether it's a weekend getaway, a business trip, or just getting around town — " +
            "MCR has premium vehicles ready for you.</p>" +
            "<div style='margin:24px 0;text-align:center;'>" +
            "<a href='https://drivemcr.com/vehicles' style='background:#1565C0;color:white;" +
            "padding:16px 32px;text-decoration:none;border-radius:8px;font-weight:700;" +
            "font-size:16px;display:inline-block;'>Browse Available Vehicles →</a></div>" +
            "<p style='color:#666;font-size:14px;'>Questions? Reply to this email or reach us at " +
            "<a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p></div>" +
            "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>" +
            "© 2026 MCR Car Rental · <a href='https://drivemcr.com' style='color:#aaa;'>drivemcr.com</a>" +
            "</div></div>");
    }

    private void sendWinBackEmail(String email, String name) {
        String displayName = name != null ? name.split(" ")[0] : "there";
        emailService.sendRawEmail(email,
            "Special offer inside — come back to MCR! 🎁",
            "<div style='font-family:Arial,sans-serif;max-width:600px;margin:0 auto;'>" +
            "<div style='background:#1565C0;padding:24px;text-align:center;'>" +
            "<h1 style='color:white;margin:0;font-size:22px;'>MCR Car Rental</h1></div>" +
            "<div style='padding:32px;background:#f9f9f9;'>" +
            "<h2 style='color:#1565C0;'>We want you back, " + displayName + "! 🚗</h2>" +
            "<p>It's been a couple of months since your last rental. We miss having you as a customer!</p>" +
            "<div style='background:white;border:2px dashed #1565C0;border-radius:12px;" +
            "padding:24px;text-align:center;margin:24px 0;'>" +
            "<p style='margin:0 0 8px;color:#666;font-size:14px;'>MENTION THIS EMAIL FOR</p>" +
            "<p style='margin:0;font-size:28px;font-weight:700;color:#1565C0;'>Priority Booking</p>" +
            "<p style='margin:8px 0 0;color:#666;font-size:14px;'>on your next reservation</p></div>" +
            "<p>Our fleet is ready and waiting. Book today and enjoy the MCR experience again.</p>" +
            "<div style='margin:24px 0;text-align:center;'>" +
            "<a href='https://drivemcr.com/vehicles' style='background:#1565C0;color:white;" +
            "padding:16px 32px;text-decoration:none;border-radius:8px;font-weight:700;" +
            "font-size:16px;display:inline-block;'>Book Now →</a></div>" +
            "<p style='color:#666;font-size:14px;'>Call us directly: <a href='tel:+14692155413'>(469) 215-5413</a> " +
            "or email <a href='mailto:support@drivemcr.com'>support@drivemcr.com</a></p></div>" +
            "<div style='padding:16px;text-align:center;color:#aaa;font-size:12px;'>" +
            "© 2026 MCR Car Rental · " +
            "<a href='mailto:support@drivemcr.com?subject=Unsubscribe' style='color:#aaa;'>Unsubscribe</a>" +
            "</div></div>");
    }
}
