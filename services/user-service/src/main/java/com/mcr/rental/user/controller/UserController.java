package com.mcr.rental.user.controller;

import com.mcr.rental.user.model.UserProfile;
import com.mcr.rental.user.repo.UserProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
public class UserController {

  private final UserProfileRepository repo;

  public UserController(UserProfileRepository repo) {
    this.repo = repo;
  }

  private String getCallerUserId(Map<String, String> headers) {
    return headers.get("x-user-id");
  }

  @GetMapping("/me")
  public ResponseEntity<?> me(@RequestHeader Map<String, String> headers) {
    String authUserId = getCallerUserId(headers);
    if (authUserId == null) {
      return ResponseEntity.status(401).body(Map.of("error", "missing X-User-Id header"));
    }
    Optional<UserProfile> p = repo.findByAuthUserId(authUserId);
    if (p.isEmpty()) {
      // not yet created
      return ResponseEntity.ok(Map.of("exists", false));
    }
    return ResponseEntity.ok(p.get());
  }

  @PutMapping("/me")
  public ResponseEntity<?> updateMe(@RequestHeader Map<String, String> headers,
                                    @RequestBody Map<String, String> body) {
    String authUserId = getCallerUserId(headers);
    if (authUserId == null) {
      return ResponseEntity.status(401).body(Map.of("error", "missing X-User-Id header"));
    }

    UserProfile profile = repo.findByAuthUserId(authUserId)
        .orElseGet(() -> new UserProfile(authUserId, body.getOrDefault("email", null)));

    if (body.containsKey("email")) profile.setEmail(body.get("email"));
    if (body.containsKey("name")) profile.setName(body.get("name"));
    if (body.containsKey("phone")) profile.setPhone(body.get("phone"));
    if (body.containsKey("address")) profile.setAddress(body.get("address"));
    if (body.containsKey("licenseNumber")) profile.setLicenseNumber(body.get("licenseNumber"));
    if (body.containsKey("licenseCountry")) profile.setLicenseCountry(body.get("licenseCountry"));

    repo.save(profile);
    return ResponseEntity.ok(profile);
  }
}
