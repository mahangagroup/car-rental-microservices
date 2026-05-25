package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.RentalSettings;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RentalSettingsRepository extends MongoRepository<RentalSettings, String> {
}
