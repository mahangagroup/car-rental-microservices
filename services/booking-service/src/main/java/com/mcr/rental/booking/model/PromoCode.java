package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;

@Document(collection = "promo_codes")
public class PromoCode {

    @Id
    private String id;

    @Indexed(unique = true)
    private String code;

    private String  description;
    private String  discountType;   // PERCENT or FIXED
    private double  discountValue;  // e.g. 10 = 10% or $10 off
    private double  fixedTotal;     // if set, overrides total to this amount
    private boolean active;
    private int     maxUses;        // 0 = unlimited
    private int     usedCount;
    private Instant expiresAt;      // null = never expires
    private Instant createdAt;
    private String  createdBy;
    private String  notes;

    public PromoCode() {
        this.active    = true;
        this.usedCount = 0;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code.toUpperCase().trim(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDiscountType() { return discountType; }
    public void setDiscountType(String discountType) { this.discountType = discountType; }
    public double getDiscountValue() { return discountValue; }
    public void setDiscountValue(double discountValue) { this.discountValue = discountValue; }
    public double getFixedTotal() { return fixedTotal; }
    public void setFixedTotal(double fixedTotal) { this.fixedTotal = fixedTotal; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getMaxUses() { return maxUses; }
    public void setMaxUses(int maxUses) { this.maxUses = maxUses; }
    public int getUsedCount() { return usedCount; }
    public void setUsedCount(int usedCount) { this.usedCount = usedCount; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
