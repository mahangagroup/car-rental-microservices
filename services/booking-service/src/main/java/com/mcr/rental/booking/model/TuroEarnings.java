package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Document(collection = "turo_earnings")
public class TuroEarnings {

    @Id
    private String id;

    private String uploadedBy;      // admin userId
    private Instant uploadedAt;
    private String  fileName;
    private int     tripCount;
    private double  totalEarnings;
    private List<TuroTrip> trips;
    private Map<String, Object> vehicleCosts;

    public TuroEarnings() {}

    public static class TuroTrip {
        private String reservationId;
        private String vehicleName;
        private String tripStart;
        private String tripEnd;
        private String status;
        private double totalEarnings;
        private int    tripDays;

        public String getReservationId() { return reservationId; }
        public void setReservationId(String v) { this.reservationId = v; }
        public String getVehicleName() { return vehicleName; }
        public void setVehicleName(String v) { this.vehicleName = v; }
        public String getTripStart() { return tripStart; }
        public void setTripStart(String v) { this.tripStart = v; }
        public String getTripEnd() { return tripEnd; }
        public void setTripEnd(String v) { this.tripEnd = v; }
        public String getStatus() { return status; }
        public void setStatus(String v) { this.status = v; }
        public double getTotalEarnings() { return totalEarnings; }
        public void setTotalEarnings(double v) { this.totalEarnings = v; }
        public int getTripDays() { return tripDays; }
        public void setTripDays(int v) { this.tripDays = v; }
    }

    public String getId() { return id; }
    public String getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(String v) { this.uploadedBy = v; }
    public Instant getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(Instant v) { this.uploadedAt = v; }
    public String getFileName() { return fileName; }
    public void setFileName(String v) { this.fileName = v; }
    public int getTripCount() { return tripCount; }
    public void setTripCount(int v) { this.tripCount = v; }
    public double getTotalEarnings() { return totalEarnings; }
    public void setTotalEarnings(double v) { this.totalEarnings = v; }
    public List<TuroTrip> getTrips() { return trips; }
    public void setTrips(List<TuroTrip> v) { this.trips = v; }
    public Map<String, Object> getVehicleCosts() { return vehicleCosts; }
    public void setVehicleCosts(Map<String, Object> v) { this.vehicleCosts = v; }
}
