package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.TuroEarnings;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface TuroEarningsRepository extends MongoRepository<TuroEarnings, String> {
    Optional<TuroEarnings> findTopByOrderByUploadedAtDesc();
}
