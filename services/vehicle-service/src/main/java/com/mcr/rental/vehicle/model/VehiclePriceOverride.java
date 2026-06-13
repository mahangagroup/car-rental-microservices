package com.mcr.rental.vehicle.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "vehicle_price_overrides")
public class VehiclePriceOverride {

    @Id
    private String id;

    private String vehicleId;
    private double newDailyRate;
    private Double newWeeklyRate;
    private Double newMonthlyRate;
    private boolean permanent;    // true = permanent price change, false = date range only
    private Instant startDate;    // null if permanent
    private Instant endDate;      // null if permanent
    private String note;
    private String createdBy;
    private Instant createdAt;

    public VehiclePriceOverride() {}

    public String getId() { return id; }

    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }

    public double getNewDailyRate() { return newDailyRate; }
    public void setNewDailyRate(double newDailyRate) { this.newDailyRate = newDailyRate; }
    public Double getNewWeeklyRate() { return newWeeklyRate; }
    public void setNewWeeklyRate(Double newWeeklyRate) { this.newWeeklyRate = newWeeklyRate; }
    public Double getNewMonthlyRate() { return newMonthlyRate; }
    public void setNewMonthlyRate(Double newMonthlyRate) { this.newMonthlyRate = newMonthlyRate; }

    public boolean isPermanent() { return permanent; }
    public void setPermanent(boolean permanent) { this.permanent = permanent; }

    public Instant getStartDate() { return startDate; }
    public void setStartDate(Instant startDate) { this.startDate = startDate; }

    public Instant getEndDate() { return endDate; }
    public void setEndDate(Instant endDate) { this.endDate = endDate; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}