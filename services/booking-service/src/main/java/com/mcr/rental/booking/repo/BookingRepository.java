package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Booking;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface BookingRepository extends MongoRepository<Booking, String> {
  List<Booking> findByUserId(String userId);
}
