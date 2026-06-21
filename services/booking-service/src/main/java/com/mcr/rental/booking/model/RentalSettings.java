package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Document(collection = "rental_settings")
public class RentalSettings {

    @Id
    private String id = "global";

    private int    minLeadTimeHours     = 2;
    private String dayCalculationMethod = "ROLLING";
    private int    dropoffBufferHours   = 1;
    private boolean sameDayBookingAllowed  = true;
    private double  defaultHostCommission  = 15.0; // % MCR takes from host bookings

    private List<String> allowedPickupTimes = List.of(
        "07:00","08:00","09:00","10:00","11:00","12:00",
        "13:00","14:00","15:00","16:00","17:00","18:00","19:00","20:00"
    );

    private String whatsappNumber   = "19047186455";
    private String supportEmail     = "support@drivemcr.com";
    private String businessHours    = "Mon-Sat: 8am-8pm, Sun: 10am-6pm";
    private String supportAgentName = "MCR Support Team";

    private String  updatedBy;
    private Instant updatedAt;

    public RentalSettings() {}

    public String getId()                          { return id; }
    public void setId(String v)                    { this.id = v; }
    public int getMinLeadTimeHours()               { return minLeadTimeHours; }
    public void setMinLeadTimeHours(int v)         { this.minLeadTimeHours = v; }
    public String getDayCalculationMethod()        { return dayCalculationMethod; }
    public void setDayCalculationMethod(String v)  { this.dayCalculationMethod = v; }
    public int getDropoffBufferHours()             { return dropoffBufferHours; }
    public void setDropoffBufferHours(int v)       { this.dropoffBufferHours = v; }
    public boolean isSameDayBookingAllowed()       { return sameDayBookingAllowed; }
    public double  getDefaultHostCommission()        { return defaultHostCommission; }
    public void    setDefaultHostCommission(double v){ this.defaultHostCommission = v; }
    public void setSameDayBookingAllowed(boolean v){ this.sameDayBookingAllowed = v; }
    public List<String> getAllowedPickupTimes()    { return allowedPickupTimes; }
    public void setAllowedPickupTimes(List<String> v) { this.allowedPickupTimes = v; }
    public String getWhatsappNumber()              { return whatsappNumber; }
    public void setWhatsappNumber(String v)        { this.whatsappNumber = v; }
    public String getSupportEmail()                { return supportEmail; }
    public void setSupportEmail(String v)          { this.supportEmail = v; }
    public String getBusinessHours()               { return businessHours; }
    public void setBusinessHours(String v)         { this.businessHours = v; }
    public String getSupportAgentName()            { return supportAgentName; }
    public void setSupportAgentName(String v)      { this.supportAgentName = v; }
    public String getUpdatedBy()                   { return updatedBy; }
    public void setUpdatedBy(String v)             { this.updatedBy = v; }
    public Instant getUpdatedAt()                  { return updatedAt; }
    public void setUpdatedAt(Instant v)            { this.updatedAt = v; }
}
