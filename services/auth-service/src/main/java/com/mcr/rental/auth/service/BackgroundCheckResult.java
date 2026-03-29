package com.mcr.rental.auth.service;

public class BackgroundCheckResult {
    private int riskScore;
    private String riskBucket;
    private double depositAmount;
    private boolean restricted;
    private String notes;

    public BackgroundCheckResult() {}

    public BackgroundCheckResult(int riskScore, String riskBucket, double depositAmount,
                                  boolean restricted, String notes) {
        this.riskScore = riskScore;
        this.riskBucket = riskBucket;
        this.depositAmount = depositAmount;
        this.restricted = restricted;
        this.notes = notes;
    }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public String getRiskBucket() { return riskBucket; }
    public void setRiskBucket(String riskBucket) { this.riskBucket = riskBucket; }

    public double getDepositAmount() { return depositAmount; }
    public void setDepositAmount(double depositAmount) { this.depositAmount = depositAmount; }

    public boolean isRestricted() { return restricted; }
    public void setRestricted(boolean restricted) { this.restricted = restricted; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}