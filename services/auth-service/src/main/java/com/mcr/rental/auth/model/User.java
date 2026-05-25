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

    // Email verification
    private boolean emailVerified;

    // Background check / risk fields
    private int riskScore;
    private String riskBucket;
    private double depositAmount;
    private boolean bookingRestricted;
    private String backgroundCheckNotes;
    private Instant backgroundCheckedAt;

    // ── Driver License ────────────────────────────────────────────────────
    private String  dlPhotoUrl;         // S3 URL of DL photo
    private String  dlStatus;           // PENDING_REVIEW, APPROVED, REJECTED, EXPIRED
    private String  dlApprovedBy;       // admin userId who approved
    private Instant dlApprovedAt;       // when approved
    private Instant dlExpiresAt;        // DL expiry date (from license itself)
    private Instant dlUploadedAt;       // when customer uploaded
    private String  dlRejectionReason;  // if rejected, why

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
    }

    // ── Getters/Setters ───────────────────────────────────────────────────
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public List<String> getRoles() { return roles; }
    public void setRoles(List<String> roles) { this.roles = roles; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public String getRiskBucket() { return riskBucket; }
    public void setRiskBucket(String riskBucket) { this.riskBucket = riskBucket; }

    public double getDepositAmount() { return depositAmount; }
    public void setDepositAmount(double depositAmount) { this.depositAmount = depositAmount; }

    public boolean isBookingRestricted() { return bookingRestricted; }
    public void setBookingRestricted(boolean bookingRestricted) { this.bookingRestricted = bookingRestricted; }

    public String getBackgroundCheckNotes() { return backgroundCheckNotes; }
    public void setBackgroundCheckNotes(String notes) { this.backgroundCheckNotes = notes; }

    public Instant getBackgroundCheckedAt() { return backgroundCheckedAt; }
    public void setBackgroundCheckedAt(Instant v) { this.backgroundCheckedAt = v; }

    public String getDlPhotoUrl() { return dlPhotoUrl; }
    public void setDlPhotoUrl(String v) { this.dlPhotoUrl = v; }

    public String getDlStatus() { return dlStatus; }
    public void setDlStatus(String v) { this.dlStatus = v; }

    public String getDlApprovedBy() { return dlApprovedBy; }
    public void setDlApprovedBy(String v) { this.dlApprovedBy = v; }

    public Instant getDlApprovedAt() { return dlApprovedAt; }
    public void setDlApprovedAt(Instant v) { this.dlApprovedAt = v; }

    public Instant getDlExpiresAt() { return dlExpiresAt; }
    public void setDlExpiresAt(Instant v) { this.dlExpiresAt = v; }

    public Instant getDlUploadedAt() { return dlUploadedAt; }
    public void setDlUploadedAt(Instant v) { this.dlUploadedAt = v; }

    public String getDlRejectionReason() { return dlRejectionReason; }
    public void setDlRejectionReason(String v) { this.dlRejectionReason = v; }

    // Helper: is DL currently valid (approved and not expired)
    public boolean isDlValid() {
        if (!"APPROVED".equals(dlStatus)) return false;
        if (dlExpiresAt != null && dlExpiresAt.isBefore(Instant.now())) return false;
        return true;
    }
}
