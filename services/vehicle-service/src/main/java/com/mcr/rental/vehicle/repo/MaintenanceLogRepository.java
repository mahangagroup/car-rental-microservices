package com.mcr.rental.vehicle.repo;

import com.mcr.rental.vehicle.model.MaintenanceLog;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface MaintenanceLogRepository extends MongoRepository<MaintenanceLog, String> {
    List<MaintenanceLog> findByVehicleIdOrderByServiceDateDesc(String vehicleId);
}
