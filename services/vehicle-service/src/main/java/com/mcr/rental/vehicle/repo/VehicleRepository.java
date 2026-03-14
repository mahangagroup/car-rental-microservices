package com.mcr.rental.vehicle.repo;

import com.mcr.rental.vehicle.model.Vehicle;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface VehicleRepository extends MongoRepository<Vehicle, String> {
}
