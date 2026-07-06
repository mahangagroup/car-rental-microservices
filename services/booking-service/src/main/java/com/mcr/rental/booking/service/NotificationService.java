package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.Notification;
import com.mcr.rental.booking.repo.NotificationRepository;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) {
        this.repo = repo;
    }

    public void notify(String userId, String title, String body, String type, String bookingId) {
        try {
            Notification n = new Notification();
            n.setUserId(userId);
            n.setTitle(title);
            n.setBody(body != null && body.length() > 80 ? body.substring(0, 80) + "..." : body);
            n.setType(type);
            n.setBookingId(bookingId);
            repo.save(n);
        } catch (Exception e) {
            System.err.println("[NotificationService] Failed: " + e.getMessage());
        }
    }

    // Notify customer
    public void notifyCustomer(String userId, String title, String body, String type, String bookingId) {
        notify(userId, title, body, type, bookingId);
    }

    // Notify admin (stored under special ADMIN userId)
    public void notifyAdmin(String title, String body, String type, String bookingId) {
        notify("ADMIN", title, body, type, bookingId);
    }
}
