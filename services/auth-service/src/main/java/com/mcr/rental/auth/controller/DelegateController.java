package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.DelegateInvite;
import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.DelegateInviteRepository;
import com.mcr.rental.auth.repo.UserRepository;
import com.mcr.rental.auth.service.EmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth/delegates")
public class DelegateController {

    private final DelegateInviteRepository inviteRepo;
    private final UserRepository userRepo;
    private final EmailService emailService;

    public DelegateController(DelegateInviteRepository inviteRepo,
                               UserRepository userRepo,
                               EmailService emailService) {
        this.inviteRepo   = inviteRepo;
        this.userRepo     = userRepo;
        this.emailService = emailService;
    }

    // GET /api/auth/delegates — list all delegates (ADMIN only)
    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> listDelegates() {
        List<DelegateInvite> invites = inviteRepo.findAll();
        return ResponseEntity.ok(invites);
    }

    // POST /api/auth/delegates/invite — invite a delegate (ADMIN only)
    @PostMapping("/invite")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> inviteDelegate(
            @RequestHeader("X-User-Id") String adminId,
            @RequestBody Map<String, Object> body) {

        String email = (String) body.get("email");
        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "email is required"));
        }

        @SuppressWarnings("unchecked")
        List<String> requestedRoles = body.containsKey("roles")
            ? (List<String>) body.get("roles")
            : List.of("DELEGATE_MANAGER");

        // Validate roles
        List<String> allowedRoles = List.of("DELEGATE_MANAGER", "DELEGATE_FINANCIAL");
        for (String r : requestedRoles) {
            if (!allowedRoles.contains(r)) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid role: " + r));
            }
        }

        // Check if already invited
        Optional<DelegateInvite> existing = inviteRepo.findByEmail(email);
        if (existing.isPresent() && "PENDING".equals(existing.get().getStatus())) {
            return ResponseEntity.status(409).body(Map.of("error", "Invite already sent to this email"));
        }

        String token = UUID.randomUUID().toString();
        DelegateInvite invite = new DelegateInvite(email, requestedRoles, adminId, token);
        inviteRepo.save(invite);

        // Send invite email
        emailService.sendDelegateInviteEmail(email, token, requestedRoles);

        return ResponseEntity.ok(Map.of(
            "status",  "invited",
            "email",   email,
            "roles",   requestedRoles,
            "inviteId", invite.getId()
        ));
    }

    // GET /api/auth/delegates/accept?token=xxx — accept an invite
    @GetMapping("/accept")
    public ResponseEntity<?> acceptInvite(@RequestParam String token) {
        Optional<DelegateInvite> opt = inviteRepo.findByToken(token);
        if (opt.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired invite link."));
        }

        DelegateInvite invite = opt.get();
        if (!"PENDING".equals(invite.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "This invite has already been used or revoked."));
        }

        // Check if user already exists — if so, add roles to existing account
        Optional<User> existingUser = userRepo.findByEmail(invite.getEmail());
        if (existingUser.isPresent()) {
            User user = existingUser.get();
            List<String> roles = new ArrayList<>(user.getRoles() != null ? user.getRoles() : List.of());
            for (String r : invite.getGrantedRoles()) {
                if (!roles.contains(r)) roles.add(r);
            }
            user.setRoles(roles);
            userRepo.save(user);
        }
        // If user doesn't exist, roles will be assigned when they register using this email

        invite.setStatus("ACCEPTED");
        invite.setAcceptedAt(Instant.now());
        inviteRepo.save(invite);

        return ResponseEntity.ok(Map.of(
            "status",  "accepted",
            "email",   invite.getEmail(),
            "roles",   invite.getGrantedRoles(),
            "message", "Invite accepted. Please log in or register to access your delegate account."
        ));
    }

    // DELETE /api/auth/delegates/{id}/revoke — revoke a delegate (ADMIN only)
    @DeleteMapping("/{id}/revoke")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> revokeDelegate(@PathVariable String id) {
        Optional<DelegateInvite> opt = inviteRepo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        DelegateInvite invite = opt.get();
        invite.setStatus("REVOKED");
        inviteRepo.save(invite);

        // Remove delegate roles from user if they exist
        userRepo.findByEmail(invite.getEmail()).ifPresent(user -> {
            List<String> roles = new ArrayList<>(user.getRoles() != null ? user.getRoles() : List.of());
            roles.remove("DELEGATE_MANAGER");
            roles.remove("DELEGATE_FINANCIAL");
            user.setRoles(roles);
            userRepo.save(user);
        });

        return ResponseEntity.ok(Map.of("status", "revoked"));
    }
}