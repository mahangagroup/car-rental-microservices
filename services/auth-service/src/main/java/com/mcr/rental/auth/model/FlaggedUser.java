package com.mcr.rental.auth.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;
import java.util.List;

/**
 * Flagged/blocked user registry.
 * Stores full incident reports for users flagged due to reports,
 * incidents, fraud, damage, or other risk factors.
 *
 * A flagged record can exist even for non-registered users
 * (e.g. someone reported before they signed up).
 * When a new user registers, their phone/email/DL is checked
 * against this registry.
 */
@Document(collection = "flagged_users")
public class FlaggedUser {

    @Id
    private String id;

    // ── Identity ──────────────────────────────────────────────────────────
    private String userId;          // MCR user ID (if registered)
    @Indexed
    private String email;
    @Indexed
    private String phone;
    private String name;
    private String dlNumber;        // DL number for cross-checking

    // ── Flag details ──────────────────────────────────────────────────────
    private String  flagType;       // FRAUD, DAMAGE, THEFT, VIOLENCE, NO_SHOW,
                                    // DUI, TRAFFIC_VIOLATION, BANNED, REPORTED, OTHER
    private String  severity;       // LOW, MEDIUM, HIGH, CRITICAL
    private String  reason;         // short reason (shown in admin)
    private String  notes;          // full incident notes (internal)
    private boolean bookingBlocked; // true = cannot book at all
    private boolean requiresReview; // true = can attempt but admin must approve

    // ── Incident report ───────────────────────────────────────────────────
    private Instant incidentDate;
    private String  incidentLocation;  // e.g. vehicle / address
    private String  vehicleId;         // which vehicle was involved
    private String  vehicleDescription;
    private String  policeReportNumber;
    private String  evidenceUrl;       // S3 link to photo/doc evidence
    private List<String> additionalEvidenceUrls;
    private double  damageAmount;      // $ damage if applicable

    // ── Reporting ─────────────────────────────────────────────────────────
    private String  reportedBy;        // admin userId who created flag
    private String  reportedByName;
    private Instant reportedAt;
    private String  source;            // INTERNAL, CUSTOMER_REPORT, POLICE, TURO

    // ── Resolution ────────────────────────────────────────────────────────
    private String  status;            // ACTIVE, RESOLVED, UNDER_REVIEW, APPEALED
    private String  resolutionNotes;
    private Instant resolvedAt;
    private String  resolvedBy;

    private Instant createdAt;
    private Instant updatedAt;

    public FlaggedUser() {
        this.createdAt     = Instant.now();
        this.updatedAt     = Instant.now();
        this.status        = "ACTIVE";
        this.reportedAt    = Instant.now();
        this.bookingBlocked= true;
    }

    // ── Getters / Setters ─────────────────────────────────────────────────
    public String getId()                             { return id; }
    public String getUserId()                         { return userId; }
    public void setUserId(String v)                   { this.userId = v; }
    public String getEmail()                          { return email; }
    public void setEmail(String v)                    { this.email = v; }
    public String getPhone()                          { return phone; }
    public void setPhone(String v)                    { this.phone = v; }
    public String getName()                           { return name; }
    public void setName(String v)                     { this.name = v; }
    public String getDlNumber()                       { return dlNumber; }
    public void setDlNumber(String v)                 { this.dlNumber = v; }
    public String getFlagType()                       { return flagType; }
    public void setFlagType(String v)                 { this.flagType = v; }
    public String getSeverity()                       { return severity; }
    public void setSeverity(String v)                 { this.severity = v; }
    public String getReason()                         { return reason; }
    public void setReason(String v)                   { this.reason = v; }
    public String getNotes()                          { return notes; }
    public void setNotes(String v)                    { this.notes = v; }
    public boolean isBookingBlocked()                 { return bookingBlocked; }
    public void setBookingBlocked(boolean v)          { this.bookingBlocked = v; }
    public boolean isRequiresReview()                 { return requiresReview; }
    public void setRequiresReview(boolean v)          { this.requiresReview = v; }
    public Instant getIncidentDate()                  { return incidentDate; }
    public void setIncidentDate(Instant v)            { this.incidentDate = v; }
    public String getIncidentLocation()               { return incidentLocation; }
    public void setIncidentLocation(String v)         { this.incidentLocation = v; }
    public String getVehicleId()                      { return vehicleId; }
    public void setVehicleId(String v)                { this.vehicleId = v; }
    public String getVehicleDescription()             { return vehicleDescription; }
    public void setVehicleDescription(String v)       { this.vehicleDescription = v; }
    public String getPoliceReportNumber()             { return policeReportNumber; }
    public void setPoliceReportNumber(String v)       { this.policeReportNumber = v; }
    public String getEvidenceUrl()                    { return evidenceUrl; }
    public void setEvidenceUrl(String v)              { this.evidenceUrl = v; }
    public List<String> getAdditionalEvidenceUrls()   { return additionalEvidenceUrls; }
    public void setAdditionalEvidenceUrls(List<String> v) { this.additionalEvidenceUrls = v; }
    public double getDamageAmount()                   { return damageAmount; }
    public void setDamageAmount(double v)             { this.damageAmount = v; }
    public String getReportedBy()                     { return reportedBy; }
    public void setReportedBy(String v)               { this.reportedBy = v; }
    public String getReportedByName()                 { return reportedByName; }
    public void setReportedByName(String v)           { this.reportedByName = v; }
    public Instant getReportedAt()                    { return reportedAt; }
    public void setReportedAt(Instant v)              { this.reportedAt = v; }
    public String getSource()                         { return source; }
    public void setSource(String v)                   { this.source = v; }
    public String getStatus()                         { return status; }
    public void setStatus(String v)                   { this.status = v; }
    public String getResolutionNotes()                { return resolutionNotes; }
    public void setResolutionNotes(String v)          { this.resolutionNotes = v; }
    public Instant getResolvedAt()                    { return resolvedAt; }
    public void setResolvedAt(Instant v)              { this.resolvedAt = v; }
    public String getResolvedBy()                     { return resolvedBy; }
    public void setResolvedBy(String v)               { this.resolvedBy = v; }
    public Instant getCreatedAt()                     { return createdAt; }
    public Instant getUpdatedAt()                     { return updatedAt; }
    public void setUpdatedAt(Instant v)               { this.updatedAt = v; }
}
