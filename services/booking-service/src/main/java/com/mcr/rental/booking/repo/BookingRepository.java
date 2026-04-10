package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Booking;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends MongoRepository<Booking, String> {
    
    // Find all bookings for a specific user
    List<Booking> findByUserId(String userId);
    
    // Find booking by Stripe session ID (if using payment integration)
    Optional<Booking> findByStripeSessionId(String sessionId);
    
    // Find all bookings for a specific vehicle
    List<Booking> findByVehicleId(String vehicleId);
    
    // Find bookings by status
    List<Booking> findByStatus(String status);
    
    // Find bookings by user and status
    List<Booking> findByUserIdAndStatus(String userId, String status);
    
    // ADD THIS METHOD - Find bookings by vehicle and multiple statuses
    List<Booking> findByVehicleIdAndStatusIn(String vehicleId, List<String> statuses);
}
