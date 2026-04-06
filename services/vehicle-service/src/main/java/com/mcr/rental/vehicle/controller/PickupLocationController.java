package com.mcr.rental.vehicle.controller;

import com.mcr.rental.vehicle.model.PickupLocation;
import com.mcr.rental.vehicle.repo.PickupLocationRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/vehicles/pickup-locations")
public class PickupLocationController {

    private final PickupLocationRepository repo;

    public PickupLocationController(PickupLocationRepository repo) {
        this.repo = repo;
    }

    // Seed default pickup locations on first startup
    @PostConstruct
    public void seedDefaults() {
        if (repo.count() > 0) return;

        List<PickupLocation> defaults = List.of(
            // Home base — no fee
            build("MCR Home Base — Prosper",
                "900 S Preston Rd, Prosper, TX 75078",
                33.2368, -96.8034, true, false, 0, 0.0,
                "Free pickup at home base"),

            // Airport & hotel locations — with configurable fee
            build("Dallas Love Field Airport",
                "8008 Herb Kelleher Way, Dallas, TX 75235",
                32.8473, -96.8518, false, false, 0, 25.0, null),

            build("Dallas/Fort Worth International Airport",
                "2400 Aviation Dr, DFW Airport, TX 75261",
                32.8998, -97.0403, false, false, 0, 25.0, null),

            build("Hampton Inn & Suites Dallas-DFW Airport North-Grapevine",
                "2200 Bass Pro Dr, Grapevine, TX 76051",
                32.9612, -97.0789, false, false, 0, 20.0, null),

            build("Embassy Suites by Hilton Dallas DFW Airport North",
                "2401 Bass Pro Dr, Grapevine, TX 76051",
                32.9621, -97.0801, false, false, 0, 20.0, null),

            build("Aloft Las Colinas",
                "122 E John Carpenter Fwy, Irving, TX 75062",
                32.8671, -96.9456, false, false, 0, 20.0, null),

            build("Hilton DFW Lakes Executive Conference Center",
                "1800 Highway 26 E, Grapevine, TX 76051",
                32.9398, -97.0712, false, false, 0, 20.0, null),

            build("Four Points by Sheraton Dallas Fort Worth Airport North",
                "4441 W Airport Fwy, Irving, TX 75062",
                32.8698, -97.0123, false, false, 0, 20.0, null),

            build("Tru by Hilton Coppell DFW Airport North",
                "820 S Denton Tap Rd, Coppell, TX 75019",
                32.9598, -97.0134, false, false, 0, 20.0, null),

            // Delivery — bring to customer
            build("Bring the Car to Me (Up to 15 miles)",
                "900 S Preston Rd, Prosper, TX 75078",
                33.2368, -96.8034, false, true, 15, 35.0,
                "Delivery within 15 miles of Prosper. Additional fee applies.")
        );

        repo.saveAll(defaults);
    }

    private PickupLocation build(String name, String address, double lat, double lng,
                                  boolean homeBase, boolean delivery, int radius,
                                  double fee, String notes) {
        PickupLocation l = new PickupLocation();
        l.setName(name);
        l.setAddress(address);
        l.setLatitude(lat);
        l.setLongitude(lng);
        l.setActive(true);
        l.setHomeBase(homeBase);
        l.setDelivery(delivery);
        l.setDeliveryRadius(radius);
        l.setPickupFee(fee);
        l.setNotes(notes);
        return l;
    }

    // GET /api/vehicles/pickup-locations — all active
    @GetMapping
    public List<PickupLocation> list() {
        return repo.findByActiveTrue();
    }

    // GET /api/vehicles/pickup-locations/all — admin: all including inactive
    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<PickupLocation> listAll() {
        return repo.findAll();
    }

    // GET /api/vehicles/pickup-locations/{id}
    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable("id") String id) {
        return repo.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    // POST /api/vehicles/pickup-locations — admin add new location
    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> create(@RequestBody PickupLocation location) {
        // Enforce only one home base
        if (location.isHomeBase()) {
            repo.findAll().forEach(l -> {
                if (l.isHomeBase()) { l.setHomeBase(false); repo.save(l); }
            });
        }
        location.setActive(true);
        return ResponseEntity.ok(repo.save(location));
    }

    // PUT /api/vehicles/pickup-locations/{id} — admin update
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> update(@PathVariable("id") String id,
                                     @RequestBody PickupLocation updated) {
        Optional<PickupLocation> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();

        PickupLocation l = opt.get();
        l.setName(updated.getName());
        l.setAddress(updated.getAddress());
        l.setLatitude(updated.getLatitude());
        l.setLongitude(updated.getLongitude());
        l.setActive(updated.isActive());
        l.setDelivery(updated.isDelivery());
        l.setDeliveryRadius(updated.getDeliveryRadius());
        l.setPickupFee(updated.getPickupFee());
        l.setNotes(updated.getNotes());
        // Don't allow changing homeBase via update — use dedicated endpoint
        return ResponseEntity.ok(repo.save(l));
    }

    // PATCH /api/vehicles/pickup-locations/{id}/fee — update fee only
    @PatchMapping("/{id}/fee")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> updateFee(@PathVariable("id") String id,
                                        @RequestBody Map<String, Object> body) {
        Optional<PickupLocation> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        PickupLocation l = opt.get();
        if (l.isHomeBase()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot set a fee for the home base location"));
        }
        double fee = Double.parseDouble(body.get("fee").toString());
        l.setPickupFee(fee);
        return ResponseEntity.ok(repo.save(l));
    }

    // PATCH /api/vehicles/pickup-locations/fee/all — update fee for ALL non-home-base locations
    @PatchMapping("/fee/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> updateAllFees(@RequestBody Map<String, Object> body) {
        double fee = Double.parseDouble(body.get("fee").toString());
        List<PickupLocation> all = repo.findAll();
        all.forEach(l -> {
            if (!l.isHomeBase()) { l.setPickupFee(fee); repo.save(l); }
        });
        return ResponseEntity.ok(Map.of("status", "updated", "fee", fee, "count", all.stream().filter(l -> !l.isHomeBase()).count()));
    }

    // DELETE /api/vehicles/pickup-locations/{id}
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> delete(@PathVariable("id") String id) {
        Optional<PickupLocation> opt = repo.findById(id);
        if (opt.isEmpty()) return ResponseEntity.notFound().build();
        if (opt.get().isHomeBase()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot delete the home base location"));
        }
        repo.deleteById(id);
        return ResponseEntity.ok(Map.of("status", "deleted"));
    }
}