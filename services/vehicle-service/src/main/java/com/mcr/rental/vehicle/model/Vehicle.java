package com.mcr.rental.vehicle.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document(collection = "vehicles")
public class Vehicle {

    @Id
    private String id;

    private String     make;
    private String     model;
    private int        year;
    private String     plate;
    private String     status;       // AVAILABLE, UNAVAILABLE, MAINTENANCE
    private String     location;
    private String     imageUrl;

    // ── Pricing tiers ──
    private BigDecimal dailyRate;
    private BigDecimal weeklyRate;   // per week (7 days)
    private BigDecimal monthlyRate;  // per month (30 days)

    // ── Mileage ──
    private String     mileageType;      // UNLIMITED, LIMITED
    private Integer    milesPerDay;      // only used if LIMITED
    private BigDecimal extraMileRate;    // cost per extra mile if LIMITED

    // ── Rideshare eligibility ──
    private boolean    rideshareEligible;  // Uber/Lyft/DoorDash eligible
    private boolean    rideshareUnlimitedMiles; // rideshare always gets unlimited miles

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMake() { return make; }
    public void setMake(String make) { this.make = make; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }

    public String getPlate() { return plate; }
    public void setPlate(String plate) { this.plate = plate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public BigDecimal getDailyRate() { return dailyRate; }
    public void setDailyRate(BigDecimal dailyRate) { this.dailyRate = dailyRate; }

    public BigDecimal getWeeklyRate() { return weeklyRate; }
    public void setWeeklyRate(BigDecimal weeklyRate) { this.weeklyRate = weeklyRate; }

    public BigDecimal getMonthlyRate() { return monthlyRate; }
    public void setMonthlyRate(BigDecimal monthlyRate) { this.monthlyRate = monthlyRate; }

    public String getMileageType() { return mileageType; }
    public void setMileageType(String mileageType) { this.mileageType = mileageType; }

    public Integer getMilesPerDay() { return milesPerDay; }
    public void setMilesPerDay(Integer milesPerDay) { this.milesPerDay = milesPerDay; }

    public BigDecimal getExtraMileRate() { return extraMileRate; }
    public void setExtraMileRate(BigDecimal extraMileRate) { this.extraMileRate = extraMileRate; }

    public boolean isRideshareEligible() { return rideshareEligible; }
    public void setRideshareEligible(boolean rideshareEligible) { this.rideshareEligible = rideshareEligible; }

    public boolean isRideshareUnlimitedMiles() { return rideshareUnlimitedMiles; }
    public void setRideshareUnlimitedMiles(boolean rideshareUnlimitedMiles) { this.rideshareUnlimitedMiles = rideshareUnlimitedMiles; }
}