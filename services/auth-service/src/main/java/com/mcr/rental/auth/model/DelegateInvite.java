package com.mcr.rental.auth.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;
import java.util.List;

@Document(collection = "delegate_invites")
public class DelegateInvite {

    @Id
    private String id;

    @Indexed(unique = true)
    private String email;

    private List<String> grantedRoles; // e.g. ["DELEGATE_MANAGER"] or ["DELEGATE_MANAGER","DELEGATE_FINANCIAL"]
    private String invitedBy;          // admin userId
    private String status;             // PENDING, ACCEPTED, REVOKED
    private String token;              // invite token sent via email
    private Instant createdAt;
    private Instant acceptedAt;

    public DelegateInvite() {}

    public DelegateInvite(String email, List<String> grantedRoles, String invitedBy, String token) {
        this.email        = email;
        this.grantedRoles = grantedRoles;
        this.invitedBy    = invitedBy;
        this.token        = token;
        this.status       = "PENDING";
        this.createdAt    = Instant.now();
    }

    public String getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public List<String> getGrantedRoles() { return grantedRoles; }
    public void setGrantedRoles(List<String> grantedRoles) { this.grantedRoles = grantedRoles; }
    public String getInvitedBy() { return invitedBy; }
    public void setInvitedBy(String invitedBy) { this.invitedBy = invitedBy; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(Instant acceptedAt) { this.acceptedAt = acceptedAt; }
}