package com.mcr.rental.booking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Places an outbound phone call through Twilio (reuses the SMS credentials). */
@Service
public class VoiceCallService {

    @Value("${twilio.account-sid::}")
    private String accountSid;

    @Value("${twilio.auth-token::}")
    private String authToken;

    @Value("${twilio.from-number::}")
    private String fromNumber;

    private final HttpClient http = HttpClient.newHttpClient();

    public static String e164(String phone) {
        if (phone == null) return null;
        String d = phone.replaceAll("[^0-9]", "");
        if (d.length() == 10) return "+1" + d;
        if (d.length() == 11 && d.startsWith("1")) return "+" + d;
        return d.isEmpty() ? null : "+" + d;
    }

    /** Returns true if Twilio accepted the call. */
    public boolean call(String to, String twiml) {
        try {
            String num = e164(to);
            if (num == null || accountSid.isBlank() || authToken.isBlank() || fromNumber.isBlank()) return false;
            String form = "To=" + enc(num) + "&From=" + enc(fromNumber) + "&Twiml=" + enc(twiml);
            String auth = Base64.getEncoder().encodeToString(
                (accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Calls.json"))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 == 2) return true;
            System.err.println("[VoiceCall] Twilio " + resp.statusCode() + ": " + resp.body());
            return false;
        } catch (Exception e) {
            System.err.println("[VoiceCall] failed: " + e.getMessage());
            return false;
        }
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
}
