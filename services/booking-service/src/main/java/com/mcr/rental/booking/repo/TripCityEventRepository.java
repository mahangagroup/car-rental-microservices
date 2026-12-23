package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.TripCityEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TripCityEventRepository extends MongoRepository<TripCityEvent, String> {
    List<TripCityEvent> findByTripIdOrderByAtDesc(String tripId);
}
