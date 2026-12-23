package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One line in a TripCity trip's history. */
@Document("tripcity_events")
public class TripCityEvent {
    @Id public String id;
    @Indexed public String tripId;
    public Instant at;
    public String type;   // CREATED, EXTENSION, LATE_EXTENSION, EXTENSION_REQUEST, SMS, SMS_FAILED, NO_CONTACT, NOTE, EDIT, RETURNED
    public String by;     // SYSTEM, EMAIL or an admin user id
    public String text;
}
