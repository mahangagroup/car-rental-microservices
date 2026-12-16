package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One row per booking on a host-owned car: what the host earned and when it can be paid. */
@Document("host_earnings")
public class HostEarning {
    @Id public String id;
    @Indexed(unique = true) public String bookingId;
    public String hostId;
    public String vehicleId;
    public String vehicleName;
    public double gross;            // rental revenue (excludes tax and deposit)
    public double commissionRate;   // percent MCR keeps
    public double commission;
    public double stripeFee;        // charged to the host
    public boolean feeOverridden;   // admin typed the real fee in
    public double net;              // gross - commission - stripeFee
    public Instant tripEnd;
    public Instant payableAt;       // tripEnd + hold days
    public String status;           // PENDING, PAYABLE, PAID, VOID
    public Instant paidAt;
    public String payoutMethod;     // STRIPE or MANUAL
    public String payoutRef;        // transfer id or the admin's reference
    public Instant createdAt = Instant.now();
}
