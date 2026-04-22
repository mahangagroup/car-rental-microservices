package com.mcr.rental.booking.model;

import java.time.Instant;

public class InsuranceSelection {

    // PROVIDER | OWN | DECLINED
    private String type;

    // BONZAH | SURE | null
    private String provider;

    private String planId;
    private String planName;
    private double dailyRate;
    private double totalCost;

    // Set when type = OWN (file URL from storage)
    private String uploadedPolicyUrl;

    // INSURANCE_CONFIRMED | INSURANCE_UPLOADED | INSURANCE_PENDING
    private String checkInStatus;

    private Instant confirmedAt;

    public InsuranceSelection() {}

    // ── Getters & Setters ──

    public String getType() { return type; }
    public void setType(String type) {
        this.type = type;
        this.confirmedAt = Instant.now();
        this.checkInStatus = switch (type) {
            case "PROVIDER"  -> "INSURANCE_CONFIRMED";
            case "OWN"       -> "INSURANCE_UPLOADED";
            case "DECLINED"  -> "INSURANCE_PENDING";
            default          -> "INSURANCE_PENDING";
        };
    }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public double getDailyRate() { return dailyRate; }
    public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }

    public double getTotalCost() { return totalCost; }
    public void setTotalCost(double totalCost) { this.totalCost = totalCost; }

    public String getUploadedPolicyUrl() { return uploadedPolicyUrl; }
    public void setUploadedPolicyUrl(String uploadedPolicyUrl) { this.uploadedPolicyUrl = uploadedPolicyUrl; }

    public String getCheckInStatus() { return checkInStatus; }
    public void setCheckInStatus(String checkInStatus) { this.checkInStatus = checkInStatus; }

    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }
}