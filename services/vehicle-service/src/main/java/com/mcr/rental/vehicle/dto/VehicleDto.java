package com.mcr.rental.vehicle.dto;

import com.mcr.rental.vehicle.model.VehicleFeatures;

import java.math.BigDecimal;
import java.util.List;

public class VehicleDto {
    private String          id;
    private String          make;
    private String          model;
    private int             year;
    private String          plate;
    private String          status;
    private String          location;
    private String          description;
    private String          transmission;
    private String          fuelType;
    private int             mpg;
    private int             seats;
    private int             minAge;
    private String          imageUrl;
    private List<String>    photoUrls;
    private BigDecimal      dailyRate;
    private BigDecimal      weeklyRate;
    private BigDecimal      monthlyRate;
    private String          mileageType;
    private Integer         milesPerDay;
    private BigDecimal      extraMileRate;
    private boolean         rideshareEligible;
    private boolean         rideshareUnlimitedMiles;
    private VehicleFeatures features;
    private boolean         noSmoking;
    private boolean         petFriendly;
    private boolean         noOffRoading;
    private List<String>    customRules;
    private List<String>    pickupLocationIds;
    private String          hostId;
    private boolean         deliveryAvailable;
    private int             deliveryRadiusMiles;
    private Double          deliveryFee;
    private Double          averageRating;

    public String getId() { return id; }
    public void setId(String v) { this.id = v; }
    public String getMake() { return make; }
    public void setMake(String v) { this.make = v; }
    public String getModel() { return model; }
    public void setModel(String v) { this.model = v; }
    public int getYear() { return year; }
    public void setYear(int v) { this.year = v; }
    public String getPlate() { return plate; }
    public void setPlate(String v) { this.plate = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getLocation() { return location; }
    public void setLocation(String v) { this.location = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public String getTransmission() { return transmission; }
    public void setTransmission(String v) { this.transmission = v; }
    public String getFuelType() { return fuelType; }
    public void setFuelType(String v) { this.fuelType = v; }
    public int getMpg() { return mpg; }
    public void setMpg(int v) { this.mpg = v; }
    public int getSeats() { return seats; }
    public void setSeats(int v) { this.seats = v; }
    public int getMinAge() { return minAge; }
    public void setMinAge(int v) { this.minAge = v; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String v) { this.imageUrl = v; }
    public List<String> getPhotoUrls() { return photoUrls; }
    public void setPhotoUrls(List<String> v) { this.photoUrls = v; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public void setDailyRate(BigDecimal v) { this.dailyRate = v; }
    public BigDecimal getWeeklyRate() { return weeklyRate; }
    public void setWeeklyRate(BigDecimal v) { this.weeklyRate = v; }
    public BigDecimal getMonthlyRate() { return monthlyRate; }
    public void setMonthlyRate(BigDecimal v) { this.monthlyRate = v; }
    public String getMileageType() { return mileageType; }
    public void setMileageType(String v) { this.mileageType = v; }
    public Integer getMilesPerDay() { return milesPerDay; }
    public void setMilesPerDay(Integer v) { this.milesPerDay = v; }
    public BigDecimal getExtraMileRate() { return extraMileRate; }
    public void setExtraMileRate(BigDecimal v) { this.extraMileRate = v; }
    public boolean isRideshareEligible() { return rideshareEligible; }
    public void setRideshareEligible(boolean v) { this.rideshareEligible = v; }
    public boolean isRideshareUnlimitedMiles() { return rideshareUnlimitedMiles; }
    public void setRideshareUnlimitedMiles(boolean v) { this.rideshareUnlimitedMiles = v; }
    public VehicleFeatures getFeatures() { return features; }
    public void setFeatures(VehicleFeatures v) { this.features = v; }
    public boolean isNoSmoking() { return noSmoking; }
    public void setNoSmoking(boolean v) { this.noSmoking = v; }
    public boolean isPetFriendly() { return petFriendly; }
    public void setPetFriendly(boolean v) { this.petFriendly = v; }
    public boolean isNoOffRoading() { return noOffRoading; }
    public void setNoOffRoading(boolean v) { this.noOffRoading = v; }
    public List<String> getCustomRules() { return customRules; }
    public void setCustomRules(List<String> v) { this.customRules = v; }
    public List<String> getPickupLocationIds() { return pickupLocationIds; }
    public void setPickupLocationIds(List<String> v) { this.pickupLocationIds = v; }
    public Double getDeliveryFee() { return deliveryFee; }
    public void setDeliveryFee(Double v) { this.deliveryFee = v; }
    public String  getHostId() { return hostId; }
    public void    setHostId(String v) { this.hostId = v; }
    public boolean isDeliveryAvailable() { return deliveryAvailable; }
    public void setDeliveryAvailable(boolean v) { this.deliveryAvailable = v; }
    public int getDeliveryRadiusMiles() { return deliveryRadiusMiles; }
    public void setDeliveryRadiusMiles(int v) { this.deliveryRadiusMiles = v; }
    public Double getAverageRating() { return averageRating; }
    public void setAverageRating(Double v) { this.averageRating = v; }
}