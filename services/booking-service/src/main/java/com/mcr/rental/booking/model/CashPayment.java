package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

/**
 * CashPayment — tracks a cash payment submitted by a guest.
 *
 * Flow:
 *   1. Guest submits cash amount → status = PENDING
 *   2. Admin/Financial Delegate confirms cash received → status = APPROVED
 *   3. If rejected (wrong amount, never received) → status = REJECTED
 *
 * A booking can have multiple cash payments (e.g. deposit in cash, balance in cash).
 */
@Document(collection = "cash_payments")
public class CashPayment {

    @Id
    private String id;

    private String  bookingId;
    private String  userId;         // guest who submitted

    private double  amount;         // amount guest claims to have paid
    private String  currency;       // USD

    private String  purpose;        // DEPOSIT, BALANCE, PARTIAL, EXTENSION
    private String  notes;          // guest notes e.g. "paid at pickup"

    private String  status;         // PENDING, APPROVED, REJECTED

    // Admin approval
    private String  approvedBy;     // admin/delegate userId
    private String  approvedByName; // admin name for display
    private Instant approvedAt;
    private String  approvalNotes;  // admin notes e.g. "received $100 at pickup"

    // Rejection
    private String  rejectedBy;
    private Instant rejectedAt;
    private String  rejectionReason;

    private Instant createdAt;
    private Instant updatedAt;

    public CashPayment() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.status    = "PENDING";
        this.currency  = "USD";
    }

    public String getId()                               { return id; }
    public String getBookingId()                        { return bookingId; }
    public void   setBookingId(String v)                { this.bookingId = v; }
    public String getUserId()                           { return userId; }
    public void   setUserId(String v)                   { this.userId = v; }
    public double getAmount()                           { return amount; }
    public void   setAmount(double v)                   { this.amount = v; }
    public String getCurrency()                         { return currency; }
    public void   setCurrency(String v)                 { this.currency = v; }
    public String getPurpose()                          { return purpose; }
    public void   setPurpose(String v)                  { this.purpose = v; }
    public String getNotes()                            { return notes; }
    public void   setNotes(String v)                    { this.notes = v; }
    public String getStatus()                           { return status; }
    public void   setStatus(String v)                   { this.status = v; }
    public String getApprovedBy()                       { return approvedBy; }
    public void   setApprovedBy(String v)               { this.approvedBy = v; }
    public String getApprovedByName()                   { return approvedByName; }
    public void   setApprovedByName(String v)           { this.approvedByName = v; }
    public Instant getApprovedAt()                      { return approvedAt; }
    public void   setApprovedAt(Instant v)              { this.approvedAt = v; }
    public String getApprovalNotes()                    { return approvalNotes; }
    public void   setApprovalNotes(String v)            { this.approvalNotes = v; }
    public String getRejectedBy()                       { return rejectedBy; }
    public void   setRejectedBy(String v)               { this.rejectedBy = v; }
    public Instant getRejectedAt()                      { return rejectedAt; }
    public void   setRejectedAt(Instant v)              { this.rejectedAt = v; }
    public String getRejectionReason()                  { return rejectionReason; }
    public void   setRejectionReason(String v)          { this.rejectionReason = v; }
    public Instant getCreatedAt()                       { return createdAt; }
    public Instant getUpdatedAt()                       { return updatedAt; }
    public void   setUpdatedAt(Instant v)               { this.updatedAt = v; }
}
