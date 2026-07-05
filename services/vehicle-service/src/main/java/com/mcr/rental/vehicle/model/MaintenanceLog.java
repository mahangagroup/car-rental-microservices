package com.mcr.rental.vehicle.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document(collection = "maintenance_logs")
public class MaintenanceLog {

    @Id private String  id;
    private String  vehicleId;
    private String  serviceType;    // OIL_CHANGE, TIRE_ROTATION, BRAKES, INSPECTION, REPAIR, OTHER
    private String  description;
    private int     mileageAtService;
    private int     nextServiceMileage;
    private double  cost;
    private String  serviceProvider; // shop name or "In-house"
    private Instant serviceDate;
    private Instant nextServiceDate;
    private String  performedBy;    // admin userId
    private String  notes;
    private Instant createdAt;

    public MaintenanceLog() { this.createdAt = Instant.now(); }

    public String  getId()                  { return id; }
    public String  getVehicleId()           { return vehicleId; }
    public void    setVehicleId(String v)   { this.vehicleId = v; }
    public String  getServiceType()         { return serviceType; }
    public void    setServiceType(String v) { this.serviceType = v; }
    public String  getDescription()         { return description; }
    public void    setDescription(String v) { this.description = v; }
    public int     getMileageAtService()    { return mileageAtService; }
    public void    setMileageAtService(int v) { this.mileageAtService = v; }
    public int     getNextServiceMileage()  { return nextServiceMileage; }
    public void    setNextServiceMileage(int v) { this.nextServiceMileage = v; }
    public double  getCost()                { return cost; }
    public void    setCost(double v)        { this.cost = v; }
    public String  getServiceProvider()     { return serviceProvider; }
    public void    setServiceProvider(String v) { this.serviceProvider = v; }
    public Instant getServiceDate()         { return serviceDate; }
    public void    setServiceDate(Instant v) { this.serviceDate = v; }
    public Instant getNextServiceDate()     { return nextServiceDate; }
    public void    setNextServiceDate(Instant v) { this.nextServiceDate = v; }
    public String  getPerformedBy()         { return performedBy; }
    public void    setPerformedBy(String v) { this.performedBy = v; }
    public String  getNotes()               { return notes; }
    public void    setNotes(String v)       { this.notes = v; }
    public Instant getCreatedAt()           { return createdAt; }
}
