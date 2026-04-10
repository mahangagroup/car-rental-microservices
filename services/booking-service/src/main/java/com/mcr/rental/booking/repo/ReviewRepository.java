package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Review;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends MongoRepository<Review, String> {
    // Find reviews by vehicle ID
    List<Review> findByVehicleId(String vehicleId);
    
    // Find reviews by user ID
    List<Review> findByUserId(String userId);
    
    // Optional: Find review by booking ID (if you want to ensure one review per booking)
    Optional<Review> findByBookingId(String bookingId);
    
    // Optional: Count reviews for a specific vehicle
    long countByVehicleId(String vehicleId);
    
    // Optional: Calculate average rating for a vehicle
    double findAverageRatingByVehicleId(String vehicleId);
}
