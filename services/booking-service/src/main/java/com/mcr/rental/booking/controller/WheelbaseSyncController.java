package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.WheelbaseSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * Wheelbase/Outdoorsy sync endpoints.
 *
 * POST /api/webhooks/wheelbase-sync  — manually trigger a sync (admin)
 * GET  /api/webhooks/wheelbase-sync  — check sync status and configured feeds
 */
@RestController
@RequestMapping("/api/webhooks")
public class WheelbaseSyncController {

    private final WheelbaseSyncService syncService;
    private Instant lastSyncTime;
    private WheelbaseSyncService.SyncResult lastResult;

    public WheelbaseSyncController(WheelbaseSyncService syncService) {
        this.syncService = syncService;
    }

    // POST /api/webhooks/wheelbase-sync — manual trigger
    @PostMapping("/wheelbase-sync")
    public ResponseEntity<?> triggerSync() {
        try {
            System.out.println("[WheelbaseSyncController] Manual sync triggered");
            WheelbaseSyncService.SyncResult result = syncService.syncAll();
            lastSyncTime = Instant.now();
            lastResult   = result;

            return ResponseEntity.ok(Map.of(
                "status",   "ok",
                "syncedAt", lastSyncTime.toString(),
                "total",    result.total,
                "blocked",  result.blocked,
                "skipped",  result.skipped,
                "errors",   result.errors
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    // GET /api/webhooks/wheelbase-sync — status check
    @GetMapping("/wheelbase-sync")
    public ResponseEntity<?> status() {
        Map<String, String> feeds = syncService.parseFeeds();
        return ResponseEntity.ok(Map.of(
            "status",        "active",
            "configuredFeeds", feeds.size(),
            "vehicleIds",    feeds.keySet(),
            "lastSyncTime",  lastSyncTime != null ? lastSyncTime.toString() : "never",
            "lastResult",    lastResult != null ? Map.of(
                "total",   lastResult.total,
                "blocked", lastResult.blocked,
                "skipped", lastResult.skipped
            ) : "no sync yet",
            "schedule",      "Every 15 minutes automatically"
        ));
    }
}
