package com.mcr.rental.vehicle.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "vehicle_blocked_dates")
public class VehicleBlockedDate {

    @Id
    private String id;

    private String vehicleId;
    private Instant startDate;
    private Instant endDate;
    private String reason;       // e.g. "MAINTENANCE", "RESERVED", "OTHER"
    private String createdBy;    // admin userId
    private Instant createdAt;

    public VehicleBlockedDate() {}

    public VehicleBlockedDate(String vehicleId, Instant startDate, Instant endDate,
                               String reason, String createdBy) {
        this.vehicleId = vehicleId;
        this.startDate = startDate;
        this.endDate   = endDate;
        this.reason    = reason;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
    public Instant getStartDate() { return startDate; }
    public void setStartDate(Instant startDate) { this.startDate = startDate; }
    public Instant getEndDate() { return endDate; }
    public void setEndDate(Instant endDate) { this.endDate = endDate; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}