package com.mcr.rental.auth.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;
import java.util.List;

@Document(collection = "users")
public class User {

    @Id
    private String id;

    @Indexed(unique = true)
    private String email;

    private String passwordHash;
    private List<String> roles;
    private String name;
    private String phone;
    private Instant createdAt;
    private Instant lastLoginAt;

    // Email verification
    private boolean emailVerified;
    private String  authProvider;   // EMAIL, GOOGLE
    private String  verifyToken;

    // Background check / risk fields
    private int riskScore;
    private String riskBucket;
    private double depositAmount;
    private boolean smsConsent;
    private boolean bookingRestricted;
    private String backgroundCheckNotes;
    private Instant backgroundCheckedAt;

    // ── Driver License ────────────────────────────────────────────────────
    private String  dlPhotoUrl;         // legacy field (front photo)
    private String  dlFrontPhotoUrl;    // DL front photo
    private String  dlBackPhotoUrl;     // DL back photo (new — required)
    private String  dlSelfieUrl;        // selfie for face match
    private String  dlNumber;           // DL number entered by user
    private String  dlState;            // issuing state
    private String  dlStatus;           // PENDING_REVIEW, APPROVED, REJECTED, EXPIRED
    private String  dlApprovedBy;
    private Instant dlApprovedAt;
    private Instant dlExpiresAt;
    private Instant dlUploadedAt;
    private String  dlRejectionReason;

    // ── KYC follow-up tracking ────────────────────────────────────────────
    private Boolean sent24hFollowUp;
    private Boolean sent72hFollowUp;
    private Boolean sentDlExpiryWarning;

    // ── Flag tracking ─────────────────────────────────────────────────────
    private boolean flagged;
    private String  flagReason;
    private int     flagCount;

    public User() {}

    public User(String email, String passwordHash, List<String> roles, String name, String phone) {
        this.email             = email;
        this.passwordHash      = passwordHash;
        this.roles             = roles;
        this.name              = name;
        this.phone             = phone;
        this.createdAt         = Instant.now();
        this.emailVerified     = false;
        this.riskScore         = 1;
        this.riskBucket        = "LOW";
        this.depositAmount     = 100.0;
        this.bookingRestricted = false;
        this.flagged           = false;
        this.flagCount         = 0;
    }

    // ── Getters/Setters ───────────────────────────────────────────────────
    public String getId()                              { return id; }
    public void setId(String id)                       { this.id = id; }
    public String getEmail()                           { return email; }
    public void setEmail(String email)                 { this.email = email; }
    public String getPasswordHash()                    { return passwordHash; }
    public void setPasswordHash(String v)              { this.passwordHash = v; }
    public List<String> getRoles()                     { return roles; }
    public void setRoles(List<String> roles)           { this.roles = roles; }
    public String getName()                            { return name; }
    public void setName(String name)                   { this.name = name; }
    public String getPhone()                           { return phone; }
    public void setPhone(String phone)                 { this.phone = phone; }
    public Instant getCreatedAt()                      { return createdAt; }
    public void setCreatedAt(Instant v)                { this.createdAt = v; }
    public Instant getLastLoginAt()                    { return lastLoginAt; }
    public void setLastLoginAt(Instant v)              { this.lastLoginAt = v; }
    public boolean isEmailVerified()                   { return emailVerified; }
    public void setEmailVerified(boolean v)            { this.emailVerified = v; }
    public String getAuthProvider()                    { return authProvider; }
    public void setAuthProvider(String v)              { this.authProvider = v; }
    public String getVerifyToken()                     { return verifyToken; }
    public void setVerifyToken(String v)               { this.verifyToken = v; }
    public int getRiskScore()                          { return riskScore; }
    public void setRiskScore(int v)                    { this.riskScore = v; }
    public String getRiskBucket()                      { return riskBucket; }
    public void setRiskBucket(String v)                { this.riskBucket = v; }
    public double getDepositAmount()                   { return depositAmount; }
    public void setDepositAmount(double v)             { this.depositAmount = v; }
    public boolean isSmsConsent()                      { return smsConsent; }
    public void setSmsConsent(boolean v)               { this.smsConsent = v; }
    public boolean isBookingRestricted()               { return bookingRestricted; }
    public void setBookingRestricted(boolean v)        { this.bookingRestricted = v; }
    public String getBackgroundCheckNotes()            { return backgroundCheckNotes; }
    public void setBackgroundCheckNotes(String v)      { this.backgroundCheckNotes = v; }
    public Instant getBackgroundCheckedAt()            { return backgroundCheckedAt; }
    public void setBackgroundCheckedAt(Instant v)      { this.backgroundCheckedAt = v; }
    public String getDlPhotoUrl()                      { return dlPhotoUrl; }
    public void setDlPhotoUrl(String v)                { this.dlPhotoUrl = v; }
    public String getDlFrontPhotoUrl()                 { return dlFrontPhotoUrl; }
    public void setDlFrontPhotoUrl(String v)           { this.dlFrontPhotoUrl = v; }
    public String getDlBackPhotoUrl()                  { return dlBackPhotoUrl; }
    public void setDlBackPhotoUrl(String v)            { this.dlBackPhotoUrl = v; }
    public String getDlSelfieUrl()                     { return dlSelfieUrl; }
    public void setDlSelfieUrl(String v)               { this.dlSelfieUrl = v; }
    public String getDlNumber()                        { return dlNumber; }
    public void setDlNumber(String v)                  { this.dlNumber = v; }
    public String getDlState()                         { return dlState; }
    public void setDlState(String v)                   { this.dlState = v; }
    public String getDlStatus()                        { return dlStatus; }
    public void setDlStatus(String v)                  { this.dlStatus = v; }
    public String getDlApprovedBy()                    { return dlApprovedBy; }
    public void setDlApprovedBy(String v)              { this.dlApprovedBy = v; }
    public Instant getDlApprovedAt()                   { return dlApprovedAt; }
    public void setDlApprovedAt(Instant v)             { this.dlApprovedAt = v; }
    public Instant getDlExpiresAt()                    { return dlExpiresAt; }
    public void setDlExpiresAt(Instant v)              { this.dlExpiresAt = v; }
    public Instant getDlUploadedAt()                   { return dlUploadedAt; }
    public void setDlUploadedAt(Instant v)             { this.dlUploadedAt = v; }
    public String getDlRejectionReason()               { return dlRejectionReason; }
    public void setDlRejectionReason(String v)         { this.dlRejectionReason = v; }
    public Boolean getSent24hFollowUp()                { return sent24hFollowUp; }
    public void setSent24hFollowUp(Boolean v)          { this.sent24hFollowUp = v; }
    public Boolean getSent72hFollowUp()                { return sent72hFollowUp; }
    public void setSent72hFollowUp(Boolean v)          { this.sent72hFollowUp = v; }
    public Boolean getSentDlExpiryWarning()            { return sentDlExpiryWarning; }
    public void setSentDlExpiryWarning(Boolean v)      { this.sentDlExpiryWarning = v; }
    public boolean isFlagged()                         { return flagged; }
    public void setFlagged(boolean v)                  { this.flagged = v; }
    public String getFlagReason()                      { return flagReason; }
    public void setFlagReason(String v)                { this.flagReason = v; }
    public int getFlagCount()                          { return flagCount; }
    public void setFlagCount(int v)                    { this.flagCount = v; }

    // ── Helpers ───────────────────────────────────────────────────────────
    public boolean isDlValid() {
        if (!"APPROVED".equals(dlStatus)) return false;
        if (dlExpiresAt != null && dlExpiresAt.isBefore(Instant.now())) return false;
        return true;
    }

    public String getEffectiveDlFrontUrl() {
        if (dlFrontPhotoUrl != null && !dlFrontPhotoUrl.isBlank()) return dlFrontPhotoUrl;
        return dlPhotoUrl;
    }
}
