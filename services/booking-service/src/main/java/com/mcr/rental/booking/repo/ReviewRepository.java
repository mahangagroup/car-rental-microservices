package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ReviewRepository extends MongoRepository<Review, String> {
    List<Review> findByVehicleId(String vehicleId);
    List<Review> findByUserId(String userId);
}