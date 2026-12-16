package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One toll / parking transaction from an NTTA export, matched to a trip. */
@Document(collection = "tolls")
public class Toll {
    @Id
    public String id;

    @Indexed(unique = true)
    public String transactionId;     // NTTA "Transaction ID" - dedupe key

    public String plate;             // normalized, e.g. VWC4229
    public Instant entryTime;        // when the car used the road
    public String location;
    public String type;              // TOLL, PARKING, ...
    public double amount;            // positive dollars

    // Match result
    public String vehicleId;
    public String vehicleName;
    public String source;            // BOOKING, TURO, NONE
    public String bookingId;         // when source == BOOKING
    public String turoTripId;        // when source == TURO
    public Instant tripStart;
    public Instant tripEnd;

    // Billing
    public String status;            // UNMATCHED, UNBILLED, INVOICED, PAID, WAIVED
    public String invoiceId;
    public String invoiceUrl;

    public Instant createdAt;
}
