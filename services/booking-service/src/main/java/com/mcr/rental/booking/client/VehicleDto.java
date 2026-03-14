package com.mcr.rental.booking.client;

public class VehicleDto {
  private String id;
  private String make;
  private String model;
  private int year;
  private double dailyRate;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getMake() { return make; }
  public void setMake(String make) { this.make = make; }
  public String getModel() { return model; }
  public void setModel(String model) { this.model = model; }
  public int getYear() { return year; }
  public void setYear(int year) { this.year = year; }
  public double getDailyRate() { return dailyRate; }
  public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }
}
