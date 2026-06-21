package com.mcr.rental.auth.repository;

import com.mcr.rental.auth.model.Host;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;
import java.util.Optional;

public interface HostRepository extends MongoRepository<Host, String> {
    Optional<Host> findByUserId(String userId);
    List<Host> findByStatus(String status);
    List<Host> findByState(String state);
}
