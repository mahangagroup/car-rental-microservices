package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.TripCityTrip;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface TripCityTripRepository extends MongoRepository<TripCityTrip, String> {
    Optional<TripCityTrip> findByTripId(String tripId);
    List<TripCityTrip> findByStatus(String status);
}
