package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Booking;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends MongoRepository<Booking, String> {
  List<Booking> findByUserId(String userId);
  List<Booking> findByVehicleIdAndStatusIn(String vehicleId, List<String> statuses);
  Optional<Booking> findByStripeSessionId(String sessionId);
  // optional: find bookings overlapping a period
  List<Booking> findByVehicleIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(String vehicleId, LocalDate end, LocalDate start);
}
