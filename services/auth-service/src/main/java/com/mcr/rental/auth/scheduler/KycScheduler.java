package com.mcr.rental.auth.scheduler;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import com.mcr.rental.auth.service.EmailService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Scheduled tasks for KYC follow-ups:
 * 1. 24-hour nudge for unverified email
 * 2. 72-hour final reminder for unverified email
 * 3. DL expiry warning (30 days before expiry)
 * 4. DL expired auto-flag
 */
@Component
public class KycScheduler {

    private final UserRepository userRepo;
    private final EmailService   emailService;

    public KycScheduler(UserRepository userRepo, EmailService emailService) {
        this.userRepo     = userRepo;
        this.emailService = emailService;
    }

    /**
     * Run every hour — check for unverified users needing follow-up.
     */
    @Scheduled(fixedDelay = 3_600_000) // every 1 hour
    public void sendVerificationFollowUps() {
        Instant now     = Instant.now();
        Instant h24ago  = now.minus(24, ChronoUnit.HOURS);
        Instant h25ago  = now.minus(25, ChronoUnit.HOURS);
        Instant h72ago  = now.minus(72, ChronoUnit.HOURS);
        Instant h73ago  = now.minus(73, ChronoUnit.HOURS);

        List<User> allUnverified = userRepo.findByEmailVerifiedFalse();

        for (User user : allUnverified) {
            if (user.getCreatedAt() == null) continue;
            Instant created = user.getCreatedAt();

            // 24-hour nudge window: registered 24-25 hours ago
            boolean in24Window = created.isAfter(h25ago) && created.isBefore(h24ago);
            // 72-hour final window: registered 72-73 hours ago
            boolean in72Window = created.isAfter(h73ago) && created.isBefore(h72ago);

            if (in24Window && !Boolean.TRUE.equals(user.getSent24hFollowUp())) {
                try {
                    emailService.sendVerificationFollowUp(
                        user.getEmail(), user.getName(), user.getVerifyToken(), "24h");
                    user.setSent24hFollowUp(true);
                    userRepo.save(user);
                    System.out.println("[KYC] 24h follow-up sent to: " + user.getEmail());
                } catch (Exception e) {
                    System.err.println("[KYC] Failed 24h follow-up to " + user.getEmail() + ": " + e.getMessage());
                }
            }

            if (in72Window && !Boolean.TRUE.equals(user.getSent72hFollowUp())) {
                try {
                    emailService.sendVerificationFollowUp(
                        user.getEmail(), user.getName(), user.getVerifyToken(), "72h");
                    user.setSent72hFollowUp(true);
                    userRepo.save(user);
                    System.out.println("[KYC] 72h follow-up sent to: " + user.getEmail());
                } catch (Exception e) {
                    System.err.println("[KYC] Failed 72h follow-up to " + user.getEmail() + ": " + e.getMessage());
                }
            }
        }
    }

    /**
     * Run daily at 9 AM CT — check for expiring or expired DLs.
     * cron = second minute hour day month weekday
     */
    @Scheduled(cron = "0 0 15 * * *") // 9 AM CT = 15:00 UTC
    public void checkDlExpiry() {
        Instant now      = Instant.now();
        Instant in30days = now.plus(30, ChronoUnit.DAYS);

        List<User> approved = userRepo.findByDlStatus("APPROVED");

        for (User user : approved) {
            if (user.getDlExpiresAt() == null) continue;

            // DL already expired
            if (user.getDlExpiresAt().isBefore(now)) {
                user.setDlStatus("EXPIRED");
                user.setBookingRestricted(true);
                userRepo.save(user);
                try {
                    emailService.sendDlExpiredNotice(user.getEmail(), user.getName());
                } catch (Exception e) {
                    System.err.println("[KYC] Failed DL expired notice to " + user.getEmail());
                }
                System.out.println("[KYC] DL expired, restricted: " + user.getEmail());
                continue;
            }

            // DL expiring within 30 days
            if (user.getDlExpiresAt().isBefore(in30days) &&
                !Boolean.TRUE.equals(user.getSentDlExpiryWarning())) {
                try {
                    emailService.sendDlExpiryWarning(user.getEmail(), user.getName(),
                        user.getDlExpiresAt().toString());
                    user.setSentDlExpiryWarning(true);
                    userRepo.save(user);
                } catch (Exception e) {
                    System.err.println("[KYC] Failed DL expiry warning to " + user.getEmail());
                }
                System.out.println("[KYC] DL expiry warning sent to: " + user.getEmail());
            }
        }
    }

    /**
     * Run daily — check for DL submissions pending review > 48 hours.
     * Alert admin so nothing falls through the cracks.
     */
    @Scheduled(cron = "0 30 15 * * *") // 9:30 AM CT
    public void alertStalePendingDLs() {
        Instant cutoff = Instant.now().minus(48, ChronoUnit.HOURS);
        List<User> stale = userRepo.findByDlStatus("PENDING_REVIEW").stream()
            .filter(u -> u.getDlUploadedAt() != null && u.getDlUploadedAt().isBefore(cutoff))
            .toList();

        if (!stale.isEmpty()) {
            try {
                emailService.sendStaleDlAlert(stale.size());
                System.out.println("[KYC] Stale DL alert sent — " + stale.size() + " pending > 48hrs");
            } catch (Exception e) {
                System.err.println("[KYC] Failed stale DL alert: " + e.getMessage());
            }
        }
    }
}
