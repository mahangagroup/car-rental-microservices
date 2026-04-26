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

    private final UserRepository userRepo;
    private final BCryptPasswordEncoder passwordEncoder;

    public AccountController(UserRepository userRepo, BCryptPasswordEncoder passwordEncoder) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {
        Optional<User> opt = userRepo.findById(userId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        User user = opt.get();
        if (body.containsKey("name"))  user.setName(body.get("name"));
        if (body.containsKey("phone")) user.setPhone(body.get("phone"));
        userRepo.save(user);
        return ResponseEntity.ok(Map.of("message", "Profile updated"));
    }

    @PutMapping("/email")
    public ResponseEntity<?> updateEmail(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {
        String newEmail = body.get("newEmail");
        String currentPassword = body.get("currentPassword");
        if (newEmail == null || currentPassword == null)
            return ResponseEntity.badRequest().body(Map.of("error", "newEmail and currentPassword are required"));
        Optional<User> opt = userRepo.findById(userId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        User user = opt.get();
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash()))
            return ResponseEntity.status(403).body(Map.of("error", "Invalid current password"));
        if (userRepo.existsByEmail(newEmail))
            return ResponseEntity.badRequest().body(Map.of("error", "Email already in use"));
        user.setEmail(newEmail);
        userRepo.save(user);
        return ResponseEntity.ok(Map.of("message", "Email updated"));
    }

    @PutMapping("/password")
    public ResponseEntity<?> updatePassword(
            @RequestHeader("X-User-Id") String userId,
            @RequestBody Map<String, String> body) {
        String currentPassword = body.get("currentPassword");
        String newPassword = body.get("newPassword");
        if (currentPassword == null || newPassword == null)
            return ResponseEntity.badRequest().body(Map.of("error", "currentPassword and newPassword are required"));
        if (newPassword.length() < 8)
            return ResponseEntity.badRequest().body(Map.of("error", "Password must be at least 8 characters"));
        Optional<User> opt = userRepo.findById(userId);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        User user = opt.get();
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash()))
            return ResponseEntity.status(403).body(Map.of("error", "Invalid current password"));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepo.save(user);
        return ResponseEntity.ok(Map.of("message", "Password updated"));
    }
}
