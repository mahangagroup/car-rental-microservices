package com.mcr.rental.booking.client;

public class VehicleDto {
  private String id;
  private String make;
  private String model;
  private int year;
  private String plate;
  private String status;
  private Double dailyRate;
  private Double weeklyRate;
  private Double monthlyRate;
  private String location;
  private Double averageRating;
  private Integer milesPerDay;
  private Double extraMileRate;
  private String mileageLimitType;
  private Integer mileageLimitPerDay;
  private Boolean eligibleRideShare;
  private Boolean eligibleDelivery;

  public VehicleDto() {}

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

  public Double getDailyRate() { return dailyRate; }
  public void setDailyRate(Double dailyRate) { this.dailyRate = dailyRate; }

  public Double getWeeklyRate() { return weeklyRate; }
  public void setWeeklyRate(Double weeklyRate) { this.weeklyRate = weeklyRate; }

  public Double getMonthlyRate() { return monthlyRate; }
  public void setMonthlyRate(Double monthlyRate) { this.monthlyRate = monthlyRate; }

  public String getLocation() { return location; }
  public void setLocation(String location) { this.location = location; }

  public Double getAverageRating() { return averageRating; }
  public void setAverageRating(Double averageRating) { this.averageRating = averageRating; }

  public Integer getMilesPerDay() { return milesPerDay; }
  public void setMilesPerDay(Integer milesPerDay) { this.milesPerDay = milesPerDay; }

  public Double getExtraMileRate() { return extraMileRate; }
  public void setExtraMileRate(Double extraMileRate) { this.extraMileRate = extraMileRate; }

  public String getMileageLimitType() { return mileageLimitType; }
  public void setMileageLimitType(String mileageLimitType) { this.mileageLimitType = mileageLimitType; }

  public Integer getMileageLimitPerDay() { return mileageLimitPerDay; }
  public void setMileageLimitPerDay(Integer mileageLimitPerDay) { this.mileageLimitPerDay = mileageLimitPerDay; }

  public Boolean getEligibleRideShare() { return eligibleRideShare; }
  public void setEligibleRideShare(Boolean eligibleRideShare) { this.eligibleRideShare = eligibleRideShare; }

  public Boolean getEligibleDelivery() { return eligibleDelivery; }
  public void setEligibleDelivery(Boolean eligibleDelivery) { this.eligibleDelivery = eligibleDelivery; }

    private String hostId;
    public String getHostId() { return hostId; }
    public void setHostId(String hostId) { this.hostId = hostId; }
}


