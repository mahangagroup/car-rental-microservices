package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.model.VerificationToken;
import com.mcr.rental.auth.repo.UserRepository;
import com.mcr.rental.auth.repo.VerificationTokenRepository;
import com.mcr.rental.auth.security.JwtUtil;
import com.mcr.rental.auth.service.BackgroundCheckRequest;
import com.mcr.rental.auth.service.BackgroundCheckResult;
import com.mcr.rental.auth.service.BackgroundCheckService;
import com.mcr.rental.auth.service.EmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final BackgroundCheckService backgroundCheckService;
    private final EmailService emailService;
    private final VerificationTokenRepository verificationTokenRepository;

    public AuthController(UserRepository userRepository,
                          BCryptPasswordEncoder passwordEncoder,
                          JwtUtil jwtUtil,
                          BackgroundCheckService backgroundCheckService,
                          EmailService emailService,
                          VerificationTokenRepository verificationTokenRepository) {
        this.userRepository              = userRepository;
        this.passwordEncoder             = passwordEncoder;
        this.jwtUtil                     = jwtUtil;
        this.backgroundCheckService      = backgroundCheckService;
        this.emailService                = emailService;
        this.verificationTokenRepository = verificationTokenRepository;
    }

    // ── POST /api/auth/register ───────────────────────────────────────────
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, Object> body) {
        String email    = (String) body.get("email");
        String password = (String) body.get("password");
        String name     = body.getOrDefault("name", "").toString();
        String phone    = body.getOrDefault("phone", "").toString();

        int     age                = body.containsKey("age") ? Integer.parseInt(body.get("age").toString()) : 0;
        String  licenseNumber      = body.getOrDefault("licenseNumber", "").toString();
        boolean hasCriminalHistory = Boolean.parseBoolean(body.getOrDefault("hasCriminalHistory", "false").toString());
        boolean hasDUI             = Boolean.parseBoolean(body.getOrDefault("hasDUI", "false").toString());
        boolean hasMinorOffenses   = Boolean.parseBoolean(body.getOrDefault("hasMinorOffenses", "false").toString());
        boolean hasDrivingRecord   = Boolean.parseBoolean(body.getOrDefault("hasDrivingRecord", "true").toString());

        if (email == null || password == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "email and password required"));
        }
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(409).body(Map.of("error", "user exists"));
        }

        // Run background check
        BackgroundCheckRequest checkRequest = new BackgroundCheckRequest(
            name, age, licenseNumber,
            hasCriminalHistory, hasDUI, hasMinorOffenses, hasDrivingRecord
        );
        BackgroundCheckResult checkResult = backgroundCheckService.checkApplicant(checkRequest);

        // Create and save user
        String hash = passwordEncoder.encode(password);
        User user   = new User(email, hash, List.of("CUSTOMER"), name, phone);
        user.setRiskScore(checkResult.getRiskScore());
        user.setRiskBucket(checkResult.getRiskBucket());
        user.setDepositAmount(checkResult.getDepositAmount());
        user.setBookingRestricted(checkResult.isRestricted());
        user.setBackgroundCheckNotes(checkResult.getNotes());
        user.setBackgroundCheckedAt(Instant.now());
        user.setEmailVerified(false);
        user.setSmsConsent(Boolean.parseBoolean(body.getOrDefault("smsConsent", "false").toString()));
        userRepository.save(user);

        // Generate and send verification email to user
        String token = UUID.randomUUID().toString();
        VerificationToken vt = new VerificationToken(token, user.getId(), email);
        verificationTokenRepository.save(vt);

        try {
            emailService.sendVerificationEmail(email, name, token);
        } catch (Exception e) {
            System.err.println("Failed to send verification email: " + e.getMessage());
        }

        // Notify admin of new registration
        try {
            emailService.sendNewUserNotification(name, email, phone,
                checkResult.getRiskBucket(), checkResult.getNotes());
        } catch (Exception e) {
            System.err.println("Failed to send admin notification: " + e.getMessage());
        }

        return ResponseEntity.ok(Map.of(
            "status",            "ok",
            "riskScore",         checkResult.getRiskScore(),
            "riskBucket",        checkResult.getRiskBucket(),
            "depositAmount",     checkResult.getDepositAmount(),
            "bookingRestricted", checkResult.isRestricted(),
            "notes",             checkResult.getNotes()
        ));
    }

    // ── GET /api/auth/verify-email ────────────────────────────────────────
    @GetMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@RequestParam(name = "token") String token) {
        try {
            Optional<VerificationToken> vtOpt = verificationTokenRepository.findByToken(token);
            if (vtOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired verification link."));
            }
            VerificationToken vt = vtOpt.get();
            if (vt.isUsed()) {
                return ResponseEntity.badRequest().body(Map.of("error", "This link has already been used."));
            }
            if (vt.getExpiresAt() != null && vt.getExpiresAt().isBefore(Instant.now())) {
                return ResponseEntity.badRequest().body(Map.of("error", "Verification link has expired. Please register again."));
            }
            Optional<User> userOpt = userRepository.findById(vt.getUserId());
            if (userOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "User not found."));
            }
            User user = userOpt.get();
            user.setEmailVerified(true);
            userRepository.save(user);
            vt.setUsed(true);
            verificationTokenRepository.save(vt);

            // Send welcome email
            try {
                emailService.sendWelcomeEmail(user.getEmail(), user.getName() != null ? user.getName() : "");
            } catch (Exception e) {
                System.err.println("Failed to send welcome email: " + e.getMessage());
            }

            return ResponseEntity.ok(Map.of("status", "ok", "message", "Email verified successfully."));
        } catch (Exception e) {
            System.err.println("Error verifying email token: " + e.getMessage());
            return ResponseEntity.status(500).body(Map.of("error", "Verification failed. Please try again or contact support."));
        }
    }

    // ── POST /api/auth/login ──────────────────────────────────────────────
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        String email    = body.get("email");
        String password = body.get("password");

        if (email == null || password == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "email and password required"));
        }
        Optional<User> o = userRepository.findByEmail(email);
        if (o.isEmpty()) {
            return ResponseEntity.status(401).body(Map.of("error", "invalid credentials"));
        }
        User u = o.get();
        if (!passwordEncoder.matches(password, u.getPasswordHash())) {
            return ResponseEntity.status(401).body(Map.of("error", "invalid credentials"));
        }

        String  riskBucket    = u.getRiskBucket()    != null ? u.getRiskBucket()    : "LOW";
        double  depositAmount = u.getDepositAmount();
        boolean restricted    = u.isBookingRestricted();
        List<String> roles    = u.getRoles()          != null ? u.getRoles()         : List.of("CUSTOMER");

        var claims = Map.<String, Object>of(
            "roles",             roles,
            "email",             u.getEmail(),
            "userId",            u.getId(),
            "riskBucket",        riskBucket,
            "depositAmount",     depositAmount,
            "bookingRestricted", restricted
        );
        String access  = jwtUtil.generateAccessToken(u.getId(), claims);
        String refresh = jwtUtil.generateRefreshToken(u.getId());

        return ResponseEntity.ok(Map.of(
            "accessToken",       access,
            "refreshToken",      refresh,
            "riskBucket",        riskBucket,
            "depositAmount",     depositAmount,
            "bookingRestricted", restricted,
            "emailVerified",     u.isEmailVerified()
        ));
    }


    // ── POST /api/auth/support/contact — contact form (public) ───────────
    @PostMapping("/support/contact")
    public ResponseEntity<?> contactForm(@RequestBody Map<String, String> body) {
        String name    = body.getOrDefault("name", "").trim();
        String email   = body.getOrDefault("email", "").trim();
        String message = body.getOrDefault("message", "").trim();

        if (name.isBlank() || email.isBlank() || message.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "name, email and message required"));

        try {
            emailService.sendContactForm(name, email, message);
            return ResponseEntity.ok(Map.of("status", "sent"));
        } catch (Exception e) {
            System.err.println("Failed to send contact form: " + e.getMessage());
            return ResponseEntity.status(500).body(Map.of("error", "Failed to send message"));
        }
    }
    // ── POST /api/auth/refresh ────────────────────────────────────────────
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody Map<String, String> body) {
        String token = body.get("refreshToken");
        if (token == null || !jwtUtil.validateToken(token)) {
            return ResponseEntity.status(401).body(Map.of("error", "invalid refresh token"));
        }
        var claims     = jwtUtil.parseToken(token).getBody();
        String subject = claims.getSubject();
        // refreshed token keeps roles: build it exactly like login does
        Optional<User> ou = userRepository.findById(subject);
        if (ou.isEmpty()) {
            return ResponseEntity.status(401).body(Map.of("error", "user not found"));
        }
        User ru = ou.get();
        List<String> rRoles = ru.getRoles() != null ? ru.getRoles() : List.of("CUSTOMER");
        var newClaims = Map.<String, Object>of(
            "roles",             rRoles,
            "email",             ru.getEmail(),
            "userId",            ru.getId(),
            "riskBucket",        ru.getRiskBucket() != null ? ru.getRiskBucket() : "LOW",
            "depositAmount",     ru.getDepositAmount(),
            "bookingRestricted", ru.isBookingRestricted()
        );
        String access  = jwtUtil.generateAccessToken(ru.getId(), newClaims);
        return ResponseEntity.ok(Map.of("accessToken", access));
    }




    // ── POST /api/auth/admin/service-token ──────────────────────────────────
    @PostMapping("/admin/service-token")
    public ResponseEntity<?> generateServiceToken(@RequestBody Map<String, String> body) {
        String secret = body.get("secret");
        if (!System.getenv().getOrDefault("VERA_SERVICE_SECRET", "change-me").equals(secret)) {
            return ResponseEntity.status(401).body(Map.of("error", "unauthorized"));
        }
        var claims = Map.<String, Object>of(
            "roles", List.of("ADMIN", "SERVICE"),
            "service", "vera"
        );
        String token = jwtUtil.generateServiceToken("vera-service", claims);
        return ResponseEntity.ok(Map.of("token", token));
    }

    // ── POST /api/auth/admin/verify-email ─────────────────────────────────
    @PostMapping("/admin/verify-email")
    public ResponseEntity<?> adminVerifyEmail(@RequestBody java.util.Map<String,String> body) {
        String userId = body.get("userId");
        return userRepository.findById(userId).map(u -> {
            u.setEmailVerified(true);
            userRepository.save(u);
            return ResponseEntity.ok(java.util.Map.of("status", "verified", "email", u.getEmail()));
        }).orElse(ResponseEntity.notFound().build());
    }

}