package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "bookings")
public class Booking {

    @Id
    private String id;

    private String  userId;
    private String  vehicleId;
    private Instant startDate;
    private Instant endDate;
    private String  status;        // REQUESTED, CONFIRMED, CANCELLED, REJECTED, COMPLETED

    // ── Pricing ──
    private String  rentalType;    // DAILY, WEEKLY, MONTHLY
    private int     rentalDays;
    private double  dailyRate;
    private double  basePrice;
    private double  discountPercent;
    private double  totalPrice;
    private double  taxRate;
    private double  taxAmount;
    private double  grandTotal;    // totalPrice + taxAmount + insurance cost

    // ── Deposit ──
    private double  depositAmount;

    // ── Mileage ──
    private String  mileageOption; // UNLIMITED, LIMITED
    private Integer milesPerDay;
    private Double  extraMileRate;

    // ── Rideshare ──
    private boolean rideshareBooking;

    // ── Risk ──
    private int     riskScore;
    private String  riskBucket;

    // ── Stripe ──
    private String stripeSessionId;

    // ── Insurance ──
    // INSURANCE_CONFIRMED | INSURANCE_UPLOADED | INSURANCE_PENDING
    private String            insuranceCheckInStatus;
    private InsuranceSelection insurance;

    // ── Extensions ──
    private List<BookingExtension> extensions = new ArrayList<>();

    // ── Getters & Setters ──

    public String getId() { return id; }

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

    public String getRentalType() { return rentalType; }
    public void setRentalType(String rentalType) { this.rentalType = rentalType; }

    public int getRentalDays() { return rentalDays; }
    public void setRentalDays(int rentalDays) { this.rentalDays = rentalDays; }

    public double getDailyRate() { return dailyRate; }
    public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }

    public double getBasePrice() { return basePrice; }
    public void setBasePrice(double basePrice) { this.basePrice = basePrice; }

    public double getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(double discountPercent) { this.discountPercent = discountPercent; }

    public double getTotalPrice() { return totalPrice; }
    public void setTotalPrice(double totalPrice) { this.totalPrice = totalPrice; }

    public double getTaxRate() { return taxRate; }
    public void setTaxRate(double taxRate) { this.taxRate = taxRate; }

    public double getTaxAmount() { return taxAmount; }
    public void setTaxAmount(double taxAmount) { this.taxAmount = taxAmount; }

    public double getGrandTotal() { return grandTotal; }
    public void setGrandTotal(double grandTotal) { this.grandTotal = grandTotal; }

    public double getDepositAmount() { return depositAmount; }
    public void setDepositAmount(double depositAmount) { this.depositAmount = depositAmount; }

    public String getMileageOption() { return mileageOption; }
    public void setMileageOption(String mileageOption) { this.mileageOption = mileageOption; }

    public Integer getMilesPerDay() { return milesPerDay; }
    public void setMilesPerDay(Integer milesPerDay) { this.milesPerDay = milesPerDay; }

    public Double getExtraMileRate() { return extraMileRate; }
    public void setExtraMileRate(Double extraMileRate) { this.extraMileRate = extraMileRate; }

    public boolean isRideshareBooking() { return rideshareBooking; }
    public void setRideshareBooking(boolean rideshareBooking) { this.rideshareBooking = rideshareBooking; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public String getRiskBucket() { return riskBucket; }
    public void setRiskBucket(String riskBucket) { this.riskBucket = riskBucket; }

    public String getStripeSessionId() { return stripeSessionId; }
    public void setStripeSessionId(String stripeSessionId) { this.stripeSessionId = stripeSessionId; }

    public String getInsuranceCheckInStatus() { return insuranceCheckInStatus; }
    public void setInsuranceCheckInStatus(String insuranceCheckInStatus) { this.insuranceCheckInStatus = insuranceCheckInStatus; }

    public InsuranceSelection getInsurance() { return insurance; }
    public void setInsurance(InsuranceSelection insurance) {
        this.insurance = insurance;
        // Sync check-in status from the insurance selection
        if (insurance != null) {
            this.insuranceCheckInStatus = insurance.getCheckInStatus();
            // Add insurance cost to grand total
            if ("PROVIDER".equals(insurance.getType())) {
                this.grandTotal = this.totalPrice + this.taxAmount + insurance.getTotalCost();
            }
        }
    }

    public List<BookingExtension> getExtensions() { return extensions; }
    public void setExtensions(List<BookingExtension> extensions) { this.extensions = extensions; }
}