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
    public ResponseEntity<?> verifyEmail(@RequestParam String token) {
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

    // ── POST /api/auth/refresh ────────────────────────────────────────────
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody Map<String, String> body) {
        String token = body.get("refreshToken");
        if (token == null || !jwtUtil.validateToken(token)) {
            return ResponseEntity.status(401).body(Map.of("error", "invalid refresh token"));
        }
        var claims     = jwtUtil.parseToken(token).getBody();
        String subject = claims.getSubject();
        String access  = jwtUtil.generateAccessToken(subject, Map.of("userId", subject));
        return ResponseEntity.ok(Map.of("accessToken", access));
    }

    // ── GET /api/auth/admin/users — list all users (admin) ───────────────
    @GetMapping("/admin/users")
    public ResponseEntity<?> getAllUsers() {
        return ResponseEntity.ok(userRepository.findAll().stream().map(u -> {
            java.util.HashMap<String, Object> m = new java.util.HashMap<>();
            m.put("id",                u.getId());
            m.put("email",             u.getEmail()      != null ? u.getEmail()      : "");
            m.put("name",              u.getName()       != null ? u.getName()       : "");
            m.put("phone",             u.getPhone()      != null ? u.getPhone()      : "");
            m.put("riskBucket",        u.getRiskBucket() != null ? u.getRiskBucket() : "LOW");
            m.put("riskScore",         u.getRiskScore());
            m.put("depositAmount",     u.getDepositAmount());
            m.put("bookingRestricted", u.isBookingRestricted());
            m.put("emailVerified",     u.isEmailVerified());
            m.put("dlStatus",          u.getDlStatus()   != null ? u.getDlStatus()   : "NONE");
            m.put("dlValid",           u.isDlValid());
            return m;
        }).toList());
    }

    // ── GET /api/auth/admin/users/{userId} — get single user ─────────────
    // Used internally by booking-service UserClient to get customer name/email/phone
    @GetMapping("/admin/users/{userId}")
    public ResponseEntity<?> getUserById(@PathVariable("userId") String userId) {
        return userRepository.findById(userId)
            .map(u -> ResponseEntity.ok(Map.<String, Object>of(
                "id",           u.getId(),
                "email",        u.getEmail()     != null ? u.getEmail()     : "",
                "name",         u.getName()      != null ? u.getName()      : "",
                "phone",        u.getPhone()     != null ? u.getPhone()     : "",
                "dlStatus",     u.getDlStatus()   != null ? u.getDlStatus()   : "NONE",
                "dlPhotoUrl",   u.getDlPhotoUrl() != null ? u.getDlPhotoUrl() : "",
                "dlApprovedAt", u.getDlApprovedAt() != null ? u.getDlApprovedAt().toString() : "",
                "dlExpiresAt",  u.getDlExpiresAt()  != null ? u.getDlExpiresAt().toString()  : "",
                "dlValid",      u.isDlValid()
            )))
            .orElse(ResponseEntity.notFound().build());
    }

    // ── GET /api/auth/users/me/dl-status — customer checks their own DL ──
    @GetMapping("/users/me/dl-status")
    public ResponseEntity<?> getMyDlStatus(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "X-User-Id header required"));
        return userRepository.findById(userId)
            .map(u -> ResponseEntity.ok(Map.<String, Object>of(
                "dlStatus",     u.getDlStatus()   != null ? u.getDlStatus()   : "NONE",
                "dlPhotoUrl",   u.getDlPhotoUrl() != null ? u.getDlPhotoUrl() : "",
                "dlExpiresAt",  u.getDlExpiresAt()  != null ? u.getDlExpiresAt().toString()  : "",
                "dlApprovedAt", u.getDlApprovedAt() != null ? u.getDlApprovedAt().toString() : "",
                "dlValid",      u.isDlValid()
            )))
            .orElse(ResponseEntity.notFound().build());
    }

    // ── POST /api/auth/users/me/dl-upload — customer saves DL URL ────────
    // Called after booking-service uploads photo to S3 and gets back the URL
    @PostMapping("/users/me/dl-upload")
    public ResponseEntity<?> saveDlUrl(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody Map<String, String> body) {
        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "X-User-Id header required"));

        String photoUrl   = body.get("dlPhotoUrl");
        String expiresStr = body.get("dlExpiresAt");

        if (photoUrl == null || photoUrl.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "dlPhotoUrl required"));

        return userRepository.findById(userId).map(u -> {
            u.setDlPhotoUrl(photoUrl);
            u.setDlStatus("PENDING_REVIEW");
            u.setDlUploadedAt(Instant.now());
            u.setDlApprovedAt(null);
            u.setDlApprovedBy(null);
            u.setDlRejectionReason(null);
            if (expiresStr != null && !expiresStr.isBlank()) {
                try { u.setDlExpiresAt(Instant.parse(expiresStr)); }
                catch (Exception ignored) {}
            }
            userRepository.save(u);
            return ResponseEntity.ok(Map.of(
                "status", "PENDING_REVIEW",
                "message", "DL submitted for review"
            ));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── POST /api/auth/admin/users/{userId}/dl-approve ────────────────────
    @PostMapping("/admin/users/{userId}/dl-approve")
    public ResponseEntity<?> approveDl(
            @PathVariable("userId") String userId,
            @RequestHeader(value = "X-User-Id", required = false) String adminId) {
        return userRepository.findById(userId).map(u -> {
            u.setDlStatus("APPROVED");
            u.setDlApprovedBy(adminId);
            u.setDlApprovedAt(Instant.now());
            u.setDlRejectionReason(null);
            userRepository.save(u);
            return ResponseEntity.ok(Map.of("status", "APPROVED"));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── POST /api/auth/admin/users/{userId}/dl-reject ─────────────────────
    @PostMapping("/admin/users/{userId}/dl-reject")
    public ResponseEntity<?> rejectDl(
            @PathVariable("userId") String userId,
            @RequestHeader(value = "X-User-Id", required = false) String adminId,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null
            ? body.getOrDefault("reason", "DL not accepted")
            : "DL not accepted";
        return userRepository.findById(userId).map(u -> {
            u.setDlStatus("REJECTED");
            u.setDlRejectionReason(reason);
            u.setDlApprovedAt(null);
            userRepository.save(u);
            return ResponseEntity.ok(Map.of("status", "REJECTED", "reason", reason));
        }).orElse(ResponseEntity.notFound().build());
    }
}
