package com.mcr.rental.user.controller;

import com.mcr.rental.user.model.UserProfile;
import com.mcr.rental.user.repo.UserProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
public class UserProfileController {

    private final UserProfileRepository repo;

    public UserProfileController(UserProfileRepository repo) {
        this.repo = repo;
    }

    // GET /api/users/{id} — fetch profile
    @GetMapping("/{id}")
    public ResponseEntity<?> getProfile(@PathVariable String id,
                                         @RequestHeader("X-User-Id") String requesterId) {
        if (!id.equals(requesterId)) {
            return ResponseEntity.status(403).body(Map.of("error", "Forbidden"));
        }
        Optional<UserProfile> profile = repo.findById(id);
        return profile.map(ResponseEntity::ok)
                      .orElse(ResponseEntity.notFound().build());
    }

    // PUT /api/users/{id} — update name and phone only
    @PutMapping("/{id}")
    public ResponseEntity<?> updateProfile(@PathVariable String id,
                                            @RequestHeader("X-User-Id") String requesterId,
                                            @RequestBody Map<String, String> body) {
        if (!id.equals(requesterId)) {
            return ResponseEntity.status(403).body(Map.of("error", "Forbidden"));
        }
        Optional<UserProfile> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        UserProfile profile = opt.get();
        if (body.containsKey("name"))  profile.setName(body.get("name"));
        if (body.containsKey("phone")) profile.setPhone(body.get("phone"));
        repo.save(profile);
        return ResponseEntity.ok(profile);
    }
}