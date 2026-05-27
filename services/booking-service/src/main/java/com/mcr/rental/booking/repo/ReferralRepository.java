package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.Referral;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ReferralRepository extends MongoRepository<Referral, String> {
    Optional<Referral> findByReferralCode(String referralCode);
    Optional<Referral> findByReferrerId(String referrerId);
}
