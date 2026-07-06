package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "trip_messages")
public class TripMessage {

    @Id
    private String  id;
    private String  bookingId;
    private String  senderId;
    private String  senderRole;   // RENTER, ADMIN, SYSTEM
    private String  content;
    private boolean read;
    private Instant sentAt;
    private Instant readAt;

    public TripMessage() {
        this.sentAt = Instant.now();
        this.read   = false;
    }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public void setBookingId(String v) { this.bookingId = v; }
    public String getSenderId() { return senderId; }
    public void setSenderId(String v) { this.senderId = v; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String v) { this.senderRole = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public boolean isRead() { return read; }
    public void setRead(boolean v) { this.read = v; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant v) { this.sentAt = v; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant v) { this.readAt = v; }
}