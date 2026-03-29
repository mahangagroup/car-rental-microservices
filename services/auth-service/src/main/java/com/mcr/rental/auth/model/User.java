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

    public User() {}

    public User(String email, String passwordHash, List<String> roles, String name, String phone) {
        this.email         = email;
        this.passwordHash  = passwordHash;
        this.roles         = roles;
        this.name          = name;
        this.phone         = phone;
        this.createdAt     = Instant.now();
        this.emailVerified = false;
        this.riskScore     = 1;
        this.riskBucket    = "LOW";
        this.depositAmount = 100.0;
        this.bookingRestricted = false;
    }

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
    public void setBackgroundCheckedAt(Instant backgroundCheckedAt) { this.backgroundCheckedAt = backgroundCheckedAt; }
}