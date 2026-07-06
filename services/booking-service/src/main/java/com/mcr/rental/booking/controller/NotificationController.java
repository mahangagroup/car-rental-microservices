package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Notification;
import com.mcr.rental.booking.repo.NotificationRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bookings/notifications")
public class NotificationController {

    private final NotificationRepository repo;

    public NotificationController(NotificationRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public ResponseEntity<?> getNotifications(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(repo.findByUserIdOrderByCreatedAtDesc(userId));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable("id") String id) {
        return repo.findById(id).map(n -> {
            n.setRead(true);
            repo.save(n);
            return ResponseEntity.ok(Map.of("status", "read"));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/read-all")
    public ResponseEntity<?> markAllRead(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null) return ResponseEntity.ok(Map.of("status", "ok"));
        List<Notification> notifs = repo.findByUserIdOrderByCreatedAtDesc(userId);
        notifs.forEach(n -> { n.setRead(true); repo.save(n); });
        return ResponseEntity.ok(Map.of("status", "ok", "count", notifs.size()));
    }
}
