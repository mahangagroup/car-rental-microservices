package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.Review;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.ReviewRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewRepository  reviewRepo;
    private final BookingRepository bookingRepo;

    public ReviewController(ReviewRepository reviewRepo, BookingRepository bookingRepo) {
        this.reviewRepo  = reviewRepo;
        this.bookingRepo = bookingRepo;
    }

    // GET /api/reviews/vehicle/{vehicleId}
    @GetMapping("/vehicle/{vehicleId}")
    public List<Review> getForVehicle(@PathVariable("vehicleId") String vehicleId) {
        return reviewRepo.findByVehicleId(vehicleId);
    }

    // GET /api/reviews/vehicle/{vehicleId}/average
    @GetMapping("/vehicle/{vehicleId}/average")
    public ResponseEntity<?> getAverage(@PathVariable("vehicleId") String vehicleId) {
        List<Review> reviews = reviewRepo.findByVehicleId(vehicleId);
        if (reviews.isEmpty()) return ResponseEntity.ok(Map.of("average", 0.0, "count", 0));
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        return ResponseEntity.ok(Map.of("average", avg, "count", reviews.size()));
    }

    // POST /api/reviews — only users with a CONFIRMED booking for this vehicle
    @PostMapping
    public ResponseEntity<?> create(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, Object> body) {

        String vehicleId = (String) body.get("vehicleId");
        int    rating    = Integer.parseInt(body.getOrDefault("rating", "0").toString());
        String comment   = body.getOrDefault("comment", "").toString();

        if (vehicleId == null || rating < 1 || rating > 5) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "vehicleId and rating (1-5) are required")
            );
        }

        // Verify user has a completed booking for this vehicle
        List<Booking> bookings = bookingRepo.findByUserId(userId);
        boolean hasCompletedBooking = bookings.stream().anyMatch(b ->
            b.getVehicleId().equals(vehicleId) &&
            ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus()))
        );

        if (!hasCompletedBooking) {
            return ResponseEntity.status(403).body(
                Map.of("error", "You can only review vehicles you have booked")
            );
        }

        // Check not already reviewed
        boolean alreadyReviewed = reviewRepo.findByVehicleId(vehicleId).stream()
            .anyMatch(r -> r.getUserId().equals(userId));
        if (alreadyReviewed) {
            return ResponseEntity.status(409).body(
                Map.of("error", "You have already reviewed this vehicle")
            );
        }

        Review review = new Review();
        review.setVehicleId(vehicleId);
        review.setUserId(userId);
        review.setRating(rating);
        review.setComment(comment);
        review.setCreatedAt(Instant.now());
        reviewRepo.save(review);

        return ResponseEntity.ok(review);
    }
}