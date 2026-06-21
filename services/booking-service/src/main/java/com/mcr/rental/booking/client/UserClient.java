package com.mcr.rental.booking.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class UserClient {

    private final WebClient webClient;

    public UserClient(@Value("${auth.service.url:http://auth-service.railway.internal:80}") String authServiceUrl) {
        this.webClient = WebClient.builder().baseUrl(authServiceUrl).build();
    }

    public String getUserEmail(String userId) {
        try {
            UserDto user = webClient.get()
                .uri("/api/auth/admin/users/" + userId)
                .retrieve()
                .bodyToMono(UserDto.class)
                .block();
            return user != null ? user.getEmail() : null;
        } catch (Exception e) {
            System.err.println("Failed to fetch user email: " + e.getMessage());
            return null;
        }
    }

    public String getUserName(String userId) {
        try {
            UserDto user = webClient.get()
                .uri("/api/auth/admin/users/" + userId)
                .retrieve()
                .bodyToMono(UserDto.class)
                .block();
            return user != null ? user.getName() : "Valued Customer";
        } catch (Exception e) {
            System.err.println("Failed to fetch user name: " + e.getMessage());
            return "Valued Customer";
        }
    }

    public void flagUser(String userId, String reason) {
        try {
            webClient.patch()
                .uri("/api/auth/admin/users/" + userId + "/flag")
                .bodyValue(java.util.Map.of("flagged", true, "bookingRestricted", true))
                .retrieve().toBodilessEntity().block();
        } catch (Exception e) {
            System.err.println("Failed to flag user: " + e.getMessage());
        }
    }

    public UserDto getUser(String userId) {
        try {
            return webClient.get()
                .uri("/api/auth/admin/users/" + userId)
                .retrieve()
                .bodyToMono(UserDto.class)
                .block();
        } catch (Exception e) {
            System.err.println("Failed to fetch user: " + e.getMessage());
            return null;
        }
    }

    public String getUserPhone(String userId) {
        try {
            UserDto user = webClient.get()
                .uri("/api/auth/admin/users/" + userId)
                .retrieve()
                .bodyToMono(UserDto.class)
                .block();
            return user != null ? user.getPhone() : null;
        } catch (Exception e) {
            System.err.println("Failed to fetch user phone: " + e.getMessage());
            return null;
        }
    }

    // ── DTO ────────────────────────────────────────────────────────────────
    public static class UserDto {
        private String  id;
        private String  email;
        private String  name;
        private String  phone;
        private boolean emailVerified;
        private boolean bookingRestricted;
        private boolean flagged;

        public String  getId()               { return id; }
        public String  getEmail()            { return email; }
        public String  getName()             { return name; }
        public String  getPhone()            { return phone; }
        public boolean isEmailVerified()     { return emailVerified; }
        public boolean isBookingRestricted() { return bookingRestricted; }
        public boolean isFlagged()           { return flagged; }

        public void setId(String id)                       { this.id = id; }
        public void setEmail(String email)                 { this.email = email; }
        public void setName(String name)                   { this.name = name; }
        public void setPhone(String phone)                 { this.phone = phone; }
        public void setEmailVerified(boolean v)            { this.emailVerified = v; }
        public void setBookingRestricted(boolean v)        { this.bookingRestricted = v; }
        public void setFlagged(boolean v)                  { this.flagged = v; }
    }
}
