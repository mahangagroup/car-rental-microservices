package com.mcr.rental.user.controller;

import com.mcr.rental.user.model.UserProfile;
import com.mcr.rental.user.repo.UserProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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

    private boolean isAdmin(Map<String, String> headers) {
        return "admin".equalsIgnoreCase(headers.get("x-user-role"));
    }

    private ResponseEntity<?> requireAdmin(Map<String, String> headers) {
        if (!isAdmin(headers))
            return ResponseEntity.status(403).body(Map.of("error", "admin access required"));
        return null;
    }

    private ResponseEntity<?> requireAuth(Map<String, String> headers) {
        if (getCallerUserId(headers) == null)
            return ResponseEntity.status(401).body(Map.of("error", "missing X-User-Id header"));
        return null;
    }

    @GetMapping
    public ResponseEntity<?> getAll(@RequestHeader Map<String, String> headers) {
        ResponseEntity<?> guard = requireAdmin(headers);
        if (guard != null) return guard;
        return ResponseEntity.ok(repo.findAll());
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@RequestHeader Map<String, String> headers) {
        ResponseEntity<?> guard = requireAuth(headers);
        if (guard != null) return guard;
        Optional<UserProfile> p = repo.findByAuthUserId(getCallerUserId(headers));
        return p.isEmpty()
            ? ResponseEntity.ok(Map.of("exists", false))
            : ResponseEntity.ok(p.get());
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateMe(@RequestHeader Map<String, String> headers,
                                       @RequestBody Map<String, String> body) {
        ResponseEntity<?> guard = requireAuth(headers);
        if (guard != null) return guard;
        String authUserId = getCallerUserId(headers);
        UserProfile profile = repo.findByAuthUserId(authUserId)
            .orElseGet(() -> new UserProfile(authUserId, body.getOrDefault("email", null)));
        if (body.containsKey("email"))          profile.setEmail(body.get("email"));
        if (body.containsKey("name"))           profile.setName(body.get("name"));
        if (body.containsKey("phone"))          profile.setPhone(body.get("phone"));
        if (body.containsKey("address"))        profile.setAddress(body.get("address"));
        if (body.containsKey("licenseNumber"))  profile.setLicenseNumber(body.get("licenseNumber"));
        if (body.containsKey("licenseCountry")) profile.setLicenseCountry(body.get("licenseCountry"));
        repo.save(profile);
        return ResponseEntity.ok(profile);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable("id") String id,
                                      @RequestHeader Map<String, String> headers) {
        ResponseEntity<?> guard = requireAuth(headers);
        if (guard != null) return guard;
        if (!getCallerUserId(headers).equals(id) && !isAdmin(headers))
            return ResponseEntity.status(403).body(Map.of("error", "access denied"));
        return repo.findByAuthUserId(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateById(@PathVariable("id") String id,
                                         @RequestHeader Map<String, String> headers,
                                         @RequestBody Map<String, String> body) {
        ResponseEntity<?> guard = requireAuth(headers);
        if (guard != null) return guard;
        if (!getCallerUserId(headers).equals(id) && !isAdmin(headers))
            return ResponseEntity.status(403).body(Map.of("error", "access denied"));
        UserProfile profile = repo.findByAuthUserId(id)
            .orElseGet(() -> new UserProfile(id, body.getOrDefault("email", null)));
        if (body.containsKey("name"))  profile.setName(body.get("name"));
        if (body.containsKey("phone")) profile.setPhone(body.get("phone"));
        repo.save(profile);
        return ResponseEntity.ok(profile);
    }

    @PutMapping("/{id}/roles")
    public ResponseEntity<?> updateRoles(@PathVariable("id") String id,
                                          @RequestHeader Map<String, String> headers,
                                          @RequestBody Map<String, List<String>> body) {
        ResponseEntity<?> guard = requireAdmin(headers);
        if (guard != null) return guard;
        Optional<UserProfile> opt = repo.findByAuthUserId(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        UserProfile profile = opt.get();
        profile.setRoles(body.getOrDefault("roles", List.of()));
        repo.save(profile);
        return ResponseEntity.ok(profile);
    }

    @PatchMapping("/{id}/restriction")
    public ResponseEntity<?> updateRestriction(@PathVariable("id") String id,
                                                @RequestHeader Map<String, String> headers,
                                                @RequestBody Map<String, Boolean> body) {
        ResponseEntity<?> guard = requireAdmin(headers);
        if (guard != null) return guard;
        Optional<UserProfile> opt = repo.findByAuthUserId(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        UserProfile profile = opt.get();
        if (body.containsKey("restricted")) {
            profile.setBookingRestricted(body.get("restricted"));
            repo.save(profile);
        }
        return ResponseEntity.ok(profile);
    }
}
