package com.mcr.rental.user.model;

import java.util.ArrayList;
import java.util.List;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "user_profiles")
public class UserProfile {

    @Id
    private String id;
    private String authUserId;
    private String email;
    private String name;
    private String phone;
    private String address;
    private String licenseNumber;
    private String licenseCountry;
    private Instant createdAt;
    private List<String> roles = new ArrayList<>();
    private boolean bookingRestricted = false;
    private boolean emailVerified = false;

    public UserProfile() {}

    public UserProfile(String authUserId, String email) {
        this.authUserId = authUserId;
        this.email = email;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAuthUserId() { return authUserId; }
    public void setAuthUserId(String authUserId) { this.authUserId = authUserId; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }
    public String getLicenseCountry() { return licenseCountry; }
    public void setLicenseCountry(String licenseCountry) { this.licenseCountry = licenseCountry; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public List<String> getRoles() { return roles; }
    public void setRoles(List<String> roles) { this.roles = roles; }
    public boolean isBookingRestricted() { return bookingRestricted; }
    public void setBookingRestricted(boolean bookingRestricted) { this.bookingRestricted = bookingRestricted; }
    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
}