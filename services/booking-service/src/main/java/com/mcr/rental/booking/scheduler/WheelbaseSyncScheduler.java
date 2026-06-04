package com.mcr.rental.booking.scheduler;

import com.mcr.rental.booking.service.WheelbaseSyncService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Polls Outdoorsy/Wheelbase iCal feeds every 15 minutes.
 * Automatically blocks MCR dates when new bookings are detected.
 *
 * Schedule: every 15 minutes
 *   fixedDelay = 15 * 60 * 1000 = 900000 ms
 */
@Component
public class WheelbaseSyncScheduler {

    private final WheelbaseSyncService syncService;

    public WheelbaseSyncScheduler(WheelbaseSyncService syncService) {
        this.syncService = syncService;
    }

    /**
     * Runs every 15 minutes.
     * On startup: also runs once after 30 seconds (initialDelay).
     */
    @Scheduled(initialDelay = 30000, fixedDelay = 900000)
    public void syncWheelbaseBookings() {
        System.out.println("[WheelbaseScheduler] Starting sync at " + Instant.now());
        try {
            WheelbaseSyncService.SyncResult result = syncService.syncAll();
            System.out.println("[WheelbaseScheduler] Done — " +
                "total=" + result.total + " blocked=" + result.blocked +
                " skipped=" + result.skipped +
                (result.errors.isEmpty() ? "" : " errors=" + result.errors));
        } catch (Exception e) {
            System.err.println("[WheelbaseScheduler] Sync failed: " + e.getMessage());
        }
    }
}
