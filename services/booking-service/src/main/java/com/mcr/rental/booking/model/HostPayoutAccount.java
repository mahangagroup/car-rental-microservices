package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Where a host gets paid, plus an optional per-host commission override. */
@Document("host_payout_accounts")
public class HostPayoutAccount {
    @Id public String id;
    @Indexed(unique = true) public String hostId;
    public String stripeAccountId;
    public boolean payoutsEnabled;
    public Double commissionRate;   // null = use the default
    public String serviceLevel;            // null or STANDARD, or FULL (MCR cleans and preps)
    public String serviceRequestStatus;    // null, PENDING, APPROVED or DECLINED
    public java.time.Instant serviceRequestedAt;
}
