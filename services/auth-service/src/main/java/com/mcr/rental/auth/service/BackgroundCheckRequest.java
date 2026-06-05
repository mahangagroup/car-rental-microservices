package com.mcr.rental.auth.service;

/**
 * BackgroundCheckRequest — updated for Checkr MVR API.
 *
 * New fields added for Checkr:
 *   - dateOfBirth        (YYYY-MM-DD) — required for MVR
 *   - driverLicenseState (TX, CA...) — required for MVR
 *   - email              — for Checkr candidate record
 *   - phone              — for Checkr candidate record
 *
 * Legacy self-report fields retained as fallback
 * when Checkr is not configured.
 */
public class BackgroundCheckRequest {

    // ── Core fields (existing) ────────────────────────────────────────────────
    private String fullName;
    private int    age;
    private String licenseNumber;

    // ── New Checkr fields ─────────────────────────────────────────────────────
    private String dateOfBirth;         // YYYY-MM-DD — required for MVR
    private String driverLicenseNumber; // same as licenseNumber but explicit
    private String driverLicenseState;  // TX, CA, NY etc — required for MVR
    private String email;               // for Checkr candidate record
    private String phone;               // for Checkr candidate record
    private String checkrCandidateId;   // populated after candidate creation
    private String checkrReportId;      // populated after report creation

    // ── Legacy self-report fields (fallback when Checkr not configured) ───────
    private boolean hasCriminalHistory;
    private boolean hasDUI;
    private boolean hasMinorOffenses;
    private boolean hasDrivingRecord;

    public BackgroundCheckRequest() {}

    // ── Full constructor (new) ────────────────────────────────────────────────
    public BackgroundCheckRequest(String fullName, int age, String licenseNumber,
                                   String dateOfBirth, String driverLicenseState,
                                   String email, String phone) {
        this.fullName            = fullName;
        this.age                 = age;
        this.licenseNumber       = licenseNumber;
        this.driverLicenseNumber = licenseNumber;
        this.dateOfBirth         = dateOfBirth;
        this.driverLicenseState  = driverLicenseState;
        this.email               = email;
        this.phone               = phone;
        this.hasDrivingRecord    = licenseNumber != null && !licenseNumber.isBlank();
    }

    // ── Legacy constructor (backward compatible) ──────────────────────────────
    public BackgroundCheckRequest(String fullName, int age, String licenseNumber,
                                   boolean hasCriminalHistory, boolean hasDUI,
                                   boolean hasMinorOffenses, boolean hasDrivingRecord) {
        this.fullName            = fullName;
        this.age                 = age;
        this.licenseNumber       = licenseNumber;
        this.driverLicenseNumber = licenseNumber;
        this.hasCriminalHistory  = hasCriminalHistory;
        this.hasDUI              = hasDUI;
        this.hasMinorOffenses    = hasMinorOffenses;
        this.hasDrivingRecord    = hasDrivingRecord;
    }

    // ── Getters / Setters ─────────────────────────────────────────────────────
    public String getFullName()                             { return fullName; }
    public void   setFullName(String v)                     { this.fullName = v; }
    public int    getAge()                                  { return age; }
    public void   setAge(int v)                             { this.age = v; }
    public String getLicenseNumber()                        { return licenseNumber; }
    public void   setLicenseNumber(String v)                { this.licenseNumber = v; this.driverLicenseNumber = v; }
    public String getDateOfBirth()                          { return dateOfBirth; }
    public void   setDateOfBirth(String v)                  { this.dateOfBirth = v; }
    public String getDriverLicenseNumber()                  { return driverLicenseNumber != null ? driverLicenseNumber : licenseNumber; }
    public void   setDriverLicenseNumber(String v)          { this.driverLicenseNumber = v; this.licenseNumber = v; }
    public String getDriverLicenseState()                   { return driverLicenseState; }
    public void   setDriverLicenseState(String v)           { this.driverLicenseState = v; }
    public String getEmail()                                { return email; }
    public void   setEmail(String v)                        { this.email = v; }
    public String getPhone()                                { return phone; }
    public void   setPhone(String v)                        { this.phone = v; }
    public String getCheckrCandidateId()                    { return checkrCandidateId; }
    public void   setCheckrCandidateId(String v)            { this.checkrCandidateId = v; }
    public String getCheckrReportId()                       { return checkrReportId; }
    public void   setCheckrReportId(String v)               { this.checkrReportId = v; }
    public boolean isHasCriminalHistory()                   { return hasCriminalHistory; }
    public void   setHasCriminalHistory(boolean v)          { this.hasCriminalHistory = v; }
    public boolean isHasDUI()                               { return hasDUI; }
    public void   setHasDUI(boolean v)                      { this.hasDUI = v; }
    public boolean isHasMinorOffenses()                     { return hasMinorOffenses; }
    public void   setHasMinorOffenses(boolean v)            { this.hasMinorOffenses = v; }
    public boolean isHasDrivingRecord()                     { return hasDrivingRecord; }
    public void   setHasDrivingRecord(boolean v)            { this.hasDrivingRecord = v; }
}
