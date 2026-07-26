package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "contractor_tasks")
public class ContractorTask {

    @Id
    private String id;

    private String contractorId;
    private String contractorName;
    private String bookingId;
    private String vehicleName;
    private String platform;
    private String platformRef;
    private String taskType;
    private String pickupAddress;
    private String deliveryAddress;
    private double payAmount;
    private String notes;
    private String status;
    private String paymentStatus;
    private String paymentMethod;
    private String completionPhotoUrl;
    private String completionNotes;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private Instant paidAt;
    private Instant updatedAt;
    private String  createdBy;

    public String getId()                          { return id; }
    public void   setId(String id)                 { this.id = id; }
    public String getContractorId()                { return contractorId; }
    public void   setContractorId(String v)        { this.contractorId = v; }
    public String getContractorName()              { return contractorName; }
    public void   setContractorName(String v)      { this.contractorName = v; }
    public String getBookingId()                   { return bookingId; }
    public void   setBookingId(String v)           { this.bookingId = v; }
    public String getVehicleName()                 { return vehicleName; }
    public void   setVehicleName(String v)         { this.vehicleName = v; }
    public String getPlatform()                    { return platform; }
    public void   setPlatform(String v)            { this.platform = v; }
    public String getPlatformRef()                 { return platformRef; }
    public void   setPlatformRef(String v)         { this.platformRef = v; }
    public String getTaskType()                    { return taskType; }
    public void   setTaskType(String v)            { this.taskType = v; }
    public String getPickupAddress()               { return pickupAddress; }
    public void   setPickupAddress(String v)       { this.pickupAddress = v; }
    public String getDeliveryAddress()             { return deliveryAddress; }
    public void   setDeliveryAddress(String v)     { this.deliveryAddress = v; }
    public double getPayAmount()                   { return payAmount; }
    public void   setPayAmount(double v)           { this.payAmount = v; }
    public String getNotes()                       { return notes; }
    public void   setNotes(String v)               { this.notes = v; }
    public String getStatus()                      { return status; }
    public void   setStatus(String v)              { this.status = v; }
    public String getPaymentStatus()               { return paymentStatus; }
    public void   setPaymentStatus(String v)       { this.paymentStatus = v; }
    public String getPaymentMethod()               { return paymentMethod; }
    public void   setPaymentMethod(String v)       { this.paymentMethod = v; }
    public String getCompletionPhotoUrl()          { return completionPhotoUrl; }
    public void   setCompletionPhotoUrl(String v)  { this.completionPhotoUrl = v; }
    public String getCompletionNotes()             { return completionNotes; }
    public void   setCompletionNotes(String v)     { this.completionNotes = v; }
    public Instant getCreatedAt()                  { return createdAt; }
    public void    setCreatedAt(Instant v)         { this.createdAt = v; }
    public Instant getStartedAt()                  { return startedAt; }
    public void    setStartedAt(Instant v)         { this.startedAt = v; }
    public Instant getCompletedAt()                { return completedAt; }
    public void    setCompletedAt(Instant v)       { this.completedAt = v; }
    public Instant getPaidAt()                     { return paidAt; }
    public void    setPaidAt(Instant v)            { this.paidAt = v; }
    public Instant getUpdatedAt()                  { return updatedAt; }
    public void    setUpdatedAt(Instant v)         { this.updatedAt = v; }
    public String getCreatedBy()                   { return createdBy; }
    public void   setCreatedBy(String v)           { this.createdBy = v; }
}
