package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.List;

/**
 * RentalContract — tracks the full lifecycle of a rental contract.
 *
 * Flow:
 *   1. Admin generates contract → status = PENDING_SIGNATURE
 *   2. Customer receives email with signing link
 *   3. Customer signs → status = SIGNED
 *   4. Signed contract PDF uploaded to S3
 *   5. Both parties emailed the signed contract
 */
@Document(collection = "rental_contracts")
public class RentalContract {

    @Id
    private String id;

    private String bookingId;
    private String userId;         // renter
    private String vehicleId;
    private String vehicleName;

    // Contract details
    private String renterName;
    private String renterEmail;
    private String renterPhone;
    private java.util.List<com.mcr.rental.booking.model.BookingExtension> extensions;
    private String renterAddress;
    private String renterLicenseNumber;
    private String renterLicenseState;

    // Rental terms
    private String  startDate;     // ISO string
    private String  endDate;
    private String  pickupTime;
    private String  dropoffTime;
    private double  dailyRate;
    private double  totalAmount;
    private double  depositAmount;
    private String  mileageOption;
    private Integer milesPerDay;
    private double  extraMileRate;
    private boolean rideshareAllowed;
    private String  specialTerms;

    // Payment summary
    private double  cashPaid;
    private double  cardPaid;
    private double  balanceDue;
    private List<String> paymentNotes;

    // Signing
    private String  signingToken;  // UUID used in signing URL
    private String  status;        // DRAFT, PENDING_SIGNATURE, SIGNED, CANCELLED
    private String  signerIp;
    private String  signerUserAgent;
    private String  signatureData; // base64 drawn signature
    private String  signedName;    // typed name
    private Instant signedAt;

    // Documents
    private String  contractPdfUrl;    // unsigned PDF in S3
    private String  signedPdfUrl;      // signed PDF in S3

    // Admin
    private String  generatedBy;       // admin userId
    private Instant generatedAt;
    private Instant sentAt;
    private Instant updatedAt;

    // Pre-trip photos
    private List<String> preTripPhotoUrls;
    private String       preTripNotes;
    private Instant      preTripCompletedAt;

    // ID verification
    private String  stripeVerificationSessionId;
    private String  stripeVerificationStatus;  // verified, requires_input, processing
    private Instant stripeVerifiedAt;

    public RentalContract() {
        this.status      = "DRAFT";
        this.generatedAt = Instant.now();
        this.updatedAt   = Instant.now();
    }

    // ── Getters/Setters ───────────────────────────────────────────────────────
    public String getId()                                   { return id; }
    public String getBookingId()                            { return bookingId; }
    public void   setBookingId(String v)                    { this.bookingId = v; }
    public String getUserId()                               { return userId; }
    public void   setUserId(String v)                       { this.userId = v; }
    public String getVehicleId()                            { return vehicleId; }
    public void   setVehicleId(String v)                    { this.vehicleId = v; }
    public String getVehicleName()                          { return vehicleName; }
    public void   setVehicleName(String v)                  { this.vehicleName = v; }
    public String getRenterName()                           { return renterName; }
    public void   setRenterName(String v)                   { this.renterName = v; }
    public String getRenterEmail()                          { return renterEmail; }
    public void   setRenterEmail(String v)                  { this.renterEmail = v; }
    public String getRenterAddress() { return renterAddress; }
    public void setRenterAddress(String v) { this.renterAddress = v; }
    public java.util.List<com.mcr.rental.booking.model.BookingExtension> getExtensions() { return extensions; }
    public void setExtensions(java.util.List<com.mcr.rental.booking.model.BookingExtension> v) { this.extensions = v; }
    public String getRenterPhone()                          { return renterPhone; }
    public void   setRenterPhone(String v)                  { this.renterPhone = v; }
    public String getRenterLicenseNumber()                  { return renterLicenseNumber; }
    public void   setRenterLicenseNumber(String v)          { this.renterLicenseNumber = v; }
    public String getRenterLicenseState()                   { return renterLicenseState; }
    public void   setRenterLicenseState(String v)           { this.renterLicenseState = v; }
    public String getStartDate()                            { return startDate; }
    public void   setStartDate(String v)                    { this.startDate = v; }
    public String getEndDate()                              { return endDate; }
    public void   setEndDate(String v)                      { this.endDate = v; }
    public String getPickupTime()                           { return pickupTime; }
    public void   setPickupTime(String v)                   { this.pickupTime = v; }
    public String getDropoffTime()                          { return dropoffTime; }
    public void   setDropoffTime(String v)                  { this.dropoffTime = v; }
    public double getDailyRate()                            { return dailyRate; }
    public void   setDailyRate(double v)                    { this.dailyRate = v; }
    public double getTotalAmount()                          { return totalAmount; }
    public void   setTotalAmount(double v)                  { this.totalAmount = v; }
    public double getDepositAmount()                        { return depositAmount; }
    public void   setDepositAmount(double v)                { this.depositAmount = v; }
    public String getMileageOption()                        { return mileageOption; }
    public void   setMileageOption(String v)                { this.mileageOption = v; }
    public Integer getMilesPerDay()                         { return milesPerDay; }
    public void   setMilesPerDay(Integer v)                 { this.milesPerDay = v; }
    public double getExtraMileRate()                        { return extraMileRate; }
    public void   setExtraMileRate(double v)                { this.extraMileRate = v; }
    public boolean isRideshareAllowed()                     { return rideshareAllowed; }
    public void   setRideshareAllowed(boolean v)            { this.rideshareAllowed = v; }
    public String getSpecialTerms()                         { return specialTerms; }
    public void   setSpecialTerms(String v)                 { this.specialTerms = v; }
    public double getCashPaid()                             { return cashPaid; }
    public void   setCashPaid(double v)                     { this.cashPaid = v; }
    public double getCardPaid()                             { return cardPaid; }
    public void   setCardPaid(double v)                     { this.cardPaid = v; }
    public double getBalanceDue()                           { return balanceDue; }
    public void   setBalanceDue(double v)                   { this.balanceDue = v; }
    public List<String> getPaymentNotes()                   { return paymentNotes; }
    public void   setPaymentNotes(List<String> v)           { this.paymentNotes = v; }
    public String getSigningToken()                         { return signingToken; }
    public void   setSigningToken(String v)                 { this.signingToken = v; }
    public String getStatus()                               { return status; }
    public void   setStatus(String v)                       { this.status = v; }
    public String getSignerIp()                             { return signerIp; }
    public void   setSignerIp(String v)                     { this.signerIp = v; }
    public String getSignerUserAgent()                      { return signerUserAgent; }
    public void   setSignerUserAgent(String v)              { this.signerUserAgent = v; }
    public String getSignatureData()                        { return signatureData; }
    public void   setSignatureData(String v)                { this.signatureData = v; }
    public String getSignedName()                           { return signedName; }
    public void   setSignedName(String v)                   { this.signedName = v; }
    public Instant getSignedAt()                            { return signedAt; }
    public void   setSignedAt(Instant v)                    { this.signedAt = v; }
    public String getContractPdfUrl()                       { return contractPdfUrl; }
    public void   setContractPdfUrl(String v)               { this.contractPdfUrl = v; }
    public String getSignedPdfUrl()                         { return signedPdfUrl; }
    public void   setSignedPdfUrl(String v)                 { this.signedPdfUrl = v; }
    public String getGeneratedBy()                          { return generatedBy; }
    public void   setGeneratedBy(String v)                  { this.generatedBy = v; }
    public Instant getGeneratedAt()                         { return generatedAt; }
    public Instant getSentAt()                              { return sentAt; }
    public void   setSentAt(Instant v)                      { this.sentAt = v; }
    public Instant getUpdatedAt()                           { return updatedAt; }
    public void   setUpdatedAt(Instant v)                   { this.updatedAt = v; }
    public List<String> getPreTripPhotoUrls()               { return preTripPhotoUrls; }
    public void   setPreTripPhotoUrls(List<String> v)       { this.preTripPhotoUrls = v; }
    public String getPreTripNotes()                         { return preTripNotes; }
    public void   setPreTripNotes(String v)                 { this.preTripNotes = v; }
    public Instant getPreTripCompletedAt()                  { return preTripCompletedAt; }
    public void   setPreTripCompletedAt(Instant v)          { this.preTripCompletedAt = v; }
    public String getStripeVerificationSessionId()          { return stripeVerificationSessionId; }
    public void   setStripeVerificationSessionId(String v)  { this.stripeVerificationSessionId = v; }
    public String getStripeVerificationStatus()             { return stripeVerificationStatus; }
    public void   setStripeVerificationStatus(String v)     { this.stripeVerificationStatus = v; }
    public Instant getStripeVerifiedAt()                    { return stripeVerifiedAt; }
    public void   setStripeVerifiedAt(Instant v)            { this.stripeVerifiedAt = v; }
}
