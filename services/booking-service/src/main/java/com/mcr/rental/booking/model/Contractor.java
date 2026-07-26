package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * Contractor — stores contractor application and profile details.
 * Linked to a User account via userId (role: CONTRACTOR).
 *
 * Status flow:
 *   PENDING_REVIEW → APPROVED / REJECTED
 */
@Document(collection = "contractors")
public class Contractor {

    @Id
    private String id;

    // Linked user account
    private String userId;

    // Personal details
    private String name;
    private String email;
    private String phone;
    private String cashAppHandle;   // e.g. $johnsmith
    private String zelleHandle;     // e.g. 469-555-1234

    // Service details
    private List<String> services;  // WASH, PICKUP, DELIVERY, FULL_TURNOVER
    private List<String> zipCodes;  // service area zip codes
    private boolean hasOwnVehicle;
    private String vehicleDescription; // e.g. "2018 Toyota Camry"

    // DL verification
    private String  dlPhotoUrl;
    private String  dlStatus;       // NONE, PENDING_REVIEW, APPROVED, REJECTED
    private Instant dlUploadedAt;
    private Instant dlApprovedAt;
    private String  dlApprovedBy;
    private String  dlRejectionReason;

    // Application status
    private String  status;         // PENDING_REVIEW, APPROVED, REJECTED
    private Instant appliedAt;
    private Instant approvedAt;
    private String  approvedBy;
    private String  rejectionReason;

    // Notes
    private String  adminNotes;
    private String  backgroundNote; // contractor's own description

    // Timestamps
    private Instant createdAt;
    private Instant updatedAt;

    // ── Getters & Setters ─────────────────────────────────────────────────
    public String getId()                          { return id; }
    public void   setId(String id)                 { this.id = id; }

    public String getUserId()                      { return userId; }
    public void   setUserId(String userId)         { this.userId = userId; }

    public String getName()                        { return name; }
    public void   setName(String name)             { this.name = name; }

    public String getEmail()                       { return email; }
    public void   setEmail(String email)           { this.email = email; }

    public String getPhone()                       { return phone; }
    public void   setPhone(String phone)           { this.phone = phone; }

    public String getCashAppHandle()               { return cashAppHandle; }
    public void   setCashAppHandle(String v)       { this.cashAppHandle = v; }

    public String getZelleHandle()                 { return zelleHandle; }
    public void   setZelleHandle(String v)         { this.zelleHandle = v; }

    public List<String> getServices()             { return services; }
    public void         setServices(List<String> v){ this.services = v; }

    public List<String> getZipCodes()             { return zipCodes; }
    public void         setZipCodes(List<String> v){ this.zipCodes = v; }

    public boolean isHasOwnVehicle()              { return hasOwnVehicle; }
    public void    setHasOwnVehicle(boolean v)    { this.hasOwnVehicle = v; }

    public String getVehicleDescription()          { return vehicleDescription; }
    public void   setVehicleDescription(String v)  { this.vehicleDescription = v; }

    public String getDlPhotoUrl()                  { return dlPhotoUrl; }
    public void   setDlPhotoUrl(String v)          { this.dlPhotoUrl = v; }

    public String getDlStatus()                    { return dlStatus; }
    public void   setDlStatus(String v)            { this.dlStatus = v; }

    public Instant getDlUploadedAt()               { return dlUploadedAt; }
    public void    setDlUploadedAt(Instant v)      { this.dlUploadedAt = v; }

    public Instant getDlApprovedAt()               { return dlApprovedAt; }
    public void    setDlApprovedAt(Instant v)      { this.dlApprovedAt = v; }

    public String getDlApprovedBy()                { return dlApprovedBy; }
    public void   setDlApprovedBy(String v)        { this.dlApprovedBy = v; }

    public String getDlRejectionReason()           { return dlRejectionReason; }
    public void   setDlRejectionReason(String v)   { this.dlRejectionReason = v; }

    public String getStatus()                      { return status; }
    public void   setStatus(String status)         { this.status = status; }

    public Instant getAppliedAt()                  { return appliedAt; }
    public void    setAppliedAt(Instant v)         { this.appliedAt = v; }

    public Instant getApprovedAt()                 { return approvedAt; }
    public void    setApprovedAt(Instant v)        { this.approvedAt = v; }

    public String getApprovedBy()                  { return approvedBy; }
    public void   setApprovedBy(String v)          { this.approvedBy = v; }

    public String getRejectionReason()             { return rejectionReason; }
    public void   setRejectionReason(String v)     { this.rejectionReason = v; }

    public String getAdminNotes()                  { return adminNotes; }
    public void   setAdminNotes(String v)          { this.adminNotes = v; }

    public String getBackgroundNote()              { return backgroundNote; }
    public void   setBackgroundNote(String v)      { this.backgroundNote = v; }

    public Instant getCreatedAt()                  { return createdAt; }
    public void    setCreatedAt(Instant v)         { this.createdAt = v; }

    public Instant getUpdatedAt()                  { return updatedAt; }
    public void    setUpdatedAt(Instant v)         { this.updatedAt = v; }
}
