package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.CollectionsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/collections")
public class AdminCollectionsController {

    private final CollectionsService svc;

    public AdminCollectionsController(CollectionsService svc) {
        this.svc = svc;
    }

    private static boolean admin(String role) {
        return role != null && role.toUpperCase().contains("ADMIN");
    }

    private static ResponseEntity<?> deny() {
        return ResponseEntity.status(403).body(Map.of("error", "Admin only"));
    }

    private static ResponseEntity<?> err(Exception e) {
        int code = (e instanceof IllegalStateException || e instanceof IllegalArgumentException
                || e instanceof java.time.format.DateTimeParseException) ? 400 : 500;
        return ResponseEntity.status(code).body(Map.of("error", String.valueOf(e.getMessage())));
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

    @GetMapping("/{bookingId}/events")
    public ResponseEntity<?> events(@RequestHeader(value = "X-User-Role", required = false) String role,
                                    @PathVariable("bookingId") String bookingId) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.eventsFor(bookingId));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/remind")
    public ResponseEntity<?> remind(@RequestHeader(value = "X-User-Role", required = false) String role,
                                    @RequestHeader(value = "X-User-Id", required = false) String uid,
                                    @PathVariable("bookingId") String bookingId) {
        if (!admin(role)) return deny();
        try {
            svc.remindNow(bookingId, uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/note")
    public ResponseEntity<?> note(@RequestHeader(value = "X-User-Role", required = false) String role,
                                  @RequestHeader(value = "X-User-Id", required = false) String uid,
                                  @PathVariable("bookingId") String bookingId,
                                  @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            svc.addNote(bookingId, String.valueOf(body.get("note")), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/promise")
    public ResponseEntity<?> promise(@RequestHeader(value = "X-User-Role", required = false) String role,
                                     @RequestHeader(value = "X-User-Id", required = false) String uid,
                                     @PathVariable("bookingId") String bookingId,
                                     @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            Object note = body.get("note");
            svc.setPromise(bookingId, String.valueOf(body.get("date")), note == null ? null : note.toString(), uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/clear-promise")
    public ResponseEntity<?> clearPromise(@RequestHeader(value = "X-User-Role", required = false) String role,
                                          @RequestHeader(value = "X-User-Id", required = false) String uid,
                                          @PathVariable("bookingId") String bookingId) {
        if (!admin(role)) return deny();
        try {
            svc.clearPromise(bookingId, uid);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/run")
    public ResponseEntity<?> run(@RequestHeader(value = "X-User-Role", required = false) String role) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(svc.runLadder(false));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/invoice")
    public ResponseEntity<?> invoice(@RequestHeader(value = "X-User-Role", required = false) String role,
                                     @RequestHeader(value = "X-User-Id", required = false) String uid,
                                     @PathVariable("bookingId") String bookingId,
                                     @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            double amount = Double.parseDouble(String.valueOf(body.get("amount")));
            Object note = body.get("note");
            return ResponseEntity.ok(svc.createInvoice(bookingId, amount, note == null ? null : note.toString(), uid));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/record-payment")
    public ResponseEntity<?> recordPayment(@RequestHeader(value = "X-User-Role", required = false) String role,
                                           @RequestHeader(value = "X-User-Id", required = false) String uid,
                                           @PathVariable("bookingId") String bookingId,
                                           @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            double amount = Double.parseDouble(String.valueOf(body.get("amount")));
            Object method = body.get("method");
            Object ref = body.get("reference");
            String source = (method == null ? "manual" : method.toString())
                    + (ref == null || ref.toString().isBlank() ? "" : ", ref " + ref);
            return ResponseEntity.ok(Map.of("message", svc.applyPayment(bookingId, amount, source, uid)));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/link-invoice")
    public ResponseEntity<?> linkInvoice(@RequestHeader(value = "X-User-Role", required = false) String role,
                                         @RequestHeader(value = "X-User-Id", required = false) String uid,
                                         @PathVariable("bookingId") String bookingId,
                                         @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(Map.of("message", svc.linkInvoice(bookingId, String.valueOf(body.get("invoiceId")), uid)));
        } catch (Exception e) {
            return err(e);
        }
    }

    @PostMapping("/{bookingId}/phone")
    public ResponseEntity<?> phone(@RequestHeader(value = "X-User-Role", required = false) String role,
                                   @RequestHeader(value = "X-User-Id", required = false) String uid,
                                   @RequestHeader(value = "Authorization", required = false) String auth,
                                   @PathVariable("bookingId") String bookingId,
                                   @RequestBody Map<String, Object> body) {
        if (!admin(role)) return deny();
        try {
            return ResponseEntity.ok(Map.of("phone", svc.updatePhone(bookingId, String.valueOf(body.get("phone")), uid, auth, role)));
        } catch (Exception e) {
            return err(e);
        }
    }
}
