package com.mcr.rental.auth.repo;

import com.mcr.rental.auth.model.FlaggedUser;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FlaggedUserRepository extends MongoRepository<FlaggedUser, String> {
    List<FlaggedUser> findByStatus(String status);
    List<FlaggedUser> findByUserId(String userId);
    Optional<FlaggedUser> findByEmailAndStatus(String email, String status);
    Optional<FlaggedUser> findByPhoneAndStatus(String phone, String status);
    List<FlaggedUser> findByBookingBlockedTrue();
    List<FlaggedUser> findBySeverity(String severity);
}
