package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.HostEarningService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/** Host-facing money endpoints. The caller must be an APPROVED host, verified against auth-service. */
@RestController
@RequestMapping("/api/bookings/host")
public class HostEarningsController {

    private final HostEarningService svc;
    private final RestTemplate rest = new RestTemplate();
    private final String authUrl;

    public HostEarningsController(HostEarningService svc,
                                  @Value("${auth.service.url:http://auth-service.railway.internal:80}") String authUrl) {
        this.svc = svc;
        this.authUrl = authUrl;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> resolveHost(String auth, String userId, String role) {
        try {
            HttpHeaders h = new HttpHeaders();
            if (auth != null) h.set("Authorization", auth);
            if (userId != null) h.set("X-User-Id", userId);
            if (role != null) h.set("X-User-Role", role);
            ResponseEntity<Map> r = rest.exchange(authUrl + "/api/auth/hosts/me", HttpMethod.GET,
                    new HttpEntity<>(h), Map.class);
            Map<String, Object> body = r.getBody();
            if (body == null || body.get("id") == null) return null;
            if (!"APPROVED".equals(String.valueOf(body.get("status")))) return null;
            return body;
        } catch (Exception e) {
            return null;
        }
    }

    private static ResponseEntity<?> notHost() {
        return ResponseEntity.status(403).body(Map.of("error", "Approved hosts only"));
    }

    @GetMapping("/earnings")
    public ResponseEntity<?> earnings(@RequestHeader(value = "Authorization", required = false) String auth,
                                      @RequestHeader(value = "X-User-Id", required = false) String userId,
                                      @RequestHeader(value = "X-User-Role", required = false) String role) {
        Map<String, Object> host = resolveHost(auth, userId, role);
        if (host == null) return notHost();
        try {
            return ResponseEntity.ok(svc.hostSummary(String.valueOf(host.get("id"))));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/{hostId}/statement")
    public ResponseEntity<?> bookings(@PathVariable("hostId") String hostId,
                                      @RequestHeader(value = "Authorization", required = false) String auth,
                                      @RequestHeader(value = "X-User-Id", required = false) String userId,
                                      @RequestHeader(value = "X-User-Role", required = false) String role) {
        Map<String, Object> host = resolveHost(auth, userId, role);
        if (host == null || !hostId.equals(String.valueOf(host.get("id")))) return notHost();
        try {
            return ResponseEntity.ok(svc.hostBookings(hostId));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }

    @PostMapping("/service-request")
    public ResponseEntity<?> serviceRequest(@RequestHeader(value = "Authorization", required = false) String auth,
                                            @RequestHeader(value = "X-User-Id", required = false) String userId,
                                            @RequestHeader(value = "X-User-Role", required = false) String role) {
        Map<String, Object> host = resolveHost(auth, userId, role);
        if (host == null) return notHost();
        try {
            svc.requestFullService(String.valueOf(host.get("id")));
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(400).body(Map.of("error", String.valueOf(e.getMessage())));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }

    @PostMapping("/payout-setup")
    public ResponseEntity<?> payoutSetup(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestHeader(value = "X-User-Id", required = false) String userId,
                                         @RequestHeader(value = "X-User-Role", required = false) String role) {
        Map<String, Object> host = resolveHost(auth, userId, role);
        if (host == null) return notHost();
        try {
            Object email = host.get("email");
            String url = svc.onboardingLink(String.valueOf(host.get("id")), email == null ? null : email.toString());
            return ResponseEntity.ok(Map.of("url", url));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }
}
