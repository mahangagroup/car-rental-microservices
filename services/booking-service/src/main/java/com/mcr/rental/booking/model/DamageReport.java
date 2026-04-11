package com.mcr.rental.booking.model;

import java.time.Instant;
import java.util.List;

public class DamageReport {
    private String       id;
    private String       description;
    private List<String> photoUrls;
    private String       reportedBy;
    private Instant      reportedAt;
    private String       status;    // REPORTED, REVIEWED, RESOLVED

    public DamageReport() {
        this.id         = java.util.UUID.randomUUID().toString();
        this.reportedAt = Instant.now();
        this.status     = "REPORTED";
    }

    public String getId() { return id; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public List<String> getPhotoUrls() { return photoUrls; }
    public void setPhotoUrls(List<String> v) { this.photoUrls = v; }
    public String getReportedBy() { return reportedBy; }
    public void setReportedBy(String v) { this.reportedBy = v; }
    public Instant getReportedAt() { return reportedAt; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
}