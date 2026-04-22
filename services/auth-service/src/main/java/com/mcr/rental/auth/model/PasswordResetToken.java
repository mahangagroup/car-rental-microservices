package com.mcr.rental.auth.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "password_reset_tokens")
public class PasswordResetToken {

    @Id
    private String id;
    private String email;
    private String otp;
    private boolean used = false;
    private Instant expiresAt;
    private Instant createdAt = Instant.now();

    public PasswordResetToken() {}

    public PasswordResetToken(String email, String otp) {
        this.email     = email;
        this.otp       = otp;
        this.expiresAt = Instant.now().plusSeconds(600); // 10 minutes
    }

    public String getId()                        { return id; }
    public String getEmail()                     { return email; }
    public String getOtp()                       { return otp; }
    public boolean isUsed()                      { return used; }
    public void setUsed(boolean used)            { this.used = used; }
    public Instant getExpiresAt()                { return expiresAt; }
    public Instant getCreatedAt()                { return createdAt; }
}