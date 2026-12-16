package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Toll;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TollRepository extends MongoRepository<Toll, String> {
    boolean existsByTransactionId(String transactionId);
    List<Toll> findByStatus(String status);
}
