package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * Global rental settings — stored as a single document in MongoDB.
 * Admin can configure:
 *   - Minimum lead time before pickup (hours)
 *   - Allowed pickup time slots
 *   - Day calculation method
 */
@Document(collection = "rental_settings")
public class RentalSettings {

    @Id
    private String id = "global"; // always one document

    // ── Booking Window ────────────────────────────────────────────────────
    // Minimum hours before pickup that a booking can be made
    // e.g. 2 = customer must book at least 2 hours before pickup time
    private int minLeadTimeHours = 2;

    // ── Pickup Time Slots ─────────────────────────────────────────────────
    // List of allowed pickup times in "HH:mm" format (24hr)
    // e.g. ["08:00","09:00","10:00","11:00","12:00","13:00","14:00","15:00","16:00","17:00","18:00"]
    private List<String> allowedPickupTimes = List.of(
        "07:00","08:00","09:00","10:00","11:00","12:00",
        "13:00","14:00","15:00","16:00","17:00","18:00","19:00","20:00"
    );

    // ── Day Calculation ───────────────────────────────────────────────────
    // How a "day" is counted:
    //   CALENDAR  = midnight to midnight (default legacy)
    //   ROLLING   = 24hr from pickup time (e.g. 10am pickup = 10am next day)
    private String dayCalculationMethod = "ROLLING";

    // ── Dropoff Buffer ────────────────────────────────────────────────────
    // Grace period after dropoff before vehicle is available for next booking (hours)
    // e.g. 1 = 1 hour buffer for cleaning/inspection between bookings
    private int dropoffBufferHours = 1;

    // ── Contact Info ─────────────────────────────────────────────────────
    private String whatsappNumber   = "19047186455";
    private String supportEmail     = "support@drivemcr.com";
    private String businessHours    = "Mon-Sat: 8am-8pm, Sun: 10am-6pm";
    private String supportAgentName = "MCR Support Team";

    // ── Contact Info ─────────────────────────────────────────────────────
    private String whatsappNumber   = "19047186455";
    private String supportEmail     = "support@drivemcr.com";
    private String businessHours    = "Mon-Sat: 8am-8pm, Sun: 10am-6pm";
    private String supportAgentName = "MCR Support Team";

    // ── Contact Info ─────────────────────────────────────────────────────
    private String whatsappNumber   = "19047186455";
    private String supportEmail     = "support@drivemcr.com";
    private String businessHours    = "Mon-Sat: 8am-8pm, Sun: 10am-6pm";
    private String supportAgentName = "MCR Support Team";

    // ── Same Day Booking ──────────────────────────────────────────────────
    // Whether same-day bookings are allowed at all
    private boolean sameDayBookingAllowed = true;

    // ── Metadata ──────────────────────────────────────────────────────────
    public String getWhatsappNumber()   { return whatsappNumber; }
    public void setWhatsappNumber(String v)   { this.whatsappNumber = v; }
    public String getSupportEmail()     { return supportEmail; }
    public void setSupportEmail(String v)     { this.supportEmail = v; }
    public String getBusinessHours()    { return businessHours; }
    public void setBusinessHours(String v)    { this.businessHours = v; }
    public String getSupportAgentName() { return supportAgentName; }
    public void setSupportAgentName(String v) { this.supportAgentName = v; }

    public String getWhatsappNumber()   { return whatsappNumber; }
    public void setWhatsappNumber(String v)   { this.whatsappNumber = v; }
    public String getSupportEmail()     { return supportEmail; }
    public void setSupportEmail(String v)     { this.supportEmail = v; }
    public String getBusinessHours()    { return businessHours; }
    public void setBusinessHours(String v)    { this.businessHours = v; }
    public String getSupportAgentName() { return supportAgentName; }
    public void setSupportAgentName(String v) { this.supportAgentName = v; }

    public String getWhatsappNumber()   { return whatsappNumber; }
    public void setWhatsappNumber(String v)   { this.whatsappNumber = v; }
    public String getSupportEmail()     { return supportEmail; }
    public void setSupportEmail(String v)     { this.supportEmail = v; }
    public String getBusinessHours()    { return businessHours; }
    public void setBusinessHours(String v)    { this.businessHours = v; }
    public String getSupportAgentName() { return supportAgentName; }
    public void setSupportAgentName(String v) { this.supportAgentName = v; }

    private String  updatedBy;
    private Instant updatedAt;

    public RentalSettings() {}

    // ── Getters / Setters ─────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public int getMinLeadTimeHours() { return minLeadTimeHours; }
    public void setMinLeadTimeHours(int v) { this.minLeadTimeHours = v; }

    public List<String> getAllowedPickupTimes() { return allowedPickupTimes; }
    public void setAllowedPickupTimes(List<String> v) { this.allowedPickupTimes = v; }

    public String getDayCalculationMethod() { return dayCalculationMethod; }
    public void setDayCalculationMethod(String v) { this.dayCalculationMethod = v; }

    public int getDropoffBufferHours() { return dropoffBufferHours; }
    public void setDropoffBufferHours(int v) { this.dropoffBufferHours = v; }

    public boolean isSameDayBookingAllowed() { return sameDayBookingAllowed; }
    public void setSameDayBookingAllowed(boolean v) { this.sameDayBookingAllowed = v; }

    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String v) { this.updatedBy = v; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant v) { this.updatedAt = v; }
}
