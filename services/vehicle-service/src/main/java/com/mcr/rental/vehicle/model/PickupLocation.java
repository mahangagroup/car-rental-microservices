package com.mcr.rental.vehicle.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "pickup_locations")
public class PickupLocation {

    @Id
    private String  id;
    private String  name;
    private String  address;
    private double  latitude;
    private double  longitude;
    private boolean active;
    private boolean isHomeBase;     // true = 900 S Preston Rd (no fee)
    private boolean isDelivery;     // true = "Bring the car to me"
    private int     deliveryRadius; // miles (only for delivery type)
    private double  pickupFee;      // fee charged for non-home-base locations
    private String  notes;

    public PickupLocation() {}

    public String getId() { return id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isHomeBase() { return isHomeBase; }
    public void setHomeBase(boolean homeBase) { isHomeBase = homeBase; }

    public boolean isDelivery() { return isDelivery; }
    public void setDelivery(boolean delivery) { isDelivery = delivery; }

    public int getDeliveryRadius() { return deliveryRadius; }
    public void setDeliveryRadius(int deliveryRadius) { this.deliveryRadius = deliveryRadius; }

    public double getPickupFee() { return pickupFee; }
    public void setPickupFee(double pickupFee) { this.pickupFee = pickupFee; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}