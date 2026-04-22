package com.mcr.rental.auth.repo;

import com.mcr.rental.auth.model.PasswordResetToken;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface PasswordResetTokenRepository extends MongoRepository<PasswordResetToken, String> {
    Optional<PasswordResetToken> findTopByEmailOrderByCreatedAtDesc(String email);
}