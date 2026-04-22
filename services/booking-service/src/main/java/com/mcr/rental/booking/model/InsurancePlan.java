package com.mcr.rental.booking.model;

public class InsurancePlan {

    private String planId;
    private String provider;       // BONZAH | SURE
    private String planName;
    private String description;
    private double dailyRate;
    private double totalCost;      // dailyRate * rentalDays
    private String coverageLimit;  // e.g. "$35,000"
    private String deductible;     // e.g. "$500" or "None"
    private boolean recommended;

    public InsurancePlan() {}

    public InsurancePlan(String planId, String provider, String planName, String description,
                         double dailyRate, double totalCost, String coverageLimit,
                         String deductible, boolean recommended) {
        this.planId        = planId;
        this.provider      = provider;
        this.planName      = planName;
        this.description   = description;
        this.dailyRate     = dailyRate;
        this.totalCost     = totalCost;
        this.coverageLimit = coverageLimit;
        this.deductible    = deductible;
        this.recommended   = recommended;
    }

    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public double getDailyRate() { return dailyRate; }
    public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }

    public double getTotalCost() { return totalCost; }
    public void setTotalCost(double totalCost) { this.totalCost = totalCost; }

    public String getCoverageLimit() { return coverageLimit; }
    public void setCoverageLimit(String coverageLimit) { this.coverageLimit = coverageLimit; }

    public String getDeductible() { return deductible; }
    public void setDeductible(String deductible) { this.deductible = deductible; }

    public boolean isRecommended() { return recommended; }
    public void setRecommended(boolean recommended) { this.recommended = recommended; }
}