package com.mcr.rental.auth.controller;

import com.mcr.rental.auth.service.EmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/support")
public class SupportController {

    private final EmailService emailService;

    public SupportController(EmailService emailService) {
        this.emailService = emailService;
    }

    @PostMapping("/escalate")
    public ResponseEntity<?> escalate(@RequestBody Map<String, String> body) {
        String customerName  = body.getOrDefault("customerName", "Unknown");
        String customerPhone = body.getOrDefault("customerPhone", "Not provided");
        String customerEmail = body.getOrDefault("customerEmail", "Not provided");
        String issue         = body.getOrDefault("issue", "Not specified");
        String conversation  = body.getOrDefault("conversation", "");
        String userId        = body.getOrDefault("userId", "guest");

        emailService.sendAgentEscalationEmail(
            customerName, customerPhone, customerEmail, issue, conversation, userId
        );

        return ResponseEntity.ok(Map.of("status", "escalated"));
    }
}