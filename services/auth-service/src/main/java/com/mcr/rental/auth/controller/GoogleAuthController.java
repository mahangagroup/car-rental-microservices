package com.mcr.rental.auth.controller;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import com.mcr.rental.auth.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class GoogleAuthController {

    private final UserRepository userRepo;
    private final JwtUtil        jwtUtil;

    @Value("${google.client-id:}")
    private String googleClientId;

    public GoogleAuthController(UserRepository userRepo, JwtUtil jwtUtil) {
        this.userRepo  = userRepo;
        this.jwtUtil   = jwtUtil;
    }

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@RequestBody Map<String, String> body) {
        String idTokenStr = body.getOrDefault("idToken", "");
        if (idTokenStr.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "idToken is required"));

        if (googleClientId.isBlank())
            return ResponseEntity.status(503).body(Map.of("error", "Google login not configured"));

        try {
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(googleClientId))
                .build();

            GoogleIdToken idToken = verifier.verify(idTokenStr);
            if (idToken == null)
                return ResponseEntity.status(401).body(Map.of("error", "Invalid Google token"));

            GoogleIdToken.Payload payload = idToken.getPayload();
            // email_verified: Google must have confirmed this address
            if (!Boolean.TRUE.equals(payload.getEmailVerified()))
                return ResponseEntity.status(401).body(Map.of("error", "Google email is not verified"));
            String email  = payload.getEmail();
            String name   = (String) payload.get("name");
            String picture = (String) payload.get("picture");

            // Find or create user
            Optional<User> existing = userRepo.findByEmail(email);
            User user;
            boolean isNew = false;
            if (existing.isPresent()) {
                user = existing.get();
                // Update name/picture if missing
                if (user.getName() == null && name != null) { user.setName(name); userRepo.save(user); }
                // Google confirmed the address, so treat it as verified
                if (!user.isEmailVerified()) { user.setEmailVerified(true); userRepo.save(user); }
            } else {
                user = new User();
                user.setEmail(email);
                user.setName(name != null ? name : email.split("@")[0]);
                user.setPasswordHash(UUID.randomUUID().toString()); // random password
                user.setRoles(java.util.List.of("CUSTOMER"));
                user.setEmailVerified(true);
                user.setCreatedAt(Instant.now());
                user.setAuthProvider("GOOGLE");
                user.setRiskBucket("LOW");
                user.setDepositAmount(100.0);
                user.setBookingRestricted(false);
                userRepo.save(user);
                isNew = true;
            }

            var claims = java.util.Map.<String, Object>of(
                "roles",         user.getRoles(),
                "email",         user.getEmail(),
                "userId",        user.getId(),
                "riskBucket",    user.getRiskBucket() != null ? user.getRiskBucket() : "LOW",
                "depositAmount", user.getDepositAmount(),
                "bookingRestricted", user.isBookingRestricted()
            );
            String accessToken  = jwtUtil.generateAccessToken(user.getId(), claims);
            String refreshToken = jwtUtil.generateRefreshToken(user.getId());

            return ResponseEntity.ok(Map.of(
                "accessToken",  accessToken,
                "refreshToken", refreshToken,
                "userId",       user.getId(),
                "email",        user.getEmail(),
                "name",         user.getName() != null ? user.getName() : "",
                "isNew",        isNew
            ));
        } catch (Exception e) {
            System.err.println("[GoogleAuth] Error: " + e.getMessage());
            return ResponseEntity.status(500).body(Map.of("error", "Google authentication failed"));
        }
    }
}
