package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.TripCityTrackerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/tripcity")
public class AdminTripCityController {

    private final TripCityTrackerService svc;

    public AdminTripCityController(TripCityTrackerService svc) {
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
        return ResponseEntity.status(code).body(Map.of("error", String.valueOf(e.getMessage())));
    }

    private static String s(Map<String, Object> body, String key) {
        Object v = body == null ? null : body.get(key);
        return v == null ? null : v.toString();
    }

    @GetMapping("")
    public ResponseEntity<?> list(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.rows());
        } catch (Exception e) {
            return err(e);
        }
    }

    @GetMapping("/{tripId}/events")
    public ResponseEntity<?> events(@RequestHeader(value = "X-User-Role", required = false) String role,
                                    @PathVariable("tripId") String tripId) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.eventsFor(tripId));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("")
    public ResponseEntity<?> add(@RequestHeader(value = "X-User-Role", required = false) String role,
                                 @RequestHeader(value = "X-User-Id", required = false) String uid,
                                 @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.addTrip(s(body, "tripId"), s(body, "name"), s(body, "phone"), s(body, "vehicle"), s(body, "end"), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{tripId}/id")
    public ResponseEntity<?> changeId(@RequestHeader(value = "X-User-Role", required = false) String role,
                                      @RequestHeader(value = "X-User-Id", required = false) String uid,
                                      @PathVariable("tripId") String tripId,
                                      @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.setTripId(tripId, s(body, "newId"), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{tripId}/phone")
    public ResponseEntity<?> phone(@RequestHeader(value = "X-User-Role", required = false) String role,
                                   @RequestHeader(value = "X-User-Id", required = false) String uid,
                                   @PathVariable("tripId") String tripId,
                                   @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.setPhone(tripId, s(body, "phone"), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{tripId}/end")
    public ResponseEntity<?> end(@RequestHeader(value = "X-User-Role", required = false) String role,
                                 @RequestHeader(value = "X-User-Id", required = false) String uid,
                                 @PathVariable("tripId") String tripId,
                                 @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.setEnd(tripId, s(body, "end"), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{tripId}/note")
    public ResponseEntity<?> note(@RequestHeader(value = "X-User-Role", required = false) String role,
                                  @RequestHeader(value = "X-User-Id", required = false) String uid,
                                  @PathVariable("tripId") String tripId,
                                  @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.addNote(tripId, s(body, "note"), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{tripId}/returned")
    public ResponseEntity<?> returned(@RequestHeader(value = "X-User-Role", required = false) String role,
                                      @RequestHeader(value = "X-User-Id", required = false) String uid,
                                      @PathVariable("tripId") String tripId) {
        if (!admin(role)) return deny();
        try {
            svc.markReturned(tripId, uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{tripId}/remind")
    public ResponseEntity<?> remind(@RequestHeader(value = "X-User-Role", required = false) String role,
                                    @RequestHeader(value = "X-User-Id", required = false) String uid,
                                    @PathVariable("tripId") String tripId) {
        if (!admin(role)) return deny();
        try {
            svc.remindNow(tripId, uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/run")
    public ResponseEntity<?> run(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.runReminders());
        } catch (Exception e) {
            return err(e);
        }
    }
}
