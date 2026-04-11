package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.TripAudit;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface TripAuditRepository extends MongoRepository<TripAudit, String> {
    Optional<TripAudit> findByBookingId(String bookingId);
}