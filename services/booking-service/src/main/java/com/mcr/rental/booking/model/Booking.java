package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "bookings")
public class Booking {
  @Id
  private String id;

  private String userId;
  private String vehicleId;
  private Instant startDate;
  private Instant endDate;
  private String status; // REQUESTED, CONFIRMED, CANCELLED
  private int rentalDays;
  private double dailyRate;
  private double discountPercent; // 0–100
  private double totalPrice;
  private double basePrice;
  private double depositAmount;
  private int riskScore;
  private String riskBucket; // LOW, MEDIUM, HIGH



  public Booking() {}

  // getters and setters
  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getUserId() { return userId; }
  public void setUserId(String userId) { this.userId = userId; }
  public String getVehicleId() { return vehicleId; }
  public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
  public Instant getStartDate() { return startDate; }
  public void setStartDate(Instant startDate) { this.startDate = startDate; }
  public Instant getEndDate() { return endDate; }
  public void setEndDate(Instant endDate) { this.endDate = endDate; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public int getRentalDays() { return rentalDays; }
  public void setRentalDays(int rentalDays) { this.rentalDays = rentalDays; }
  public double getDailyRate() { return dailyRate; }
  public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }
  public double getDiscountPercent() { return discountPercent; }
  public void setDiscountPercent(double discountPercent) { this.discountPercent = discountPercent; }
  public double getTotalPrice() { return totalPrice; }
  public void setTotalPrice(double totalPrice) { this.totalPrice = totalPrice; }
  public double getBasePrice() { return basePrice; }
  public void setBasePrice(double basePrice) { this.basePrice = basePrice; }

  public double getDepositAmount() { return depositAmount; }
  public void setDepositAmount(double depositAmount) { this.depositAmount = depositAmount; }

  public int getRiskScore() { return riskScore; }
  public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

  public String getRiskBucket() { return riskBucket; }
  public void setRiskBucket(String riskBucket) { this.riskBucket = riskBucket; }


}
