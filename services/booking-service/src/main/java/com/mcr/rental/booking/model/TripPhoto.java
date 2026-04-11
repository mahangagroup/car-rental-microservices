package com.mcr.rental.booking.model;

import java.time.Instant;

public class TripPhoto {
    private String  url;
    private String  caption;
    private String  uploadedBy;   // userId
    private String  category;     // EXTERIOR, INTERIOR, DASHBOARD, DAMAGE, RETURN
    private Instant uploadedAt;

    public TripPhoto() {}

    public TripPhoto(String url, String caption, String uploadedBy, String category) {
        this.url        = url;
        this.caption    = caption;
        this.uploadedBy = uploadedBy;
        this.category   = category;
        this.uploadedAt = Instant.now();
    }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }
    public String getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(String uploadedBy) { this.uploadedBy = uploadedBy; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Instant getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(Instant uploadedAt) { this.uploadedAt = uploadedAt; }
}