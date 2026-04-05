package com.mcr.rental.vehicle.repo;

import com.mcr.rental.vehicle.model.VehicleBlockedDate;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;

public interface VehicleBlockedDateRepository extends MongoRepository<VehicleBlockedDate, String> {

    List<VehicleBlockedDate> findByVehicleId(String vehicleId);

    // Find any blocked ranges that overlap with a given date range
    @Query("{ 'vehicleId': ?0, 'startDate': { $lte: ?2 }, 'endDate': { $gte: ?1 } }")
    List<VehicleBlockedDate> findOverlapping(String vehicleId, Instant start, Instant end);
}