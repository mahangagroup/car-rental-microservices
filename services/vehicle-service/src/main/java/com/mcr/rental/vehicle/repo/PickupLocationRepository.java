package com.mcr.rental.vehicle.repo;

import com.mcr.rental.vehicle.model.PickupLocation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface PickupLocationRepository extends MongoRepository<PickupLocation, String> {
    List<PickupLocation> findByActiveTrue();
    Optional<PickupLocation> findByIsHomeBaseTrue();
}