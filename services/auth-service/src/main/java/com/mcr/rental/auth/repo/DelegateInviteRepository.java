package com.mcr.rental.auth.repo;

import com.mcr.rental.auth.model.DelegateInvite;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface DelegateInviteRepository extends MongoRepository<DelegateInvite, String> {
    Optional<DelegateInvite> findByToken(String token);
    Optional<DelegateInvite> findByEmail(String email);
    List<DelegateInvite> findByInvitedBy(String adminId);
    List<DelegateInvite> findByStatus(String status);
}