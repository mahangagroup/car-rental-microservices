package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "bookings")
public class Booking {

    @Id
    private String id;

    private String  userId;
    private String  vehicleId;
    private Instant startDate;
    private Instant endDate;
    private String  pickupTime;      // "HH:mm" e.g. "10:00"
    private String  dropoffTime;     // "HH:mm" e.g. "10:00" (same as pickup for rolling day)
    private String  status; // LICENSE_REVIEW, REQUESTED, CONFIRMED, CANCELLED, REJECTED, COMPLETED

    private double  taxRate    = 8.25;
    private String  rentalType;    // DAILY, WEEKLY, MONTHLY
    private int     rentalDays;
    private double  dailyRate;
    private double  basePrice;
    private double  discountPercent;
    private double  totalPrice;
    private double  taxAmount;
    private double  grandTotal;    // totalPrice + taxAmount + insurance cost

    private double  depositAmount;

    private String  mileageOption; // UNLIMITED, LIMITED
    private Integer milesPerDay;
    private Double  extraMileRate;

    private boolean rideshareBooking;
    private boolean autoExtend         = false;
    private Double  customWeeklyRate     = null; // flat weekly rate override — bypasses dailyRate * days calculation
    // Weekly renewal (auto-invoice each week). 0 = off. Total includes tax.
    private double weeklyRenewTotal = 0;
    private java.time.Instant weeklyRenewNotifiedAt = null;
    private java.time.Instant weeklyRenewCalledAt = null;
    private String weeklyRenewCallSid = null;
    private java.time.Instant weeklyRenewCallPlacedAt = null;
    private boolean weeklyRenewCallLogged = false;
    private boolean weeklyRenewRetryDone = false;
    // Stripe invoices already applied to this booking (prevents double counting)
    private java.util.List<String> appliedInvoiceIds = new java.util.ArrayList<>();
    private String  stripeSubscriptionId = null; // if true, system auto-generates daily extension invoice
    private String  depositPaymentIntentId;
    private String  renterAddress;
    private String  extensionPaymentStatus;
    private Boolean extensionReminder1Sent;
    private java.time.Instant pendingExtSeenAt;   // when the pay-link job first saw this extension waiting
    private Boolean pendingExtLinkSent;
    private Boolean tripEnding4HrSent;
    private Boolean depositReminder1Sent;
    private Boolean depositReminder2Sent;
    private Boolean depositFinalNoticeSent;
    private Boolean tripEnding1HrSent;
    private String  lastNotifiedEndDate; // tracks which endDate notifications were sent for
    private Boolean reviewRequestSent;
    private Boolean overdueNoticeSent;
    private String  renewalFromBookingId;
    private Boolean extensionReminder2Sent; // null, PENDING_PAYMENT, PAID_CARD, PAID_CASH, PAID_DEPOSIT
    private double  extensionAmountDue;
    private String  pendingExtensionEndDate;  // ISO string of proposed new end date
    private double  pendingExtensionCost;
    private double  pendingExtensionTax;
    private double  pendingExtensionTotal;
    private double  extensionAmountCollected = 0.0;
    private String  renterCity;
    private String  renterState;
    private String  renterZip;
    private double  depositCashPaid     = 0.0;
    private double  depositCardPaid     = 0.0;
    private double  rentalCashPaid      = 0.0;
    private double  rentalCardPaid      = 0.0;
    private boolean depositCollected    = false;
    private boolean rentalFeeCollected  = false;
    private String  dlRejectionReason;
    private String  dlRejectedBy;
    private java.time.Instant dlRejectedAt;
    private String  stripeCustomerId;
    private String  stripePaymentMethodId;
    private boolean tripEndingNotificationSent;

    public boolean isTripEndingNotificationSent() { return tripEndingNotificationSent; }
    public void setTripEndingNotificationSent(boolean v) { this.tripEndingNotificationSent = v; }

    private int     riskScore;
    private String  riskBucket;

    private String stripeSessionId;

    private String            insuranceCheckInStatus;
    private InsuranceSelection insurance;

    private List<BookingExtension> extensions = new ArrayList<>();

    public String getPickupTime() { return pickupTime; }
    public void setPickupTime(String v) { this.pickupTime = v; }

    public String getDropoffTime() { return dropoffTime; }
    public void setDropoffTime(String v) { this.dropoffTime = v; }

    // ── Driver License review ─────────────────────────────────────────────
    private String  dlPhotoUrl;      // S3 URL of uploaded DL photo
    private String  dlApprovedBy;    // admin userId who approved
    private Instant dlApprovedAt;    // when DL was approved
    private Instant dlUploadedAt;    // when customer uploaded DL

    public Booking() {}

    // ── Getters / Setters ─────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }

    public Instant getStartDate() { return startDate; }
    public void setStartDate(Instant startDate) { this.startDate = startDate; }

    public Instant getEndDate() { return endDate; }
    public void setEndDate(Instant endDate) { this.endDate = endDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public double getTaxRate() { return taxRate; }
    public void setTaxRate(double taxRate) { this.taxRate = taxRate; }

    public String getRentalType() { return rentalType; }
    public void setRentalType(String rentalType) { this.rentalType = rentalType; }

    public int getRentalDays() { return rentalDays; }
    public void setRentalDays(int rentalDays) { this.rentalDays = rentalDays; }

    public double getDailyRate() { return dailyRate; }
    public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }

    public double getBasePrice() { return basePrice; }
    public void setBasePrice(double basePrice) { this.basePrice = basePrice; }

    public double getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(double discountPercent) { this.discountPercent = discountPercent; }

    public double getTotalPrice() { return totalPrice; }
    public void setTotalPrice(double totalPrice) { this.totalPrice = totalPrice; }

    public double getTaxAmount() { return taxAmount; }
    public void setTaxAmount(double taxAmount) { this.taxAmount = taxAmount; }

    public double getGrandTotal() { return grandTotal; }
    public void setGrandTotal(double grandTotal) { this.grandTotal = grandTotal; }

    public double getDepositAmount() { return depositAmount; }
    public void setDepositAmount(double depositAmount) { this.depositAmount = depositAmount; }

    public String getMileageOption() { return mileageOption; }
    public void setMileageOption(String mileageOption) { this.mileageOption = mileageOption; }

    public Integer getMilesPerDay() { return milesPerDay; }
    public void setMilesPerDay(Integer milesPerDay) { this.milesPerDay = milesPerDay; }

    public Double getExtraMileRate() { return extraMileRate; }
    public void setExtraMileRate(Double extraMileRate) { this.extraMileRate = extraMileRate; }

    public boolean isRideshareBooking() { return rideshareBooking; }
    public String  getDepositPaymentIntentId() { return depositPaymentIntentId; }
    public Boolean getDepositReminder1Sent() { return depositReminder1Sent; }
    public void    setDepositReminder1Sent(Boolean v) { this.depositReminder1Sent = v; }
    public Boolean getDepositReminder2Sent() { return depositReminder2Sent; }
    public void    setDepositReminder2Sent(Boolean v) { this.depositReminder2Sent = v; }
    public Boolean getDepositFinalNoticeSent() { return depositFinalNoticeSent; }
    public void    setDepositFinalNoticeSent(Boolean v) { this.depositFinalNoticeSent = v; }
    public Boolean getTripEnding4HrSent() { return tripEnding4HrSent; }
    public void    setTripEnding4HrSent(Boolean v) { this.tripEnding4HrSent = v; }
    public Boolean getTripEnding1HrSent() { return tripEnding1HrSent; }
    public Boolean getReviewRequestSent() { return reviewRequestSent; }
    public void setReviewRequestSent(Boolean v) { this.reviewRequestSent = v; }
    public Boolean getOverdueNoticeSent()        { return overdueNoticeSent; }
    public void setOverdueNoticeSent(Boolean v)  { this.overdueNoticeSent = v; }
    public String getRenewalFromBookingId()          { return renewalFromBookingId; }
    public void setRenewalFromBookingId(String v)    { this.renewalFromBookingId = v; }
    public void    setTripEnding1HrSent(Boolean v) { this.tripEnding1HrSent = v; }
    public String  getLastNotifiedEndDate() { return lastNotifiedEndDate; }
    public void    setLastNotifiedEndDate(String v) { this.lastNotifiedEndDate = v; }
    public Boolean getExtensionReminder1Sent() { return extensionReminder1Sent; }
    public void    setExtensionReminder1Sent(Boolean v) { this.extensionReminder1Sent = v; }
    public java.time.Instant getPendingExtSeenAt() { return pendingExtSeenAt; }
    public void setPendingExtSeenAt(java.time.Instant v) { this.pendingExtSeenAt = v; }
    public Boolean getPendingExtLinkSent() { return pendingExtLinkSent; }
    public void setPendingExtLinkSent(Boolean v) { this.pendingExtLinkSent = v; }
    public Boolean getExtensionReminder2Sent() { return extensionReminder2Sent; }
    public void    setExtensionReminder2Sent(Boolean v) { this.extensionReminder2Sent = v; }
    public String  getExtensionPaymentStatus() { return extensionPaymentStatus; }
    public void    setExtensionPaymentStatus(String v) { this.extensionPaymentStatus = v; }
    public double  getExtensionAmountDue() { return extensionAmountDue; }
    public void    setExtensionAmountDue(double v) { this.extensionAmountDue = v; }
    public String  getPendingExtensionEndDate() { return pendingExtensionEndDate; }
    public void    setPendingExtensionEndDate(String v) { this.pendingExtensionEndDate = v; }
    public double  getPendingExtensionCost() { return pendingExtensionCost; }
    public void    setPendingExtensionCost(double v) { this.pendingExtensionCost = v; }
    public double  getPendingExtensionTax() { return pendingExtensionTax; }
    public void    setPendingExtensionTax(double v) { this.pendingExtensionTax = v; }
    public double  getPendingExtensionTotal() { return pendingExtensionTotal; }
    public double  getExtensionAmountCollected() { return extensionAmountCollected; }
    public void    setExtensionAmountCollected(double v) { this.extensionAmountCollected = v; }
    public void    setPendingExtensionTotal(double v) { this.pendingExtensionTotal = v; }
    public String  getRenterAddress() { return renterAddress; }
    public void    setRenterAddress(String v) { this.renterAddress = v; }
    public String  getRenterCity() { return renterCity; }
    public void    setRenterCity(String v) { this.renterCity = v; }
    public String  getRenterState() { return renterState; }
    public void    setRenterState(String v) { this.renterState = v; }
    public String  getRenterZip() { return renterZip; }
    public void    setRenterZip(String v) { this.renterZip = v; }
    public double  getDepositCashPaid()    { return depositCashPaid; }
    public void    setDepositCashPaid(double v) { this.depositCashPaid = v; }
    public double  getDepositCardPaid()    { return depositCardPaid; }
    public void    setDepositCardPaid(double v) { this.depositCardPaid = v; }
    public double  getRentalCashPaid()     { return rentalCashPaid; }
    public void    setRentalCashPaid(double v) { this.rentalCashPaid = v; }
    public double  getRentalCardPaid()     { return rentalCardPaid; }
    public void    setRentalCardPaid(double v) { this.rentalCardPaid = v; }
    public boolean isDepositCollected()    { return depositCollected; }
    public void    setDepositCollected(boolean v) { this.depositCollected = v; }
    public boolean isRentalFeeCollected()  { return rentalFeeCollected; }
    public void    setRentalFeeCollected(boolean v) { this.rentalFeeCollected = v; }
    public String  getDlRejectionReason() { return dlRejectionReason; }
    public void    setDlRejectionReason(String v) { this.dlRejectionReason = v; }
    public String  getDlRejectedBy() { return dlRejectedBy; }
    public void    setDlRejectedBy(String v) { this.dlRejectedBy = v; }
    public java.time.Instant getDlRejectedAt() { return dlRejectedAt; }
    public void    setDlRejectedAt(java.time.Instant v) { this.dlRejectedAt = v; }
    public String  getStripeCustomerId() { return stripeCustomerId; }
    public void    setStripeCustomerId(String v) { this.stripeCustomerId = v; }
    public String  getStripePaymentMethodId() { return stripePaymentMethodId; }
    public void    setStripePaymentMethodId(String v) { this.stripePaymentMethodId = v; }
    public void    setDepositPaymentIntentId(String v) { this.depositPaymentIntentId = v; }
    public void setRideshareBooking(boolean rideshareBooking) { this.rideshareBooking = rideshareBooking; }
    public boolean isAutoExtend()              { return autoExtend; }
    public void    setAutoExtend(boolean v)    { this.autoExtend = v; }
    public Double  getCustomWeeklyRate()        { return customWeeklyRate; }
    public void    setCustomWeeklyRate(Double v){ this.customWeeklyRate = v; }
    public double  getWeeklyRenewTotal()                    { return weeklyRenewTotal; }
    public void    setWeeklyRenewTotal(double v)            { this.weeklyRenewTotal = v; }
    public java.time.Instant getWeeklyRenewNotifiedAt()     { return weeklyRenewNotifiedAt; }
    public void    setWeeklyRenewNotifiedAt(java.time.Instant v) { this.weeklyRenewNotifiedAt = v; }
    public java.time.Instant getWeeklyRenewCalledAt()        { return weeklyRenewCalledAt; }
    public void    setWeeklyRenewCalledAt(java.time.Instant v) { this.weeklyRenewCalledAt = v; }
    public String  getWeeklyRenewCallSid()          { return weeklyRenewCallSid; }
    public void    setWeeklyRenewCallSid(String v)  { this.weeklyRenewCallSid = v; }
    public java.time.Instant getWeeklyRenewCallPlacedAt()          { return weeklyRenewCallPlacedAt; }
    public void    setWeeklyRenewCallPlacedAt(java.time.Instant v) { this.weeklyRenewCallPlacedAt = v; }
    public boolean isWeeklyRenewCallLogged()                       { return weeklyRenewCallLogged; }
    public void    setWeeklyRenewCallLogged(boolean v)             { this.weeklyRenewCallLogged = v; }
    public boolean isWeeklyRenewRetryDone()         { return weeklyRenewRetryDone; }
    public void    setWeeklyRenewRetryDone(boolean v){ this.weeklyRenewRetryDone = v; }
    public java.util.List<String> getAppliedInvoiceIds() {
        if (appliedInvoiceIds == null) appliedInvoiceIds = new java.util.ArrayList<>();
        return appliedInvoiceIds;
    }
    public void    setAppliedInvoiceIds(java.util.List<String> v) { this.appliedInvoiceIds = v; }
    public String  getStripeSubscriptionId()   { return stripeSubscriptionId; }
    public void    setStripeSubscriptionId(String v) { this.stripeSubscriptionId = v; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public String getRiskBucket() { return riskBucket; }
    public void setRiskBucket(String riskBucket) { this.riskBucket = riskBucket; }

    public String getStripeSessionId() { return stripeSessionId; }
    public void setStripeSessionId(String stripeSessionId) { this.stripeSessionId = stripeSessionId; }

    public String getInsuranceCheckInStatus() { return insuranceCheckInStatus; }
    public void setInsuranceCheckInStatus(String insuranceCheckInStatus) {
        this.insuranceCheckInStatus = insuranceCheckInStatus;
    }

    public InsuranceSelection getInsurance() { return insurance; }
    public void setInsurance(InsuranceSelection insurance) {
        this.insurance = insurance;
        // Sync check-in status from the insurance selection
        if (insurance != null && insurance.getCheckInStatus() != null) {
            this.insuranceCheckInStatus = insurance.getCheckInStatus();
        }
    }

    public List<BookingExtension> getExtensions() { return extensions; }
    public void setExtensions(List<BookingExtension> extensions) { this.extensions = extensions; }

    // ── DL getters/setters ────────────────────────────────────────────────

    public String getDlPhotoUrl() { return dlPhotoUrl; }
    public void setDlPhotoUrl(String v) { this.dlPhotoUrl = v; }

    public String getDlApprovedBy() { return dlApprovedBy; }
    public void setDlApprovedBy(String v) { this.dlApprovedBy = v; }

    public Instant getDlApprovedAt() { return dlApprovedAt; }
    public void setDlApprovedAt(Instant v) { this.dlApprovedAt = v; }

    public Instant getDlUploadedAt() { return dlUploadedAt; }
    public void setDlUploadedAt(Instant v) { this.dlUploadedAt = v; }
}
