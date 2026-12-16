package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.HostPayoutAccount;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface HostPayoutAccountRepository extends MongoRepository<HostPayoutAccount, String> {
    Optional<HostPayoutAccount> findByHostId(String hostId);
}
