package com.mcr.rental.booking.service;

import com.mcr.rental.booking.client.VehicleClient;
import com.mcr.rental.booking.client.VehicleDto;
import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.model.Toll;
import com.mcr.rental.booking.repo.BookingRepository;
import com.mcr.rental.booking.repo.TollRepository;
import com.stripe.Stripe;
import com.stripe.model.Invoice;
import com.stripe.param.InvoiceCreateParams;
import com.stripe.param.InvoiceItemCreateParams;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TollService {

    private static final ZoneId CT = ZoneId.of("America/Chicago");
    private static final DateTimeFormatter NTTA_FMT = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss");
    private static final Set<String> BILLABLE_BOOKING_STATUSES = Set.of("CONFIRMED", "COMPLETED");
    private static final Set<String> ALLOWED_STATUSES = Set.of("UNBILLED", "INVOICED", "PAID", "WAIVED");

    private final TollRepository tollRepo;
    private final BookingRepository bookingRepo;
    private final VehicleClient vehicleClient;

    @Value("${stripe.secret.key:${STRIPE_SECRET_KEY:}}")
    private String stripeKey;

    public TollService(TollRepository tollRepo, BookingRepository bookingRepo, VehicleClient vehicleClient) {
        this.tollRepo = tollRepo;
        this.bookingRepo = bookingRepo;
        this.vehicleClient = vehicleClient;
    }

    // ── Matching context (built once per upload / rematch) ───────────────
    private static class Ctx {
        final Map<String, VehicleDto> byPlate = new HashMap<>();
        final Map<String, List<Booking>> bookings = new HashMap<>();
        final Map<String, List<Map<String, Object>>> blocks = new HashMap<>();
    }

    private Ctx buildCtx() {
        Ctx c = new Ctx();
        for (VehicleDto v : vehicleClient.getAllVehicles()) {
            if (v.getPlate() != null && !v.getPlate().isBlank()) c.byPlate.put(normPlate(v.getPlate()), v);
        }
        for (Booking b : bookingRepo.findAll()) {
            if (b.getVehicleId() == null || b.getStartDate() == null || b.getEndDate() == null) continue;
            if (!BILLABLE_BOOKING_STATUSES.contains(String.valueOf(b.getStatus()))) continue;
            c.bookings.computeIfAbsent(b.getVehicleId(), k -> new ArrayList<>()).add(b);
        }
        return c;
    }

    static String normPlate(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replaceAll("^[A-Za-z]{2}\\s*-\\s*", "");   // drop "TX - "
        return s.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
    }

    private static Instant parseInstant(Object o) {
        if (o == null) return null;
        String s = o.toString();
        try { return Instant.parse(s); } catch (Exception ignore) { }
        try { return OffsetDateTime.parse(s).toInstant(); } catch (Exception ignore) { }
        return null;
    }

    private void match(Toll t, Ctx c) {
        VehicleDto v = c.byPlate.get(t.plate);
        if (v == null) { t.source = "NONE"; t.status = "UNMATCHED"; return; }
        t.vehicleId = v.getId();
        t.vehicleName = v.getMake() + " " + v.getModel();

        // 1) Direct booking whose window contains the toll time (latest start wins)
        Booking hit = null;
        for (Booking b : c.bookings.getOrDefault(v.getId(), List.of())) {
            if (!t.entryTime.isBefore(b.getStartDate()) && !t.entryTime.isAfter(b.getEndDate())) {
                if (hit == null || b.getStartDate().isAfter(hit.getStartDate())) hit = b;
            }
        }
        if (hit != null) {
            t.source = "BOOKING"; t.status = "UNBILLED";
            t.bookingId = hit.getId(); t.tripStart = hit.getStartDate(); t.tripEnd = hit.getEndDate();
            return;
        }

        // 2) Turo trip blocked on the vehicle
        List<Map<String, Object>> blocks = c.blocks.computeIfAbsent(v.getId(), id -> vehicleClient.getBlockedDates(id));
        for (Map<String, Object> blk : blocks) {
            Object reason = blk.get("reason");
            if (reason == null || !reason.toString().startsWith("TURO_TRIP")) continue;
            Instant s = parseInstant(blk.get("startDate"));
            Instant e = parseInstant(blk.get("endDate"));
            if (s == null || e == null) continue;
            if (!t.entryTime.isBefore(s) && !t.entryTime.isAfter(e)) {
                String r = reason.toString();
                t.source = "TURO"; t.status = "UNBILLED";
                t.turoTripId = r.length() > 10 ? r.substring(10) : null;   // after "TURO_TRIP_"
                t.tripStart = s; t.tripEnd = e;
                return;
            }
        }

        // Plate is ours but no trip covers this time (own use, gap between trips, etc.)
        t.source = "NONE"; t.status = "UNMATCHED";
    }

    // ── Upload ───────────────────────────────────────────────────────────
    public Map<String, Object> importFile(InputStream in) throws Exception {
        List<Toll> parsed = parse(in);
        List<Toll> fresh = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int dupes = 0;
        for (Toll t : parsed) {
            if (!seen.add(t.transactionId) || tollRepo.existsByTransactionId(t.transactionId)) { dupes++; continue; }
            fresh.add(t);
        }
        Ctx ctx = buildCtx();
        for (Toll t : fresh) match(t, ctx);
        tollRepo.saveAll(fresh);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rowsRead", parsed.size());
        out.put("added", fresh.size());
        out.put("duplicatesSkipped", dupes);
        out.put("matchedToBooking", fresh.stream().filter(t -> "BOOKING".equals(t.source)).count());
        out.put("matchedToTuro", fresh.stream().filter(t -> "TURO".equals(t.source)).count());
        out.put("unmatched", fresh.stream().filter(t -> "UNMATCHED".equals(t.status)).count());
        out.put("totalAmount", round2(fresh.stream().mapToDouble(t -> t.amount).sum()));
        return out;
    }

    public Map<String, Object> rematch() {
        List<Toll> open = tollRepo.findByStatus("UNMATCHED");
        Ctx ctx = buildCtx();
        int nowMatched = 0;
        for (Toll t : open) {
            match(t, ctx);
            if (!"UNMATCHED".equals(t.status)) nowMatched++;
        }
        tollRepo.saveAll(open);
        return Map.of("checked", open.size(), "nowMatched", nowMatched);
    }

    // ── Parse the NTTA xlsx ──────────────────────────────────────────────
    private List<Toll> parse(InputStream in) throws Exception {
        List<Toll> out = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(in)) {
            Sheet sh = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            Row hdr = sh.getRow(sh.getFirstRowNum());
            if (hdr == null) throw new IllegalArgumentException("The file has no header row.");
            Map<String, Integer> ix = new HashMap<>();
            for (Cell c : hdr) ix.put(fmt.formatCellValue(c).trim().toLowerCase(), c.getColumnIndex());
            for (String need : List.of("transaction id", "transaction entry date/time", "plate", "transaction amount")) {
                if (!ix.containsKey(need))
                    throw new IllegalArgumentException("Missing column \"" + need + "\" - is this an NTTA transaction history export?");
            }
            for (int r = sh.getFirstRowNum() + 1; r <= sh.getLastRowNum(); r++) {
                Row row = sh.getRow(r);
                if (row == null) continue;
                String txId = idString(row.getCell(ix.get("transaction id")), fmt);
                Instant when = dateOf(row.getCell(ix.get("transaction entry date/time")), fmt);
                Double amt = numOf(row.getCell(ix.get("transaction amount")), fmt);
                if (txId.isBlank() || when == null || amt == null) continue;

                Toll t = new Toll();
                t.transactionId = txId;
                t.plate = normPlate(fmt.formatCellValue(row.getCell(ix.get("plate"))));
                t.entryTime = when;
                t.amount = round2(Math.abs(amt));
                t.location = ix.containsKey("location") ? fmt.formatCellValue(row.getCell(ix.get("location"))).trim() : "";
                t.type = ix.containsKey("transaction type") ? fmt.formatCellValue(row.getCell(ix.get("transaction type"))).trim() : "TOLL";
                t.createdAt = Instant.now();
                out.add(t);
            }
        }
        return out;
    }

    private static String idString(Cell c, DataFormatter fmt) {
        if (c == null) return "";
        if (c.getCellType() == CellType.NUMERIC) return String.valueOf((long) c.getNumericCellValue());
        return fmt.formatCellValue(c).trim();
    }

    private static Double numOf(Cell c, DataFormatter fmt) {
        if (c == null) return null;
        if (c.getCellType() == CellType.NUMERIC) return c.getNumericCellValue();
        String s = fmt.formatCellValue(c).replace("$", "").replace(",", "").trim();
        try { return Double.parseDouble(s); } catch (Exception e) { return null; }
    }

    private static Instant dateOf(Cell c, DataFormatter fmt) {
        if (c == null) return null;
        try {
            if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c))
                return c.getLocalDateTimeCellValue().atZone(CT).toInstant();
            String s = fmt.formatCellValue(c).trim();
            return LocalDateTime.parse(s, NTTA_FMT).atZone(CT).toInstant();
        } catch (Exception e) { return null; }
    }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    // ── Stripe invoice for a direct booking ─────────────────────────────
    private void ensureKey() {
        if (stripeKey != null && !stripeKey.isBlank()) Stripe.apiKey = stripeKey;
    }

    public Map<String, Object> invoiceBooking(String bookingId, List<String> tollIds, double adminFee) throws Exception {
        ensureKey();
        Booking b = bookingRepo.findById(bookingId)
            .orElseThrow(() -> new IllegalArgumentException("Booking not found"));
        String customer = b.getStripeCustomerId();
        if (customer == null || customer.isBlank())
            throw new IllegalArgumentException("This booking has no Stripe customer, so it can't be invoiced here.");

        List<Toll> tolls = tollRepo.findAllById(tollIds).stream()
            .filter(t -> bookingId.equals(t.bookingId) && "UNBILLED".equals(t.status))
            .collect(Collectors.toList());
        if (tolls.isEmpty()) throw new IllegalArgumentException("No unbilled tolls selected for this booking.");

        double sum = round2(tolls.stream().mapToDouble(t -> t.amount).sum());
        double fee = Math.max(0, adminFee);
        String shortId = bookingId.length() > 8 ? bookingId.substring(bookingId.length() - 8).toUpperCase() : bookingId;

        Invoice invoice = Invoice.create(InvoiceCreateParams.builder()
            .setCustomer(customer)
            .setCollectionMethod(InvoiceCreateParams.CollectionMethod.SEND_INVOICE)
            .setDaysUntilDue(7L)
            // Deliberately NOT "bookingId": the extension webhook keys off that.
            .putMetadata("invoiceType", "TOLLS")
            .putMetadata("tollBookingId", bookingId)
            .setDescription("MCR Car Rental - Tolls - Booking #" + shortId)
            .build());

        com.stripe.model.InvoiceItem.create(InvoiceItemCreateParams.builder()
            .setCustomer(customer).setInvoice(invoice.getId())
            .setAmount(Math.round(sum * 100)).setCurrency("usd")
            .setDescription("Tolls during rental (" + tolls.size() + " transaction" + (tolls.size() == 1 ? "" : "s") + ") - Booking #" + shortId)
            .build());
        if (fee > 0) {
            com.stripe.model.InvoiceItem.create(InvoiceItemCreateParams.builder()
                .setCustomer(customer).setInvoice(invoice.getId())
                .setAmount(Math.round(fee * 100)).setCurrency("usd")
                .setDescription("Toll processing fee")
                .build());
        }
        invoice = invoice.sendInvoice();
        String url = invoice.getHostedInvoiceUrl() != null ? invoice.getHostedInvoiceUrl() : "";

        for (Toll t : tolls) { t.status = "INVOICED"; t.invoiceId = invoice.getId(); t.invoiceUrl = url; }
        tollRepo.saveAll(tolls);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("invoiceId", invoice.getId());
        out.put("invoiceUrl", url);
        out.put("tolls", tolls.size());
        out.put("amount", round2(sum + fee));
        return out;
    }

    /** Pull payment status from Stripe for tolls that were invoiced. */
    public Map<String, Object> syncPayments() throws Exception {
        ensureKey();
        Map<String, List<Toll>> byInvoice = tollRepo.findByStatus("INVOICED").stream()
            .filter(t -> t.invoiceId != null && !t.invoiceId.isBlank())
            .collect(Collectors.groupingBy(t -> t.invoiceId));
        int paid = 0, reopened = 0;
        for (Map.Entry<String, List<Toll>> e : byInvoice.entrySet()) {
            String st = Invoice.retrieve(e.getKey()).getStatus();
            if ("paid".equals(st)) {
                e.getValue().forEach(t -> t.status = "PAID");
                tollRepo.saveAll(e.getValue());
                paid += e.getValue().size();
            } else if ("void".equals(st) || "uncollectible".equals(st)) {
                e.getValue().forEach(t -> { t.status = "UNBILLED"; t.invoiceId = null; t.invoiceUrl = null; });
                tollRepo.saveAll(e.getValue());
                reopened += e.getValue().size();
            }
        }
        return Map.of("markedPaid", paid, "reopened", reopened, "invoicesChecked", byInvoice.size());
    }

    public int setStatus(List<String> ids, String status) {
        if (!ALLOWED_STATUSES.contains(status)) throw new IllegalArgumentException("Status not allowed: " + status);
        List<Toll> list = tollRepo.findAllById(ids);
        list.forEach(t -> t.status = status);
        tollRepo.saveAll(list);
        return list.size();
    }
}
