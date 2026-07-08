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
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        if (userId == null) return ResponseEntity.ok(List.of());
        // Admins get their own notifications + all ADMIN notifications
        if ("ADMIN".equals(role) || "DELEGATE_MANAGER".equals(role) || "DELEGATE_FINANCIAL".equals(role)) {
            List<Notification> adminNotifs = repo.findByUserIdOrderByCreatedAtDesc("ADMIN");
            List<Notification> userNotifs  = repo.findByUserIdOrderByCreatedAtDesc(userId);
            List<Notification> combined = new java.util.ArrayList<>();
            combined.addAll(adminNotifs);
            userNotifs.stream().filter(n -> !combined.contains(n)).forEach(combined::add);
            combined.sort((a, b2) -> b2.getCreatedAt().compareTo(a.getCreatedAt()));
            return ResponseEntity.ok(combined);
        }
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
        // Also mark ADMIN notifications as read for admin users
        List<Notification> adminNotifs = repo.findByUserIdOrderByCreatedAtDesc("ADMIN");
        adminNotifs.forEach(n -> { n.setRead(true); repo.save(n); });
        return ResponseEntity.ok(Map.of("status", "ok", "count", notifs.size()));
    }
}
