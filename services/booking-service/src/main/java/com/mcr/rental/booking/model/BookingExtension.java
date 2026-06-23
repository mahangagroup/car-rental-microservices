package com.mcr.rental.booking.model;

import java.time.Instant;

public class BookingExtension {
    private Instant originalEndDate;
    private Instant newEndDate;
    private int     additionalDays;
    private double  extensionCost;   // days * dailyRate
    private double  taxAmount;
    private double  totalCost;       // extensionCost + taxAmount
    private String  addedBy;         // userId of admin who extended
    private Instant createdAt;
    private String  note;
    private String  paymentMethod; // CARD, CASH, DEPOSIT

    public BookingExtension() {}

    public BookingExtension(Instant originalEndDate, Instant newEndDate, int additionalDays,
                             double extensionCost, double taxAmount, double totalCost,
                             String addedBy, String note) {
        this.originalEndDate = originalEndDate;
        this.newEndDate      = newEndDate;
        this.additionalDays  = additionalDays;
        this.extensionCost   = extensionCost;
        this.taxAmount       = taxAmount;
        this.totalCost       = totalCost;
        this.addedBy         = addedBy;
        this.createdAt       = Instant.now();
        this.note            = note;
    }

    public BookingExtension(Instant originalEndDate, Instant newEndDate, int additionalDays,
                             double extensionCost, double taxAmount, double totalCost,
                             String addedBy, String paymentMethod) {
        this(originalEndDate, newEndDate, additionalDays, extensionCost, taxAmount, totalCost, addedBy, (String)null);
        this.paymentMethod = paymentMethod;
    }

    public Instant getOriginalEndDate() { return originalEndDate; }
    public void setOriginalEndDate(Instant originalEndDate) { this.originalEndDate = originalEndDate; }

    public Instant getNewEndDate() { return newEndDate; }
    public void setNewEndDate(Instant newEndDate) { this.newEndDate = newEndDate; }

    public int getAdditionalDays() { return additionalDays; }
    public void setAdditionalDays(int additionalDays) { this.additionalDays = additionalDays; }

    public double getExtensionCost() { return extensionCost; }
    public void setExtensionCost(double extensionCost) { this.extensionCost = extensionCost; }

    public double getTaxAmount() { return taxAmount; }
    public void setTaxAmount(double taxAmount) { this.taxAmount = taxAmount; }

    public double getTotalCost() { return totalCost; }
    public void setTotalCost(double totalCost) { this.totalCost = totalCost; }

    public String getAddedBy() { return addedBy; }
    public void setAddedBy(String addedBy) { this.addedBy = addedBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public String getNote() { return note; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String v) { this.paymentMethod = v; }
    public void setNote(String note) { this.note = note; }
}