package com.mcr.rental.auth.service;

public class BackgroundCheckRequest {
    private String fullName;
    private int age;
    private String licenseNumber;
    private boolean hasCriminalHistory;
    private boolean hasDUI;
    private boolean hasMinorOffenses;
    private boolean hasDrivingRecord;

    public BackgroundCheckRequest() {}

    public BackgroundCheckRequest(String fullName, int age, String licenseNumber,
                                   boolean hasCriminalHistory, boolean hasDUI,
                                   boolean hasMinorOffenses, boolean hasDrivingRecord) {
        this.fullName = fullName;
        this.age = age;
        this.licenseNumber = licenseNumber;
        this.hasCriminalHistory = hasCriminalHistory;
        this.hasDUI = hasDUI;
        this.hasMinorOffenses = hasMinorOffenses;
        this.hasDrivingRecord = hasDrivingRecord;
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public int getAge() { return age; }
    public void setAge(int age) { this.age = age; }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }

    public boolean isHasCriminalHistory() { return hasCriminalHistory; }
    public void setHasCriminalHistory(boolean hasCriminalHistory) { this.hasCriminalHistory = hasCriminalHistory; }

    public boolean isHasDUI() { return hasDUI; }
    public void setHasDUI(boolean hasDUI) { this.hasDUI = hasDUI; }

    public boolean isHasMinorOffenses() { return hasMinorOffenses; }
    public void setHasMinorOffenses(boolean hasMinorOffenses) { this.hasMinorOffenses = hasMinorOffenses; }

    public boolean isHasDrivingRecord() { return hasDrivingRecord; }
    public void setHasDrivingRecord(boolean hasDrivingRecord) { this.hasDrivingRecord = hasDrivingRecord; }
}