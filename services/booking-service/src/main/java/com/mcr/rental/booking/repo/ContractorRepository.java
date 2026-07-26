package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Contractor;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ContractorRepository extends MongoRepository<Contractor, String> {
    List<Contractor> findByStatus(String status);
    Optional<Contractor> findByUserId(String userId);
    Optional<Contractor> findByEmail(String email);
    List<Contractor> findByDlStatus(String dlStatus);
}
