package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.client.UserClient;
import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.Review;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.ReviewRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewRepository  reviewRepo;
    private final BookingRepository bookingRepo;
    private final UserClient        userClient;
    private final VehicleClient     vehicleClient;

    public ReviewController(ReviewRepository reviewRepo,
                             BookingRepository bookingRepo,
                             UserClient userClient,
                             VehicleClient vehicleClient) {
        this.reviewRepo    = reviewRepo;
        this.bookingRepo   = bookingRepo;
        this.userClient    = userClient;
        this.vehicleClient = vehicleClient;
    }

    // ── GET /api/reviews/vehicle/{vehicleId} — public ────────────────────
    @GetMapping("/vehicle/{vehicleId}")
    public ResponseEntity<?> getByVehicle(@PathVariable("vehicleId") String vehicleId) {
        List<Review> reviews = reviewRepo.findByVehicleId(vehicleId);
        // Enrich with display name (first name only for privacy)
        return ResponseEntity.ok(reviews.stream().map(r -> {
            Map<String, Object> m = new java.util.HashMap<>();
            m.put("id",        r.getId());
            m.put("vehicleId", r.getVehicleId());
            m.put("userId",    r.getUserId());
            m.put("rating",    r.getRating());
            m.put("comment",   r.getComment() != null ? r.getComment() : "");
            m.put("bookingId", r.getBookingId() != null ? r.getBookingId() : "");
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
            // Get first name for display
            try {
                String name = userClient.getUserName(r.getUserId());
                if (name != null && !name.isBlank()) {
                    String firstName = name.split(" ")[0];
                    m.put("displayName", firstName);
                } else {
                    m.put("displayName", "Verified Renter");
                }
            } catch (Exception e) {
                m.put("displayName", "Verified Renter");
            }
            return m;
        }).toList());
    }

    // ── GET /api/reviews/vehicle/{vehicleId}/average ──────────────────────
    @GetMapping("/vehicle/{vehicleId}/average")
    public ResponseEntity<?> getAverage(@PathVariable("vehicleId") String vehicleId) {
        List<Review> reviews = reviewRepo.findByVehicleId(vehicleId);
        if (reviews.isEmpty())
            return ResponseEntity.ok(Map.of("average", 0.0, "count", 0));
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        return ResponseEntity.ok(Map.of(
            "average", Math.round(avg * 10.0) / 10.0,
            "count",   reviews.size()
        ));
    }

    // ── POST /api/reviews — submit a review (authenticated) ──────────────
    @PostMapping
    public ResponseEntity<?> create(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody Map<String, Object> body) {

        if (userId == null || userId.isBlank())
            return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));

        String vehicleId = body.getOrDefault("vehicleId", "").toString();
        String bookingId = body.getOrDefault("bookingId", "").toString();
        int    rating    = Integer.parseInt(body.getOrDefault("rating", "0").toString());
        String comment   = body.getOrDefault("comment", "").toString().trim();

        if (vehicleId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "vehicleId required"));
        if (rating < 1 || rating > 5)
            return ResponseEntity.badRequest().body(Map.of("error", "Rating must be between 1 and 5"));

        // Check if user has a completed/confirmed booking for this vehicle
        boolean hasBooking = bookingRepo.findByUserId(userId).stream()
            .anyMatch(b -> vehicleId.equals(b.getVehicleId()) &&
                ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus())));

        if (!hasBooking)
            return ResponseEntity.status(403).body(Map.of(
                "error", "You can only review vehicles you have booked"));

        // One review per booking
        if (!bookingId.isBlank()) {
            Optional<Review> existing = reviewRepo.findByBookingId(bookingId);
            if (existing.isPresent())
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "You have already reviewed this booking"));
        } else {
            // One review per vehicle per user
            boolean alreadyReviewed = reviewRepo.findByVehicleId(vehicleId).stream()
                .anyMatch(r -> userId.equals(r.getUserId()));
            if (alreadyReviewed)
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "You have already reviewed this vehicle"));
        }

        Review review = new Review();
        review.setVehicleId(vehicleId);
        review.setUserId(userId);
        review.setRating(rating);
        review.setComment(comment.isBlank() ? null : comment);
        review.setBookingId(bookingId.isBlank() ? null : bookingId);
        review.setCreatedAt(Instant.now());
        reviewRepo.save(review);

        return ResponseEntity.ok(Map.of("status", "submitted", "rating", rating));
    }

    // ── DELETE /api/reviews/{id} — admin only ─────────────────────────────
    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> delete(@PathVariable("id") String id) {
        if (reviewRepo.findById(id).isEmpty())
            return ResponseEntity.notFound().build();
        reviewRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }

    // ── GET /api/reviews — admin list all ─────────────────────────────────
    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    public List<Review> listAll() { return reviewRepo.findAll(); }
}
