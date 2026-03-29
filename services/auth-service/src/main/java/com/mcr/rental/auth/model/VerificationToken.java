package com.mcr.rental.auth.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;

@Document(collection = "verification_tokens")
public class VerificationToken {

    @Id
    private String id;

    @Indexed(unique = true)
    private String token;

    private String userId;
    private String email;
    private boolean used;

    @Indexed(expireAfterSeconds = 0)
    private Instant expiresAt;

    public VerificationToken() {}

    public VerificationToken(String token, String userId, String email) {
        this.token     = token;
        this.userId    = userId;
        this.email     = email;
        this.used      = false;
        this.expiresAt = Instant.now().plusSeconds(86400); // 24 hours
    }

    public String getId() { return id; }
    public String getToken() { return token; }
    public String getUserId() { return userId; }
    public String getEmail() { return email; }
    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }
    public Instant getExpiresAt() { return expiresAt; }
}