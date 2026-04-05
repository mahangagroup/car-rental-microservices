package com.mcr.rental.vehicle.repo;

import com.mcr.rental.vehicle.model.VehiclePriceOverride;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface VehiclePriceOverrideRepository extends MongoRepository<VehiclePriceOverride, String> {

    List<VehiclePriceOverride> findByVehicleId(String vehicleId);

    // Find active temporary override for a vehicle on a given date
    @Query("{ 'vehicleId': ?0, 'permanent': false, 'startDate': { $lte: ?1 }, 'endDate': { $gte: ?1 } }")
    Optional<VehiclePriceOverride> findActiveOverride(String vehicleId, Instant date);

    // Find permanent override
    Optional<VehiclePriceOverride> findByVehicleIdAndPermanentTrue(String vehicleId);
}