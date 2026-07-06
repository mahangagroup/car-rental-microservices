package com.mcr.rental.booking.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document(collection = "notifications")
public class Notification {

    @Id private String  id;
    private String  userId;
    private String  title;
    private String  body;
    private String  type;       // MESSAGE, BOOKING, PAYMENT, EXTENSION, TRIP
    private String  bookingId;
    private boolean read;
    private Instant createdAt;

    public Notification() { this.createdAt = Instant.now(); this.read = false; }

    public String  getId()               { return id; }
    public String  getUserId()           { return userId; }
    public void    setUserId(String v)   { this.userId = v; }
    public String  getTitle()            { return title; }
    public void    setTitle(String v)    { this.title = v; }
    public String  getBody()             { return body; }
    public void    setBody(String v)     { this.body = v; }
    public String  getType()             { return type; }
    public void    setType(String v)     { this.type = v; }
    public String  getBookingId()        { return bookingId; }
    public void    setBookingId(String v){ this.bookingId = v; }
    public boolean isRead()              { return read; }
    public void    setRead(boolean v)    { this.read = v; }
    public Instant getCreatedAt()        { return createdAt; }
}
