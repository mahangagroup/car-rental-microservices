package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.CollectionEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CollectionEventRepository extends MongoRepository<CollectionEvent, String> {
    List<CollectionEvent> findByBookingIdOrderByAtDesc(String bookingId);
}
