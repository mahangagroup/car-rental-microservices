package com.mcr.rental.user.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "user_profiles")
public class UserProfile {

  @Id
  private String id;

  private String authUserId;  // id from auth-service / JWT subject
  private String email;
  private String name;
  private String phone;
  private String address;
  private String licenseNumber;
  private String licenseCountry;
  private Instant createdAt;

  public UserProfile() {}

  public UserProfile(String authUserId, String email) {
    this.authUserId = authUserId;
    this.email = email;
    this.createdAt = Instant.now();
  }

  // getters and setters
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
}
