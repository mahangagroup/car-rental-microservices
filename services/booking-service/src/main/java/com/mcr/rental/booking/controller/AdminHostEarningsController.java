package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.HostEarningService;
import com.stripe.exception.StripeException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/admin/host-earnings")
public class AdminHostEarningsController {

    private final HostEarningService svc;

    public AdminHostEarningsController(HostEarningService svc) {
        this.svc = svc;
    }

    private static boolean admin(String role) {
        return role != null && role.toUpperCase().contains("ADMIN");
    }

    private static ResponseEntity<?> deny() {
        return ResponseEntity.status(403).body(Map.of("error", "Admin only"));
    }

    private static ResponseEntity<?> err(Exception e) {
        int code = (e instanceof IllegalStateException || e instanceof IllegalArgumentException) ? 400 : 500;
        String msg = e instanceof StripeException ? "Stripe: " + e.getMessage() : String.valueOf(e.getMessage());
        return ResponseEntity.status(code).body(Map.of("error", msg));
    }

    @GetMapping("")
    public ResponseEntity<?> list(@RequestHeader(value = "X-User-Role", required = false) String role,
                                  @RequestParam(value = "status", required = false) String status,
                                  @RequestParam(value = "hostId", required = false) String hostId) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.list(status, hostId));
        } catch (Exception e) {
            return err(e);
        }
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.summary());
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/sync")
    public ResponseEntity<?> sync(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.sync());
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/adjust-fee")
    public ResponseEntity<?> adjustFee(@RequestHeader(value = "X-User-Role", required = false) String role,
                                       @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.setFee(String.valueOf(body.get("earningId")), Double.parseDouble(String.valueOf(body.get("stripeFee"))));
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/mark-paid")
    public ResponseEntity<?> markPaid(@RequestHeader(value = "X-User-Role", required = false) String role,
                                      @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            List<String> ids = new ArrayList<>();
            for (Object o : (List<Object>) body.get("earningIds")) ids.add(String.valueOf(o));
            Object ref = body.get("reference");
            int n = svc.markPaid(ids, "MANUAL", ref == null ? null : ref.toString());
            return ResponseEntity.ok(Map.of("marked", n));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/pay")
    public ResponseEntity<?> pay(@RequestHeader(value = "X-User-Role", required = false) String role,
                                 @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.payHost(String.valueOf(body.get("hostId"))));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/onboarding-link")
    public ResponseEntity<?> onboardingLink(@RequestHeader(value = "X-User-Role", required = false) String role,
                                            @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            Object email = body.get("email");
            String url = svc.onboardingLink(String.valueOf(body.get("hostId")), email == null ? null : email.toString());
            return ResponseEntity.ok(Map.of("url", url));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/service")
    public ResponseEntity<?> service(@RequestHeader(value = "X-User-Role", required = false) String role,
                                     @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            String hostId = String.valueOf(body.get("hostId"));
            String action = String.valueOf(body.get("action"));
            if ("APPROVE".equals(action)) svc.decideFullService(hostId, true);
            else if ("DECLINE".equals(action)) svc.decideFullService(hostId, false);
            else if ("END".equals(action)) svc.endFullService(hostId);
            else throw new IllegalArgumentException("Unknown action");
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/account")
    public ResponseEntity<?> account(@RequestHeader(value = "X-User-Role", required = false) String role,
                                     @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            Object acct = body.get("stripeAccountId");
            Object rate = body.get("commissionRate");
            Double r = (rate == null || rate.toString().isBlank()) ? null : Double.parseDouble(rate.toString());
            svc.saveAccount(String.valueOf(body.get("hostId")), acct == null ? null : acct.toString(), r);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }
}
