package com.mcr.rental.booking.controller;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Balance;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Transfer;
import com.stripe.model.BalanceTransaction;
import com.stripe.model.BalanceTransactionCollection;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.TransferCreateParams;
import com.stripe.param.BalanceTransactionListParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    @Value("${stripe.secret-key}")
    private String stripeSecretKey;

    @Value("${stripe.connect-account-id:}")
    private String connectAccountId;

    @PostConstruct
    public void init() {
        Stripe.apiKey = stripeSecretKey;
    }


    /**
     * POST /api/payments/create-deposit-hold
     * Creates a Stripe PaymentIntent with capture_method=manual for the security deposit.
     * This authorizes (holds) the amount without charging — released after vehicle return.
     */
    @PostMapping("/create-deposit-hold")
    public ResponseEntity<?> createDepositHold(@RequestBody Map<String, Object> body) {
        try {
            double depositAmount = Double.parseDouble(body.getOrDefault("amount", "100").toString());
            String bookingId     = body.getOrDefault("bookingId", "").toString();

            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount((long) (depositAmount * 100))
                .setCurrency("usd")
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.MANUAL)
                .putMetadata("bookingId", bookingId)
                .putMetadata("type", "SECURITY_DEPOSIT")
                .setAutomaticPaymentMethods(
                    PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                        .setEnabled(true)
                        .build()
                )
                .build();

            PaymentIntent intent = PaymentIntent.create(params);

            return ResponseEntity.ok(Map.of(
                "clientSecret",    intent.getClientSecret(),
                "paymentIntentId", intent.getId(),
                "depositAmount",   depositAmount,
                "type",            "SECURITY_DEPOSIT"
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
    // ── POST /api/payments/create-intent ─────────────────────────────────────
    // Creates a Stripe PaymentIntent — supports card, Apple Pay, Google Pay.
    // Pass cashAmount if guest is paying part in cash (reduces card charge).
    // ─────────────────────────────────────────────────────────────────────────
    @PostMapping("/create-intent")
    public ResponseEntity<?> createPaymentIntent(@RequestBody Map<String, Object> body) {
        try {
            double totalAmount = Double.parseDouble(body.get("amount").toString());
            double cashAmount  = body.containsKey("cashAmount")
                ? Double.parseDouble(body.get("cashAmount").toString()) : 0.0;
            String currency    = body.getOrDefault("currency", "usd").toString();
            String bookingId   = body.getOrDefault("bookingId", "").toString();

            // Card charge = total - cash portion
            double cardAmount = totalAmount - cashAmount;
            if (cardAmount < 0.50) {
                // Stripe minimum is $0.50 — if card portion is less, don't create intent
                return ResponseEntity.ok(Map.of(
                    "status",      "CASH_ONLY",
                    "message",     "Full amount covered by cash payment",
                    "cashAmount",  cashAmount,
                    "cardAmount",  0.0
                ));
            }

            PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount((long) (cardAmount * 100)) // Stripe uses cents
                .setCurrency(currency)
                .putMetadata("bookingId",  bookingId)
                .putMetadata("totalAmount", String.valueOf(totalAmount))
                .putMetadata("cashAmount",  String.valueOf(cashAmount))
                .putMetadata("cardAmount",  String.valueOf(cardAmount))
                // AutomaticPaymentMethods enables card, Apple Pay, Google Pay automatically
                .setAutomaticPaymentMethods(
                    PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                        .setEnabled(true)
                        .build()
                );

            PaymentIntent intent = PaymentIntent.create(builder.build());

            return ResponseEntity.ok(Map.of(
                "clientSecret",    intent.getClientSecret(),
                "paymentIntentId", intent.getId(),
                "totalAmount",     totalAmount,
                "cashAmount",      cashAmount,
                "cardAmount",      cardAmount,
                "currency",        currency,
                "message",         cashAmount > 0
                    ? String.format("Pay $%.2f by card/Apple Pay. Cash portion ($%.2f) pending admin approval.", cardAmount, cashAmount)
                    : String.format("Pay $%.2f by card, Apple Pay, or Google Pay.", cardAmount)
            ));
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST /api/payments/payout ─────────────────────────────────────────────
    @PostMapping("/payout")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('DELEGATE_FINANCIAL')")
    public ResponseEntity<?> createPayout(@RequestBody Map<String, Object> body) {
        if (connectAccountId == null || connectAccountId.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Stripe Connect account ID not configured."
            ));
        }
        try {
            double amount   = Double.parseDouble(body.get("amount").toString());
            String currency = body.getOrDefault("currency", "usd").toString();
            String note     = body.getOrDefault("note", "Manual payout").toString();

            TransferCreateParams params = TransferCreateParams.builder()
                .setAmount((long) (amount * 100))
                .setCurrency(currency)
                .setDestination(connectAccountId)
                .putMetadata("note", note)
                .build();

            Transfer transfer = Transfer.create(params);

            return ResponseEntity.ok(Map.of(
                "transferId",  transfer.getId(),
                "amount",      amount,
                "currency",    currency,
                "status",      "created",
                "destination", transfer.getDestination(),
                "created",     transfer.getCreated()
            ));
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── GET /api/payments/history ─────────────────────────────────────────────
    @GetMapping("/history")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('DELEGATE_FINANCIAL')")
    public ResponseEntity<?> getPaymentHistory() {
        try {
            BalanceTransactionListParams params = BalanceTransactionListParams.builder()
                .setLimit(50L).build();
            BalanceTransactionCollection transactions = BalanceTransaction.list(params);

            List<Map<String, Object>> results = new ArrayList<>();
            for (BalanceTransaction tx : transactions.getData()) {
                results.add(Map.of(
                    "id",          tx.getId(),
                    "amount",      tx.getAmount() / 100.0,
                    "currency",    tx.getCurrency(),
                    "type",        tx.getType(),
                    "status",      tx.getStatus(),
                    "created",     tx.getCreated(),
                    "description", tx.getDescription() != null ? tx.getDescription() : ""
                ));
            }
            return ResponseEntity.ok(results);
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    // ── GET /api/payments/balance ─────────────────────────────────────────────
    @GetMapping("/balance")
    @PreAuthorize("hasAuthority('ADMIN') or hasAuthority('DELEGATE_FINANCIAL')")
    public ResponseEntity<?> getBalance() {
        try {
            Balance balance = Balance.retrieve();

            List<Map<String, Object>> available = new ArrayList<>();
            balance.getAvailable().forEach(fund -> available.add(Map.of(
                "amount",   fund.getAmount() / 100.0,
                "currency", fund.getCurrency()
            )));

            List<Map<String, Object>> pending = new ArrayList<>();
            balance.getPending().forEach(fund -> pending.add(Map.of(
                "amount",   fund.getAmount() / 100.0,
                "currency", fund.getCurrency()
            )));

            return ResponseEntity.ok(Map.of("available", available, "pending", pending));
        } catch (StripeException e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}
