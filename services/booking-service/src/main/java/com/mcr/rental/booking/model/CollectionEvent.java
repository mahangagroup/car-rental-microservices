package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One line in a booking's contact log. */
@Document("collection_events")
public class CollectionEvent {
    @Id public String id;
    @Indexed public String bookingId;
    public Instant at;
    public String type;   // SMS, EMAIL, NOTE, PROMISE, ADMIN_ALERT, SMS_FAILED, EMAIL_FAILED, NO_CONTACT
    public String by;     // SYSTEM or an admin user id
    public String text;
}
