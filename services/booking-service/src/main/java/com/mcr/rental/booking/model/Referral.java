package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "referrals")
public class Referral {

    @Id
    private String id;

    @Indexed(unique = true)
    private String referralCode;     // e.g. "MCR-JOHN-X7K2"

    private String referrerId;       // userId of person who referred
    private String referrerName;     // display name
    private String referrerEmail;    // for notifications

    // Each time someone uses this code
    private List<ReferralUse> uses = new ArrayList<>();

    private int    totalUses    = 0;
    private double totalEarned  = 0.0; // total credit earned by referrer
    private boolean active      = true;
    private Instant createdAt;

    public Referral() { this.createdAt = Instant.now(); }

    // ── Inner class ───────────────────────────────────────────────────────
    public static class ReferralUse {
        private String  bookingId;
        private String  newUserId;
        private String  newUserEmail;
        private double  discountGiven;   // discount new customer got
        private double  creditEarned;    // credit referrer earned
        private String  creditCode;      // promo code sent to referrer
        private Instant usedAt;

        public ReferralUse() { this.usedAt = Instant.now(); }

        public String getBookingId()    { return bookingId; }
        public void setBookingId(String v)    { this.bookingId = v; }
        public String getNewUserId()    { return newUserId; }
        public void setNewUserId(String v)    { this.newUserId = v; }
        public String getNewUserEmail() { return newUserEmail; }
        public void setNewUserEmail(String v) { this.newUserEmail = v; }
        public double getDiscountGiven() { return discountGiven; }
        public void setDiscountGiven(double v) { this.discountGiven = v; }
        public double getCreditEarned() { return creditEarned; }
        public void setCreditEarned(double v)  { this.creditEarned = v; }
        public String getCreditCode()   { return creditCode; }
        public void setCreditCode(String v)   { this.creditCode = v; }
        public Instant getUsedAt()      { return usedAt; }
        public void setUsedAt(Instant v)      { this.usedAt = v; }
    }

    // ── Getters / Setters ─────────────────────────────────────────────────
    public String getId()              { return id; }
    public String getReferralCode()    { return referralCode; }
    public void setReferralCode(String v)   { this.referralCode = v; }
    public String getReferrerId()      { return referrerId; }
    public void setReferrerId(String v)     { this.referrerId = v; }
    public String getReferrerName()    { return referrerName; }
    public void setReferrerName(String v)   { this.referrerName = v; }
    public String getReferrerEmail()   { return referrerEmail; }
    public void setReferrerEmail(String v)  { this.referrerEmail = v; }
    public List<ReferralUse> getUses() { return uses; }
    public void setUses(List<ReferralUse> v){ this.uses = v; }
    public int getTotalUses()          { return totalUses; }
    public void setTotalUses(int v)         { this.totalUses = v; }
    public double getTotalEarned()     { return totalEarned; }
    public void setTotalEarned(double v)    { this.totalEarned = v; }
    public boolean isActive()          { return active; }
    public void setActive(boolean v)        { this.active = v; }
    public Instant getCreatedAt()      { return createdAt; }
    public void setCreatedAt(Instant v)     { this.createdAt = v; }
}
