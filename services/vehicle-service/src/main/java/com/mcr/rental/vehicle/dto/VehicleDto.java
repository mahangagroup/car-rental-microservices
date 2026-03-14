package com.mcr.rental.vehicle.dto;

import java.math.BigDecimal;

public class VehicleDto {
  private String id;
  private String make;
  private String model;
  private int year;
  private String plate;
  private String status;
  private BigDecimal dailyRate;
  private String location;
  private Double averageRating; // nullable

  // getters/setters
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
  public String getLocation() { return location; }
  public void setLocation(String location) { this.location = location; }
  public Double getAverageRating() { return averageRating; }
  public void setAverageRating(Double averageRating) { this.averageRating = averageRating; }
}
