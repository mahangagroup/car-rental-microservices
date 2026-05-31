package com.mcr.rental.auth.repo;

import com.mcr.rental.auth.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    List<User> findByEmailVerifiedFalse();
    List<User> findByDlStatus(String dlStatus);
    Optional<User> findByVerifyToken(String token);
}
