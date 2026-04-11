package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth/account")
public class AccountController {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public AccountController(UserRepository userRepository,
                              BCryptPasswordEncoder passwordEncoder) {
        this.userRepository  = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // PUT /api/auth/account/email — change email
    // Requires current password to confirm identity
    @PutMapping("/email")
    public ResponseEntity<?> changeEmail(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {

        String newEmail       = body.get("newEmail");
        String currentPassword = body.get("currentPassword");

        if (newEmail == null || newEmail.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "New email is required"));
        }
        if (currentPassword == null || currentPassword.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Current password is required to change email"));
        }

        Optional<User> opt = userRepository.findById(userId);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(Map.of("error", "User not found"));

        User user = opt.get();

        // Verify current password
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            return ResponseEntity.status(401).body(Map.of("error", "Incorrect password"));
        }

        // Check new email not already taken
        if (!newEmail.equalsIgnoreCase(user.getEmail()) &&
            userRepository.existsByEmail(newEmail)) {
            return ResponseEntity.status(409).body(Map.of("error", "Email already in use"));
        }

        user.setEmail(newEmail);
        user.setEmailVerified(false); // require re-verification
        userRepository.save(user);

        return ResponseEntity.ok(Map.of(
            "status",  "ok",
            "message", "Email updated. Please verify your new email address.",
            "email",   newEmail
        ));
    }

    // PUT /api/auth/account/password — change password
    @PutMapping("/password")
    public ResponseEntity<?> changePassword(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {

        String currentPassword = body.get("currentPassword");
        String newPassword     = body.get("newPassword");

        if (currentPassword == null || newPassword == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "currentPassword and newPassword required"));
        }
        if (newPassword.length() < 8) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password must be at least 8 characters"));
        }

        Optional<User> opt = userRepository.findById(userId);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(Map.of("error", "User not found"));

        User user = opt.get();
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            return ResponseEntity.status(401).body(Map.of("error", "Incorrect current password"));
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("status", "ok", "message", "Password changed successfully"));
    }

    // PUT /api/auth/account/profile — update name and phone
    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {

        Optional<User> opt = userRepository.findById(userId);
        if (opt.isEmpty()) return ResponseEntity.status(404).body(Map.of("error", "User not found"));

        User user = opt.get();
        if (body.containsKey("name"))  user.setName(body.get("name"));
        if (body.containsKey("phone")) user.setPhone(body.get("phone"));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of(
            "status", "ok",
            "name",   user.getName(),
            "phone",  user.getPhone() != null ? user.getPhone() : ""
        ));
    }
}