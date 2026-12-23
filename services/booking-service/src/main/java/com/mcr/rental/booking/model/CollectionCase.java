package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Follow-up state for one booking with an unpaid balance. Deleted automatically once it is paid. */
@Document("collection_cases")
public class CollectionCase {
    @Id public String id;
    @Indexed(unique = true) public String bookingId;
    public int stepSent;            // 0..3: highest automatic reminder already sent
    public Instant lastStepAt;
    public Instant lastContactAt;
    public Instant promiseUntil;    // automatic messages pause until this time
    public String promiseNote;
}
