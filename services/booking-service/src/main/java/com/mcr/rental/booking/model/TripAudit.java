package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "trip_audits")
public class TripAudit {

    @Id
    private String id;

    private String bookingId;
    private String userId;
    private String vehicleId;

    // ── Identity Verification ──
    private String  identityStatus;       // PENDING, SUBMITTED, VERIFIED, FAILED
    private String  stripeVerificationId; // Stripe Identity session ID
    private Instant identityVerifiedAt;

    // ── Pre-trip Photos (posted by MCR admin) ──
    private List<TripPhoto> adminPreTripPhotos = new ArrayList<>();
    private Instant         adminPhotoPostedAt;

    // ── Check-in ──
    private String       checkinStatus;    // PENDING, IN_PROGRESS, COMPLETED
    private List<TripPhoto> checkinExteriorPhotos = new ArrayList<>();
    private List<TripPhoto> checkinInteriorPhotos = new ArrayList<>();
    private List<TripPhoto> checkinDashboardPhotos = new ArrayList<>();
    private Integer      checkinMileage;
    private String       checkinFuelLevel;  // FULL, THREE_QUARTER, HALF, QUARTER, EMPTY
    private Instant      checkinCompletedAt;

    // ── During Trip ──
    private List<DamageReport> damageReports = new ArrayList<>();
    private boolean            returnedEarly;
    private Instant            earlyReturnDate;

    // ── Return / Check-out ──
    private String       checkoutStatus;   // PENDING, IN_PROGRESS, COMPLETED
    private List<TripPhoto> checkoutPhotos = new ArrayList<>();
    private Integer      checkoutMileage;
    private String       checkoutFuelLevel;
    private Instant      checkoutCompletedAt;
    private boolean      tripCompleted;

    // ── Timestamps ──
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    // ── Getters & Setters ──
    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public void setBookingId(String v) { this.bookingId = v; }
    public String getUserId() { return userId; }
    public void setUserId(String v) { this.userId = v; }
    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String v) { this.vehicleId = v; }
    public String getIdentityStatus() { return identityStatus; }
    public void setIdentityStatus(String v) { this.identityStatus = v; this.updatedAt = Instant.now(); }
    public String getStripeVerificationId() { return stripeVerificationId; }
    public void setStripeVerificationId(String v) { this.stripeVerificationId = v; }
    public Instant getIdentityVerifiedAt() { return identityVerifiedAt; }
    public void setIdentityVerifiedAt(Instant v) { this.identityVerifiedAt = v; }
    public List<TripPhoto> getAdminPreTripPhotos() { return adminPreTripPhotos; }
    public void setAdminPreTripPhotos(List<TripPhoto> v) { this.adminPreTripPhotos = v; }
    public Instant getAdminPhotoPostedAt() { return adminPhotoPostedAt; }
    public void setAdminPhotoPostedAt(Instant v) { this.adminPhotoPostedAt = v; }
    public String getCheckinStatus() { return checkinStatus; }
    public void setCheckinStatus(String v) { this.checkinStatus = v; this.updatedAt = Instant.now(); }
    public List<TripPhoto> getCheckinExteriorPhotos() { return checkinExteriorPhotos; }
    public void setCheckinExteriorPhotos(List<TripPhoto> v) { this.checkinExteriorPhotos = v; }
    public List<TripPhoto> getCheckinInteriorPhotos() { return checkinInteriorPhotos; }
    public void setCheckinInteriorPhotos(List<TripPhoto> v) { this.checkinInteriorPhotos = v; }
    public List<TripPhoto> getCheckinDashboardPhotos() { return checkinDashboardPhotos; }
    public void setCheckinDashboardPhotos(List<TripPhoto> v) { this.checkinDashboardPhotos = v; }
    public Integer getCheckinMileage() { return checkinMileage; }
    public void setCheckinMileage(Integer v) { this.checkinMileage = v; }
    public String getCheckinFuelLevel() { return checkinFuelLevel; }
    public void setCheckinFuelLevel(String v) { this.checkinFuelLevel = v; }
    public Instant getCheckinCompletedAt() { return checkinCompletedAt; }
    public void setCheckinCompletedAt(Instant v) { this.checkinCompletedAt = v; }
    public List<DamageReport> getDamageReports() { return damageReports; }
    public void setDamageReports(List<DamageReport> v) { this.damageReports = v; }
    public boolean isReturnedEarly() { return returnedEarly; }
    public void setReturnedEarly(boolean v) { this.returnedEarly = v; }
    public Instant getEarlyReturnDate() { return earlyReturnDate; }
    public void setEarlyReturnDate(Instant v) { this.earlyReturnDate = v; }
    public String getCheckoutStatus() { return checkoutStatus; }
    public void setCheckoutStatus(String v) { this.checkoutStatus = v; this.updatedAt = Instant.now(); }
    public List<TripPhoto> getCheckoutPhotos() { return checkoutPhotos; }
    public void setCheckoutPhotos(List<TripPhoto> v) { this.checkoutPhotos = v; }
    public Integer getCheckoutMileage() { return checkoutMileage; }
    public void setCheckoutMileage(Integer v) { this.checkoutMileage = v; }
    public String getCheckoutFuelLevel() { return checkoutFuelLevel; }
    public void setCheckoutFuelLevel(String v) { this.checkoutFuelLevel = v; }
    public Instant getCheckoutCompletedAt() { return checkoutCompletedAt; }
    public void setCheckoutCompletedAt(Instant v) { this.checkoutCompletedAt = v; }
    public boolean isTripCompleted() { return tripCompleted; }
    public void setTripCompleted(boolean v) { this.tripCompleted = v; this.updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}