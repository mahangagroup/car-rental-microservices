package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document(collection = "additional_charges")
public class AdditionalCharge {

    @Id
    private String id;

    private String bookingId;
    private String vehicleId;
    private String userId;
    private String chargeType;   // TOLL, EXTRA_MILEAGE, SMOKING, CLEANING, DAMAGE, LATE_RETURN, OTHER
    private String description;
    private double amount;
    private String status;       // PENDING, PAID, AUTO_CHARGED, FAILED
    private String paymentLinkUrl;
    private String paymentLinkId;
    private String paymentIntentId;
    private String createdBy;
    private Instant createdAt;
    private Instant paidAt;
    private String notes;

    public AdditionalCharge() {}

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public void setBookingId(String v) { this.bookingId = v; }
    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String v) { this.vehicleId = v; }
    public String getUserId() { return userId; }
    public void setUserId(String v) { this.userId = v; }
    public String getChargeType() { return chargeType; }
    public void setChargeType(String v) { this.chargeType = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public double getAmount() { return amount; }
    public void setAmount(double v) { this.amount = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getPaymentLinkUrl() { return paymentLinkUrl; }
    public void setPaymentLinkUrl(String v) { this.paymentLinkUrl = v; }
    public String getPaymentLinkId() { return paymentLinkId; }
    public void setPaymentLinkId(String v) { this.paymentLinkId = v; }
    public String getPaymentIntentId() { return paymentIntentId; }
    public void setPaymentIntentId(String v) { this.paymentIntentId = v; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String v) { this.createdBy = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { this.createdAt = v; }
    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant v) { this.paidAt = v; }
    public String getNotes() { return notes; }
    public void setNotes(String v) { this.notes = v; }
}
