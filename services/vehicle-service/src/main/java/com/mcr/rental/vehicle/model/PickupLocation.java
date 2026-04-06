package com.mcr.rental.vehicle.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "pickup_locations")
public class PickupLocation {

    @Id
    private String id;

    private String name;
    private String address;
    private boolean isHomeBase;

    public PickupLocation() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public boolean isHomeBase() { return isHomeBase; }
    public void setHomeBase(boolean homeBase) { isHomeBase = homeBase; }
}
