package com.mcr.rental.booking.review;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ReviewRepository extends MongoRepository<Review, String> {
  List<Review> findByVehicleId(String vehicleId);
  List<Review> findByBookingId(String bookingId);
}
