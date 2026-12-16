import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField, Table, TableBody,
  TableCell, TableHead, TableRow, Alert, Chip, CircularProgress,
  Dialog, DialogTitle, DialogContent, DialogActions, Collapse, IconButton
} from "@mui/material";
import UploadFileIcon from "@mui/icons-material/UploadFile";
import SyncIcon from "@mui/icons-material/Sync";
import ExpandMoreIcon from "@mui/icons-material/ExpandMore";
import api from "../api/client";

type Toll = {
  id: string; transactionId: string; plate: string; entryTime: string;
  location: string; type: string; amount: number;
  vehicleId?: string; vehicleName?: string;
  source: "BOOKING" | "TURO" | "NONE";
  bookingId?: string; turoTripId?: string; tripStart?: string; tripEnd?: string;
  status: "UNMATCHED" | "UNBILLED" | "INVOICED" | "PAID" | "WAIVED";
  invoiceId?: string; invoiceUrl?: string;
};

type Group = {
  key: string; label: string; sub: string; source: Toll["source"];
  bookingId?: string; turoTripId?: string; tripEnd?: string;
  tolls: Toll[];
};

const money = (n: number) => `$${n.toFixed(2)}`;
const when = (iso?: string) =>
  iso ? new Date(iso).toLocaleString("en-US", {
    timeZone: "America/Chicago", month: "short", day: "numeric", hour: "numeric", minute: "2-digit",
  }) : "";
const day = (iso?: string) =>
  iso ? new Date(iso).toLocaleDateString("en-US", { timeZone: "America/Chicago", month: "short", day: "numeric" }) : "";

const FILTERS: { label: string; match: (t: Toll) => boolean }[] = [
  { label: "Needs billing", match: t => t.status === "UNBILLED" },
  { label: "Unmatched",     match: t => t.status === "UNMATCHED" },
  { label: "Invoiced",      match: t => t.status === "INVOICED" },
  { label: "Paid",          match: t => t.status === "PAID" },
  { label: "Waived",        match: t => t.status === "WAIVED" },
  { label: "All",           match: _t => true },
];

const statusColor = (s: string): "default" | "warning" | "info" | "success" | "error" =>
  s === "PAID" ? "success" : s === "INVOICED" ? "info" : s === "UNBILLED" ? "warning" : s === "UNMATCHED" ? "error" : "default";

const AdminTolls: React.FC = () => {
  const [tolls, setTolls]       = useState<Toll[]>([]);
  const [loading, setLoading]   = useState(true);
  const [busy, setBusy]         = useState(false);
  const [error, setError]       = useState<string | null>(null);
  const [message, setMessage]   = useState<string | null>(null);
  const [filter, setFilter]     = useState("Needs billing");
  const [open, setOpen]         = useState<Record<string, boolean>>({});
  const [invoiceFor, setInvoiceFor] = useState<Group | null>(null);
  const [fee, setFee]           = useState("0");
  const fileRef = useRef<HTMLInputElement>(null);

  const load = async () => {
    setLoading(true);
    try {
      const r = await api.get("/api/admin/tolls");
      setTolls(Array.isArray(r.data) ? r.data : []);
    } catch (e: any) {
      setError(e.response?.data?.error || "Could not load tolls.");
    } finally { setLoading(false); }
  };
  useEffect(() => { load(); }, []);

  const run = async (fn: () => Promise<string>) => {
    setBusy(true); setError(null); setMessage(null);
    try { setMessage(await fn()); await load(); }
    catch (e: any) { setError(e.response?.data?.error || e.message || "Something went wrong."); }
    finally { setBusy(false); }
  };

  const upload = (file: File) => run(async () => {
    const fd = new FormData();
    fd.append("file", file);
    const r = await api.post("/api/admin/tolls/upload", fd);
    const d = r.data;
    return `Added ${d.added} of ${d.rowsRead} rows (${money(d.totalAmount)}). `
      + `Booking: ${d.matchedToBooking}, Turo: ${d.matchedToTuro}, unmatched: ${d.unmatched}. `
      + `Duplicates skipped: ${d.duplicatesSkipped}.`;
  });

  const rematch = () => run(async () => {
    const r = await api.post("/api/admin/tolls/rematch");
    return `Checked ${r.data.checked} unmatched tolls, ${r.data.nowMatched} now matched.`;
  });

  const sync = () => run(async () => {
    const r = await api.post("/api/admin/tolls/sync-payments");
    return `Checked ${r.data.invoicesChecked} invoices: ${r.data.markedPaid} tolls paid, ${r.data.reopened} reopened.`;
  });

  const setStatus = (ids: string[], status: string, text: string) => run(async () => {
    await api.post("/api/admin/tolls/status", { tollIds: ids, status });
    return text;
  });

  const sendInvoice = () => {
    if (!invoiceFor) return;
    const g = invoiceFor;
    const ids = g.tolls.filter(t => t.status === "UNBILLED").map(t => t.id);
    setInvoiceFor(null);
    run(async () => {
      const r = await api.post("/api/admin/tolls/invoice", {
        bookingId: g.bookingId, tollIds: ids, adminFee: parseFloat(fee) || 0,
      });
      return `Invoice sent for ${money(r.data.amount)} (${r.data.tolls} tolls).`;
    });
  };

  const copyForTuro = async (g: Group) => {
    const rows = g.tolls.filter(t => t.status === "UNBILLED");
    const total = rows.reduce((s, t) => s + t.amount, 0);
    const lines = rows.map(t => `${when(t.entryTime)} - ${t.location} - ${money(t.amount)}`).join("\n");
    const text = `Tolls for Turo trip${g.turoTripId ? " #" + g.turoTripId : ""} (${day(rows[0]?.entryTime)}):\n`
      + `${rows.length} transaction(s), total ${money(total)}\n${lines}`;
    try { await navigator.clipboard.writeText(text); setMessage("Copied. Paste it into the Turo reimbursement invoice."); }
    catch { setError("Could not copy to the clipboard."); }
  };

  const groups = useMemo<Group[]>(() => {
    const f = FILTERS.find(x => x.label === filter) ?? FILTERS[0];
    const map = new Map<string, Group>();
    tolls.filter(f.match).forEach(t => {
      let key: string, label: string, sub: string;
      if (t.source === "BOOKING") {
        key = "B:" + t.bookingId;
        label = `${t.vehicleName ?? t.plate} - Booking #${(t.bookingId ?? "").slice(-8).toUpperCase()}`;
        sub = `${day(t.tripStart)} to ${day(t.tripEnd)} (direct booking)`;
      } else if (t.source === "TURO") {
        key = "T:" + (t.turoTripId ?? t.vehicleId + t.tripStart);
        label = `${t.vehicleName ?? t.plate} - Turo${t.turoTripId ? " #" + t.turoTripId : ""}`;
        sub = `${day(t.tripStart)} to ${day(t.tripEnd)} (Turo trip)`;
      } else {
        key = "N:" + (t.plate || "none");
        label = `${t.vehicleName ?? "Unknown vehicle"} - ${t.plate || "no plate"}`;
        sub = "No trip covers these times";
      }
      if (!map.has(key)) map.set(key, {
        key, label, sub, source: t.source, bookingId: t.bookingId,
        turoTripId: t.turoTripId, tripEnd: t.tripEnd, tolls: [],
      });
      map.get(key)!.tolls.push(t);
    });
    return Array.from(map.values());
  }, [tolls, filter]);

  const counts = (label: string) => tolls.filter(FILTERS.find(x => x.label === label)!.match).length;
  const unbilledTotal = tolls.filter(t => t.status === "UNBILLED").reduce((s, t) => s + t.amount, 0);

  const turoDaysLeft = (g: Group) => {
    if (g.source !== "TURO" || !g.tripEnd) return null;
    const deadline = new Date(g.tripEnd).getTime() + 90 * 86400000;
    return Math.ceil((deadline - Date.now()) / 86400000);
  };

  return (
    <Box>
      <Stack direction={{ xs: "column", sm: "row" }} justifyContent="space-between" alignItems={{ sm: "center" }} spacing={1.5} mb={2}>
        <Box>
          <Typography variant="h5" fontWeight={700}>Toll tracker</Typography>
          <Typography variant="body2" color="text.secondary">
            Upload your NTTA transaction history. Tolls are matched to trips by plate and time.
          </Typography>
        </Box>
        <Stack direction="row" spacing={1} flexWrap="wrap">
          <input ref={fileRef} type="file" accept=".xlsx,.xls" hidden
            onChange={e => { const f = e.target.files?.[0]; if (f) upload(f); e.target.value = ""; }} />
          <Button variant="contained" startIcon={<UploadFileIcon />} disabled={busy}
            onClick={() => fileRef.current?.click()} sx={{ textTransform: "none", fontWeight: 600 }}>
            Upload NTTA file
          </Button>
          <Button variant="outlined" onClick={rematch} disabled={busy} sx={{ textTransform: "none" }}>Re-match</Button>
          <Button variant="outlined" startIcon={<SyncIcon />} onClick={sync} disabled={busy} sx={{ textTransform: "none" }}>
            Sync payments
          </Button>
        </Stack>
      </Stack>

      {busy && <Stack direction="row" spacing={1} alignItems="center" mb={1}><CircularProgress size={18} /><Typography variant="body2">Working...</Typography></Stack>}
      {error   && <Alert severity="error"   sx={{ mb: 1.5 }} onClose={() => setError(null)}>{error}</Alert>}
      {message && <Alert severity="success" sx={{ mb: 1.5 }} onClose={() => setMessage(null)}>{message}</Alert>}

      <Typography variant="body2" color="text.secondary" mb={1}>
        Waiting to be billed: <strong>{money(unbilledTotal)}</strong>
      </Typography>
      <Stack direction="row" flexWrap="wrap" sx={{ gap: 1, mb: 2 }}>
        {FILTERS.map(f => (
          <Chip key={f.label} label={`${f.label} (${counts(f.label)})`} onClick={() => setFilter(f.label)}
            color={filter === f.label ? "primary" : "default"} variant={filter === f.label ? "filled" : "outlined"}
            sx={{ fontWeight: filter === f.label ? 700 : 500 }} />
        ))}
      </Stack>

      {loading ? <CircularProgress /> : groups.length === 0 ? (
        <Paper sx={{ p: 4, textAlign: "center" }}>
          <Typography fontWeight={600}>Nothing here</Typography>
          <Typography variant="body2" color="text.secondary">Upload an NTTA file or pick another filter.</Typography>
        </Paper>
      ) : groups.map(g => {
        const unbilled = g.tolls.filter(t => t.status === "UNBILLED");
        const total = g.tolls.reduce((s, t) => s + t.amount, 0);
        const unbilledSum = unbilled.reduce((s, t) => s + t.amount, 0);
        const left = turoDaysLeft(g);
        return (
          <Paper key={g.key} sx={{ mb: 1.5, borderRadius: 2, overflow: "hidden" }}>
            <Stack direction={{ xs: "column", md: "row" }} justifyContent="space-between"
              alignItems={{ md: "center" }} spacing={1.5} sx={{ p: 2 }}>
              <Box>
                <Typography fontWeight={700}>{g.label}</Typography>
                <Typography variant="body2" color="text.secondary">{g.sub}</Typography>
                <Stack direction="row" spacing={1} mt={0.75} flexWrap="wrap" sx={{ gap: 0.5 }}>
                  <Chip size="small" label={`${g.tolls.length} charge${g.tolls.length === 1 ? "" : "s"} - ${money(total)}`} />
                  {left !== null && unbilled.length > 0 && (
                    <Chip size="small" color={left < 14 ? "error" : "default"}
                      label={left >= 0 ? `${left} days left to invoice on Turo` : "Turo 90-day window passed"} />
                  )}
                </Stack>
              </Box>
              <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap" sx={{ gap: 1 }}>
                {g.source === "BOOKING" && unbilled.length > 0 && (
                  <Button variant="contained" size="small" disabled={busy} sx={{ textTransform: "none", fontWeight: 600 }}
                    onClick={() => { setFee("0"); setInvoiceFor(g); }}>
                    Invoice {money(unbilledSum)}
                  </Button>
                )}
                {g.source === "TURO" && unbilled.length > 0 && (<>
                  <Button variant="outlined" size="small" sx={{ textTransform: "none" }} onClick={() => copyForTuro(g)}>
                    Copy for Turo
                  </Button>
                  <Button variant="contained" size="small" disabled={busy} sx={{ textTransform: "none", fontWeight: 600 }}
                    onClick={() => setStatus(unbilled.map(t => t.id), "INVOICED", "Marked as invoiced in Turo.")}>
                    Mark billed in Turo
                  </Button>
                </>)}
                {(unbilled.length > 0 || g.tolls.some(t => t.status === "UNMATCHED")) && (
                  <Button size="small" color="inherit" disabled={busy} sx={{ textTransform: "none" }}
                    onClick={() => setStatus(g.tolls.filter(t => t.status === "UNBILLED" || t.status === "UNMATCHED").map(t => t.id), "WAIVED", "Marked as waived.")}>
                    Waive
                  </Button>
                )}
                {g.tolls.some(t => t.invoiceUrl) && (
                  <Button size="small" href={g.tolls.find(t => t.invoiceUrl)!.invoiceUrl} target="_blank" sx={{ textTransform: "none" }}>
                    View invoice
                  </Button>
                )}
                <IconButton size="small" aria-label="Show charges" onClick={() => setOpen(o => ({ ...o, [g.key]: !o[g.key] }))}
                  sx={{ transform: open[g.key] ? "rotate(180deg)" : "none" }}>
                  <ExpandMoreIcon />
                </IconButton>
              </Stack>
            </Stack>
            <Collapse in={!!open[g.key]}>
              <Box sx={{ overflowX: "auto" }}>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>When (CT)</TableCell><TableCell>Location</TableCell>
                      <TableCell>Type</TableCell><TableCell align="right">Amount</TableCell><TableCell>Status</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {g.tolls.map(t => (
                      <TableRow key={t.id}>
                        <TableCell sx={{ whiteSpace: "nowrap" }}>{when(t.entryTime)}</TableCell>
                        <TableCell>{t.location}</TableCell>
                        <TableCell>{t.type}</TableCell>
                        <TableCell align="right">{money(t.amount)}</TableCell>
                        <TableCell><Chip size="small" label={t.status} color={statusColor(t.status)} /></TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </Box>
            </Collapse>
          </Paper>
        );
      })}

      <Dialog open={!!invoiceFor} onClose={() => setInvoiceFor(null)} maxWidth="xs" fullWidth>
        <DialogTitle>Send toll invoice</DialogTitle>
        <DialogContent>
          {invoiceFor && (() => {
            const base = invoiceFor.tolls.filter(t => t.status === "UNBILLED").reduce((s, t) => s + t.amount, 0);
            const f = parseFloat(fee) || 0;
            return (
              <Stack spacing={2} mt={1}>
                <Typography variant="body2">{invoiceFor.label}</Typography>
                <Typography variant="body2">Tolls: <strong>{money(base)}</strong></Typography>
                <TextField label="Processing fee (optional)" type="number" value={fee} size="small"
                  onChange={e => setFee(e.target.value)} inputProps={{ min: 0, step: 0.5 }} />
                <Typography fontWeight={700}>Invoice total: {money(base + Math.max(0, f))}</Typography>
                <Typography variant="caption" color="text.secondary">
                  Sent to the renter by email through Stripe, due in 7 days.
                </Typography>
              </Stack>
            );
          })()}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setInvoiceFor(null)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={sendInvoice} sx={{ textTransform: "none", fontWeight: 600 }}>Send invoice</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminTolls;
