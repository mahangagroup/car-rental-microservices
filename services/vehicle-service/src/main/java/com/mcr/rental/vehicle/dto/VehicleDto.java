package com.mcr.rental.vehicle.dto;

import java.math.BigDecimal;

public class VehicleDto {
    private String     id;
    private String     make;
    private String     model;
    private int        year;
    private String     plate;
    private String     status;
    private BigDecimal dailyRate;
    private BigDecimal weeklyRate;
    private BigDecimal monthlyRate;
    private String     location;
    private String     imageUrl;
    private Double     averageRating;
    private String     mileageType;
    private Integer    milesPerDay;
    private BigDecimal extraMileRate;
    private boolean    rideshareEligible;
    private boolean    rideshareUnlimitedMiles;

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

    public BigDecimal getDailyRate() { return dailyRate; }
    public void setDailyRate(BigDecimal dailyRate) { this.dailyRate = dailyRate; }

    public BigDecimal getWeeklyRate() { return weeklyRate; }
    public void setWeeklyRate(BigDecimal weeklyRate) { this.weeklyRate = weeklyRate; }

    public BigDecimal getMonthlyRate() { return monthlyRate; }
    public void setMonthlyRate(BigDecimal monthlyRate) { this.monthlyRate = monthlyRate; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public Double getAverageRating() { return averageRating; }
    public void setAverageRating(Double averageRating) { this.averageRating = averageRating; }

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