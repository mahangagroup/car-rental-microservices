package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.model.CashPayment;
import com.mcr.rental.booking.repo.CashPaymentRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * CashPaymentController
 *
 * Guest endpoints:
 *   POST /api/payments/cash/submit        — guest submits cash payment claim
 *   GET  /api/payments/cash/booking/{id}  — guest views cash payments for their booking
 *
 * Admin/Delegate endpoints:
 *   GET  /api/payments/cash/pending       — list all pending cash payments
 *   POST /api/payments/cash/{id}/approve  — approve cash payment
 *   POST /api/payments/cash/{id}/reject   — reject cash payment
 *
 * Mixed payment (cash + card) flow:
 *   1. Guest submits cash portion via POST /api/payments/cash/submit
 *   2. Guest pays card portion via POST /api/payments/create-intent (existing)
 *   3. Admin approves cash via POST /api/payments/cash/{id}/approve
 *   4. GET /api/payments/cash/booking/{id} shows full payment breakdown
 */
@RestController
@RequestMapping("/api/payments/cash")
public class CashPaymentController {

    private final CashPaymentRepository repo;

    public CashPaymentController(CashPaymentRepository repo) {
        this.repo = repo;
    }

    // ── Guest: Submit cash payment ────────────────────────────────────────────

    /**
     * POST /api/payments/cash/submit
     * Guest claims they are paying X amount in cash.
     * Creates a PENDING cash payment record for admin to approve.
     *
     * Body: { bookingId, amount, purpose, notes }
     */
    @PostMapping("/submit")
    public ResponseEntity<?> submit(
            @RequestHeader(value = "X-User-Id",   required = false) String userId,
            @RequestBody Map<String, Object> body) {

        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Not authenticated"));

        String bookingId = body.getOrDefault("bookingId", "").toString();
        String purpose   = body.getOrDefault("purpose", "PARTIAL").toString();
        String notes     = body.getOrDefault("notes", "").toString();

        double amount;
        try {
            amount = Double.parseDouble(body.get("amount").toString());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid amount"));
        }

        if (amount <= 0)
            return ResponseEntity.badRequest().body(Map.of("error", "Amount must be greater than 0"));
        if (bookingId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "bookingId is required"));

        CashPayment payment = new CashPayment();
        payment.setBookingId(bookingId);
        payment.setUserId(userId);
        payment.setAmount(amount);
        payment.setPurpose(purpose);
        payment.setNotes(notes);

        CashPayment saved = repo.save(payment);

        System.out.println("[CashPayment] Guest " + userId + " submitted $" + amount +
                           " cash for booking " + bookingId + " — pending approval");

        return ResponseEntity.ok(Map.of(
            "cashPaymentId", saved.getId(),
            "status",        "PENDING",
            "amount",        amount,
            "message",       "Cash payment submitted. Pending admin approval. " +
                             "You can also pay the remaining balance by card or Apple Pay."
        ));
    }

    // ── Guest: View cash payments for booking ─────────────────────────────────

    /**
     * GET /api/payments/cash/booking/{bookingId}
     * Returns all cash payments for a booking with approval status.
     */
    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<?> getByBooking(
            @PathVariable("bookingId") String bookingId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        if (userId == null || userId.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Not authenticated"));

        List<CashPayment> payments = repo.findByBookingId(bookingId);

        double totalApproved = payments.stream()
            .filter(p -> "APPROVED".equals(p.getStatus()))
            .mapToDouble(CashPayment::getAmount).sum();

        double totalPending = payments.stream()
            .filter(p -> "PENDING".equals(p.getStatus()))
            .mapToDouble(CashPayment::getAmount).sum();

        return ResponseEntity.ok(Map.of(
            "payments",      payments,
            "totalApproved", totalApproved,
            "totalPending",  totalPending,
            "summary",       buildSummary(payments)
        ));
    }

    // ── Admin/Delegate: List pending cash payments ────────────────────────────

    /**
     * GET /api/payments/cash/pending
     * Admin sees all cash payments awaiting approval.
     */
    @GetMapping("/pending")
    public ResponseEntity<?> pending(
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdminOrFinancial(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin or Financial Delegate required"));

        List<CashPayment> pending = repo.findByStatus("PENDING");
        return ResponseEntity.ok(Map.of(
            "pending", pending,
            "count",   pending.size()
        ));
    }

    /**
     * GET /api/payments/cash/all
     * Admin sees all cash payments (pending + approved + rejected).
     */
    @GetMapping("/all")
    public ResponseEntity<?> all(
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        if (!isAdminOrFinancial(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin or Financial Delegate required"));

        return ResponseEntity.ok(repo.findAll());
    }

    // ── Admin/Delegate: Approve cash payment ─────────────────────────────────

    /**
     * POST /api/payments/cash/{id}/approve
     * Admin confirms cash was received in hand.
     *
     * Body: { approvalNotes } (optional)
     */
    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approve(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Id",   required = false) String adminId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody(required = false) Map<String, String> body) {

        if (!isAdminOrFinancial(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin or Financial Delegate required"));

        return repo.findById(id).map(payment -> {
            if ("APPROVED".equals(payment.getStatus()))
                return ResponseEntity.badRequest().body(Map.of("error", "Already approved"));

            payment.setStatus("APPROVED");
            payment.setApprovedBy(adminId);
            payment.setApprovedAt(Instant.now());
            payment.setUpdatedAt(Instant.now());

            if (body != null && body.containsKey("approvalNotes"))
                payment.setApprovalNotes(body.get("approvalNotes"));

            repo.save(payment);

            System.out.println("[CashPayment] APPROVED $" + payment.getAmount() +
                               " for booking " + payment.getBookingId() +
                               " by admin " + adminId);

            return ResponseEntity.ok(Map.of(
                "status",      "APPROVED",
                "amount",      payment.getAmount(),
                "bookingId",   payment.getBookingId(),
                "approvedAt",  payment.getApprovedAt().toString(),
                "message",     "$" + payment.getAmount() + " cash payment approved"
            ));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── Admin/Delegate: Reject cash payment ──────────────────────────────────

    /**
     * POST /api/payments/cash/{id}/reject
     * Admin rejects cash payment (e.g. wrong amount, never received).
     *
     * Body: { rejectionReason }
     */
    @PostMapping("/{id}/reject")
    public ResponseEntity<?> reject(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-User-Id",   required = false) String adminId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestBody(required = false) Map<String, String> body) {

        if (!isAdminOrFinancial(role))
            return ResponseEntity.status(403).body(Map.of("error", "Admin or Financial Delegate required"));

        return repo.findById(id).map(payment -> {
            payment.setStatus("REJECTED");
            payment.setRejectedBy(adminId);
            payment.setRejectedAt(Instant.now());
            payment.setUpdatedAt(Instant.now());

            if (body != null && body.containsKey("rejectionReason"))
                payment.setRejectionReason(body.get("rejectionReason"));

            repo.save(payment);

            System.out.println("[CashPayment] REJECTED $" + payment.getAmount() +
                               " for booking " + payment.getBookingId());

            return ResponseEntity.ok(Map.of(
                "status",    "REJECTED",
                "bookingId", payment.getBookingId(),
                "message",   "Cash payment rejected"
            ));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── Helper: Build payment summary ─────────────────────────────────────────
    private List<Map<String, Object>> buildSummary(List<CashPayment> payments) {
        return payments.stream().map(p -> Map.<String, Object>of(
            "id",       p.getId(),
            "amount",   p.getAmount(),
            "status",   p.getStatus(),
            "purpose",  p.getPurpose() != null ? p.getPurpose() : "",
            "notes",    p.getNotes()   != null ? p.getNotes()   : "",
            "approvedAt", p.getApprovedAt() != null ? p.getApprovedAt().toString() : "",
            "approvalNotes", p.getApprovalNotes() != null ? p.getApprovalNotes() : ""
        )).toList();
    }

    private boolean isAdminOrFinancial(String role) {
        return "ADMIN".equals(role) || "DELEGATE_FINANCIAL".equals(role) ||
               "DELEGATE_MANAGER".equals(role);
    }
}
