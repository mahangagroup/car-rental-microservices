package com.mcr.rental.booking.client;

import java.math.BigDecimal;

public class VehicleDto {
  private String     id;
  private String     make;
  private String     model;
  private int        year;
  private BigDecimal dailyRate;
  private BigDecimal weeklyRate;
  private BigDecimal monthlyRate;
  private Integer    milesPerDay;
  private BigDecimal extraMileRate;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }

  public String getMake() { return make; }
  public void setMake(String make) { this.make = make; }

  public String getModel() { return model; }
  public void setModel(String model) { this.model = model; }

  public int getYear() { return year; }
  public void setYear(int year) { this.year = year; }

  public BigDecimal getDailyRate() { return dailyRate; }
  public void setDailyRate(BigDecimal dailyRate) { this.dailyRate = dailyRate; }

  public BigDecimal getWeeklyRate() { return weeklyRate; }
  public void setWeeklyRate(BigDecimal weeklyRate) { this.weeklyRate = weeklyRate; }

  public BigDecimal getMonthlyRate() { return monthlyRate; }
  public void setMonthlyRate(BigDecimal monthlyRate) { this.monthlyRate = monthlyRate; }

  public Integer getMilesPerDay() { return milesPerDay; }
  public void setMilesPerDay(Integer milesPerDay) { this.milesPerDay = milesPerDay; }

  public BigDecimal getExtraMileRate() { return extraMileRate; }
  public void setExtraMileRate(BigDecimal extraMileRate) { this.extraMileRate = extraMileRate; }
}
