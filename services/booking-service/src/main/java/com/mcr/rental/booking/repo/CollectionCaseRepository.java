package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.CollectionCase;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface CollectionCaseRepository extends MongoRepository<CollectionCase, String> {
    Optional<CollectionCase> findByBookingId(String bookingId);
}
