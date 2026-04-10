package com.mcr.rental.booking.review;

import com.mcr.rental.booking.model.Review;
import com.mcr.rental.booking.repo.ReviewRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController("reviewManagementController")
@RequestMapping("/api/reviews")
public class ReviewManagementController {

    private final ReviewRepository repo;
    private final VehicleRatingSummaryRepository summaryRepo;

    public ReviewManagementController(ReviewRepository repo, VehicleRatingSummaryRepository summaryRepo) {
        this.repo = repo;
        this.summaryRepo = summaryRepo;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, String> body) {
        String bookingId = body.get("bookingId");
        String vehicleId = body.get("vehicleId");
        String userId = body.get("userId");  // later: derive from JWT header via gateway
        String ratingStr = body.get("rating");
        String comment = body.getOrDefault("comment", "");

        if (bookingId == null || vehicleId == null || userId == null || ratingStr == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "bookingId, vehicleId, userId, rating required"));
        }

        int rating;
        try {
            rating = Integer.parseInt(ratingStr);
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "rating must be an integer 1-5"));
        }

        if (rating < 1 || rating > 5) {
            return ResponseEntity.badRequest().body(Map.of("error", "rating must be between 1 and 5"));
        }

        Review r = new Review();
        r.setBookingId(bookingId);
        r.setVehicleId(vehicleId);
        r.setUserId(userId);
        r.setRating(rating);
        r.setComment(comment);
        r.setCreatedAt(Instant.now());
        repo.save(r);

        VehicleRatingSummary summary = summaryRepo.findById(vehicleId)
            .orElseGet(() -> {
                VehicleRatingSummary s = new VehicleRatingSummary();
                s.setVehicleId(vehicleId);
                s.setReviewCount(0);
                s.setRatingSum(0);
                return s;
            });

        summary.setReviewCount(summary.getReviewCount() + 1);
        summary.setRatingSum(summary.getRatingSum() + rating);
        summaryRepo.save(summary);

        return ResponseEntity.ok(r);
    }

    @GetMapping("/vehicle/{vehicleId}/summary")
    public Map<String, Object> vehicleSummary(@PathVariable String vehicleId) {
        var opt = summaryRepo.findById(vehicleId);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("vehicleId", vehicleId);

        if (opt.isPresent()) {
            var s = opt.get();
            long reviewCount = s.getReviewCount();
            long ratingSum = s.getRatingSum();
            Double average = reviewCount == 0 ? null : (double) ratingSum / reviewCount;
            result.put("reviewCount", reviewCount);
            result.put("ratingSum", ratingSum);
            result.put("averageRating", average);
        } else {
            result.put("reviewCount", 0L);
            result.put("ratingSum", 0L);
            result.put("averageRating", null);
        }
        return result;
    }

    @GetMapping("/vehicle/{vehicleId}")
    public List<Review> byVehicle(@PathVariable String vehicleId) {
        return repo.findByVehicleId(vehicleId);
    }

    @GetMapping("/booking/{bookingId}")
    public List<Review> byBooking(@PathVariable String bookingId) {
        return repo.findByBookingId(bookingId)
                   .map(List::of)
                   .orElseGet(List::of);
    }
}
