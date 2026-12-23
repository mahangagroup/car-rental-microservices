package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A trip rented through TripCity, tracked here so extensions and return times are not missed. */
@Document("tripcity_trips")
public class TripCityTrip {
    @Id public String id;
    @Indexed(unique = true) public String tripId;   // for example TRIP2936458
    public String vehicleName;
    public String renterName;
    public String renterPhone;
    public String renterEmail;
    public Instant startAt;
    public Instant endAt;
    public String status;            // ACTIVE or RETURNED
    public int stepSent;             // 0..3: highest reminder sent for the current end time
    public Instant lastStepAt;
    public int extensionCount;
    public int lateExtensions;
    public Instant lastExtensionAt;
    public Instant createdAt;
}
