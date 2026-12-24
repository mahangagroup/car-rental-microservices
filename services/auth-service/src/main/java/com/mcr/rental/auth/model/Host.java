package com.mcr.rental.auth.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "hosts")
public class Host {
    @Id private String id;
    private String  userId;         // links to User account
    private String  businessName;
    private String  contactName;
    private String  email;
    private String  phone;
    private String  state;          // state they operate in
    private String  city;
    private String  address;
    private double  commissionRate  = 20.0; // platform takes 20%
    private String  status          = "PENDING"; // PENDING, APPROVED, SUSPENDED
    private String  stripeAccountId;           // for Stripe Connect payouts
    private boolean active          = false;
    private java.time.Instant createdAt = java.time.Instant.now();
    private String  notes;          // admin notes
    private String  source;         // where the application came from, e.g. flyer (the ?src= on the QR code)

    public String getId()               { return id; }
    public String getUserId()           { return userId; }
    public void   setUserId(String v)   { this.userId = v; }
    public String getBusinessName()     { return businessName; }
    public void   setBusinessName(String v) { this.businessName = v; }
    public String getContactName()      { return contactName; }
    public void   setContactName(String v) { this.contactName = v; }
    public String getEmail()            { return email; }
    public void   setEmail(String v)    { this.email = v; }
    public String getPhone()            { return phone; }
    public void   setPhone(String v)    { this.phone = v; }
    public String getState()            { return state; }
    public void   setState(String v)    { this.state = v; }
    public String getCity()             { return city; }
    public void   setCity(String v)     { this.city = v; }
    public String getAddress()          { return address; }
    public void   setAddress(String v)  { this.address = v; }
    public double getCommissionRate()   { return commissionRate; }
    public void   setCommissionRate(double v) { this.commissionRate = v; }
    public String getStatus()           { return status; }
    public void   setStatus(String v)   { this.status = v; }
    public String getStripeAccountId()  { return stripeAccountId; }
    public void   setStripeAccountId(String v) { this.stripeAccountId = v; }
    public boolean isActive()           { return active; }
    public void   setActive(boolean v)  { this.active = v; }
    public java.time.Instant getCreatedAt() { return createdAt; }
    public String getNotes()            { return notes; }
    public void   setNotes(String v)    { this.notes = v; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
