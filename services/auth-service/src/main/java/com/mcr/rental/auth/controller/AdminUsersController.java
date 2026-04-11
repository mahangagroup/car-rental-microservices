package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth/admin/users")
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminUsersController {

    private final UserRepository userRepository;

    public AdminUsersController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // GET /api/auth/admin/users — list all users
    @GetMapping
    public List<User> listUsers() {
        return userRepository.findAll();
    }

    // GET /api/auth/admin/users/{id}
    @GetMapping("/{id}")
    public ResponseEntity<?> getUser(@PathVariable("id") String id) {
        return userRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    // PUT /api/auth/admin/users/{id}/roles — update roles
    @PutMapping("/{id}/roles")
    public ResponseEntity<?> updateRoles(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        Optional<User> opt = userRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        @SuppressWarnings("unchecked")
        List<String> roles = (List<String>) body.get("roles");
        if (roles == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "roles list required"));
        }

        User user = opt.get();
        user.setRoles(new ArrayList<>(roles));
        userRepository.save(user);

        return ResponseEntity.ok(Map.of(
            "status", "ok",
            "userId", id,
            "roles",  user.getRoles()
        ));
    }

    // PATCH /api/auth/admin/users/{id}/restriction — toggle booking restriction
    @PatchMapping("/{id}/restriction")
    public ResponseEntity<?> updateRestriction(
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body) {

        Optional<User> opt = userRepository.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        boolean restricted = Boolean.parseBoolean(body.getOrDefault("bookingRestricted", "false").toString());
        User user = opt.get();
        user.setBookingRestricted(restricted);
        userRepository.save(user);

        return ResponseEntity.ok(Map.of(
            "status",            "ok",
            "bookingRestricted", restricted
        ));
    }

    // DELETE /api/auth/admin/users/{id} — delete user
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable("id") String id) {
        if (userRepository.findById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        userRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }
}