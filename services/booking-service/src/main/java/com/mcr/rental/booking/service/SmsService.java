package com.mcr.rental.booking.service;

import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

@Service
public class SmsService {

    @Value("${twilio.account-sid:}")
    private String accountSid;

    @Value("${twilio.auth-token:}")
    private String authToken;

    @Value("${twilio.from-number:}")
    private String fromNumber;

    @Value("${twilio.admin-number:+19047186455}")
    private String adminNumber;

    @Value("${twilio.admin-notify-mode:ALL}")
    // ALL = notify on every SMS
    // LIMITED = notify only on refunds/deposits
    // NONE = no admin notifications
    private String adminNotifyMode;

    private boolean enabled = false;

    @PostConstruct
    public void init() {
        if (accountSid != null && !accountSid.isBlank()
                && authToken != null && !authToken.isBlank()) {
            Twilio.init(accountSid, authToken);
            enabled = true;
            System.out.println("[SmsService] Twilio initialized — from: " + fromNumber);
        } else {
            System.out.println("[SmsService] Twilio not configured — SMS disabled");
        }
    }

    public boolean send(String toNumber, String body) {
        if (!enabled) {
            System.out.println("[SmsService] SMS disabled — would have sent to " + toNumber);
            return false;
        }
        if (toNumber == null || toNumber.isBlank()) {
            System.err.println("[SmsService] No phone number provided");
            return false;
        }
        String normalized = normalizePhone(toNumber);
        if (normalized == null) {
            System.err.println("[SmsService] Invalid phone number: " + toNumber);
            return false;
        }
        try {
            Message message = Message.creator(
                new PhoneNumber(normalized),
                new PhoneNumber(fromNumber),
                body
            ).create();
            System.out.println("[SmsService] SMS sent to " + normalized + " SID=" + message.getSid());

            // Notify admin if configured and not sending TO admin
            String adminDigits = adminNumber != null ? adminNumber.replaceAll("[^0-9]", "") : "";
            boolean sendingToAdmin = normalized.equals(adminDigits);
            boolean shouldNotify = !sendingToAdmin
                && adminNumber != null && !adminNumber.isBlank()
                && !"NONE".equalsIgnoreCase(adminNotifyMode);

            if (shouldNotify) {
                try {
                    Message.creator(
                        new PhoneNumber(adminNumber),
                        new PhoneNumber(fromNumber),
                        "[MCR] SMS to " + normalized + ": " + body
                    ).create();
                    System.out.println("[SmsService] Admin notified at " + adminNumber);
                } catch (Exception adminEx) {
                    System.err.println("[SmsService] Admin notification failed: " + adminEx.getMessage());
                }
            }
            return true;
        } catch (Exception e) {
            System.err.println("[SmsService] Failed to send SMS to " + normalized + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Send SMS with admin notification control.
     * @param toNumber recipient
     * @param body message
     * @param important if true, notifies admin even in LIMITED mode
     */
    public boolean send(String toNumber, String body, boolean important) {
        // Temporarily override mode for important messages in LIMITED mode
        if (important && "LIMITED".equalsIgnoreCase(adminNotifyMode)) {
            String savedMode = adminNotifyMode;
            adminNotifyMode = "ALL";
            boolean result = send(toNumber, body);
            adminNotifyMode = savedMode;
            return result;
        }
        return send(toNumber, body);
    }

    private String normalizePhone(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() == 10) return "+1" + digits;
        if (digits.length() == 11 && digits.startsWith("1")) return "+" + digits;
        if (phone.startsWith("+")) return phone;
        return null;
    }
}
