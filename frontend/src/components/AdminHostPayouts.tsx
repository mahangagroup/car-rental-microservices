import { useCallback, useEffect, useState, Fragment } from "react";
import {
  Alert, Box, Button, Chip, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle,
  Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography,
} from "@mui/material";
import api from "../api/client";

const money = (n: number) => "$" + (n || 0).toFixed(2);
const msgOf = (e: any) => e?.response?.data?.error || e?.message || "Something went wrong";

export function AdminHostPayouts() {
  const [rows, setRows] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState<string | null>(null);
  const [msg, setMsg] = useState<{ type: "success" | "error" | "info"; text: string } | null>(null);
  const [open, setOpen] = useState<string | null>(null);
  const [detail, setDetail] = useState<any[]>([]);
  const [acct, setAcct] = useState<any | null>(null);
  const [link, setLink] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const r = await api.get("/api/admin/host-earnings/summary");
      setRows(r.data || []);
    } catch (e) {
      setMsg({ type: "error", text: msgOf(e) });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const run = async (key: string, fn: () => Promise<string>) => {
    setBusy(key);
    setMsg(null);
    try {
      const text = await fn();
      setMsg({ type: "success", text });
      await load();
    } catch (e) {
      setMsg({ type: "error", text: msgOf(e) });
    } finally {
      setBusy(null);
    }
  };

  const loadDetail = async (hostId: string) => {
    const r = await api.get("/api/admin/host-earnings", { params: { hostId } });
    setDetail(r.data || []);
  };

  const toggle = async (hostId: string) => {
    if (open === hostId) { setOpen(null); return; }
    setOpen(hostId);
    try { await loadDetail(hostId); } catch (e) { setMsg({ type: "error", text: msgOf(e) }); }
  };

  const sync = () => run("sync", async () => {
    const r = await api.post("/api/admin/host-earnings/sync");
    return "Synced: " + r.data.created + " new, " + r.data.updated + " updated, " + r.data.voided + " voided.";
  });

  const payStripe = (h: any) => run("pay" + h.hostId, async () => {
    if (!window.confirm("Send " + money(h.payable) + " to this host through Stripe?")) throw new Error("Cancelled");
    const r = await api.post("/api/admin/host-earnings/pay", { hostId: h.hostId });
    return "Sent " + money(r.data.amount) + " (" + r.data.bookings + " bookings). Transfer " + r.data.transferId;
  });

  const markManual = (h: any) => run("manual" + h.hostId, async () => {
    const r = await api.get("/api/admin/host-earnings", { params: { hostId: h.hostId, status: "PAYABLE" } });
    const ids = (r.data || []).map((x: any) => x.id);
    if (!ids.length) throw new Error("Nothing payable for this host yet.");
    const ref = window.prompt("Payment reference (Zelle / ACH confirmation):", "");
    if (ref === null) throw new Error("Cancelled");
    const m = await api.post("/api/admin/host-earnings/mark-paid", { earningIds: ids, reference: ref });
    return "Marked " + m.data.marked + " earnings as paid.";
  });

  const onboard = (hostId: string, email: string) => run("link" + hostId, async () => {
    const r = await api.post("/api/admin/host-earnings/onboarding-link", { hostId, email });
    setLink(r.data.url);
    return "Onboarding link created. Send it to the host.";
  });

  const service = (h: any, action: string) => run("svc" + h.hostId, async () => {
    const q = action === "APPROVE"
      ? "Approve Full service for this host? Their rate changes on bookings made from now on."
      : action === "DECLINE" ? "Decline this request?"
      : "End Full service? The standard rate applies to bookings made from now on.";
    if (!window.confirm(q)) throw new Error("Cancelled");
    await api.post("/api/admin/host-earnings/service", { hostId: h.hostId, action });
    return action === "APPROVE" ? "Full service approved." : action === "DECLINE" ? "Request declined." : "Back to Standard.";
  });

  const saveAcct = () => run("acct", async () => {
    await api.post("/api/admin/host-earnings/account", {
      hostId: acct.hostId, stripeAccountId: acct.stripeAccountId, commissionRate: acct.commissionRate,
    });
    setAcct(null);
    return "Saved.";
  });

  const adjustFee = async (e: any) => {
    const v = window.prompt("Actual Stripe fee for this booking ($):", String(e.stripeFee));
    if (v === null) return;
    try {
      await api.post("/api/admin/host-earnings/adjust-fee", { earningId: e.id, stripeFee: Number(v) });
      await loadDetail(e.hostId);
      await load();
    } catch (err) {
      setMsg({ type: "error", text: msgOf(err) });
    }
  };

  return (
    <Box>
      <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 2, flexWrap: "wrap" }}>
        <Typography variant="h6" sx={{ flexGrow: 1 }}>Host payouts</Typography>
        <Button variant="outlined" onClick={() => setAcct({ hostId: "", stripeAccountId: "", commissionRate: "", email: "" })}>
          Add host account
        </Button>
        <Button variant="contained" disabled={busy === "sync"} onClick={sync}>Refresh earnings</Button>
      </Stack>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Host earns rental revenue minus MCR commission minus the Stripe fee. An earning becomes payable 3 days after the trip ends.
        Taxes, deposits, tolls and damage are not part of the split.
      </Typography>
      {msg && <Alert severity={msg.type} sx={{ mb: 2 }} onClose={() => setMsg(null)}>{msg.text}</Alert>}
      {loading ? <CircularProgress /> : rows.length === 0 ? (
        <Alert severity="info">No host earnings yet. Earnings appear once a host-owned car has a confirmed booking.</Alert>
      ) : (
        <Paper variant="outlined" sx={{ overflowX: "auto" }}>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Host</TableCell>
                <TableCell align="right">Pending</TableCell>
                <TableCell align="right">Payable</TableCell>
                <TableCell align="right">Paid</TableCell>
                <TableCell>Payout account</TableCell>
                <TableCell>Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {rows.map((h) => (
                <Fragment key={h.hostId}>
                  <TableRow hover>
                    <TableCell>
                      <Typography variant="body2" sx={{ fontFamily: "monospace" }}>{h.hostId}</Typography>
                      <Typography variant="caption" color="text.secondary">
                        {h.bookings} bookings, MCR keeps {h.commissionRate}%
                      </Typography>
                      {h.serviceLevel === "FULL" && <Chip size="small" color="primary" label="Full service" sx={{ ml: 1 }} />}
                      {h.serviceRequestStatus === "PENDING" && <Chip size="small" color="warning" label="Full service requested" sx={{ ml: 1 }} />}
                    </TableCell>
                    <TableCell align="right">{money(h.pending)}</TableCell>
                    <TableCell align="right"><b>{money(h.payable)}</b></TableCell>
                    <TableCell align="right">{money(h.paid)}</TableCell>
                    <TableCell>
                      {h.payoutsEnabled ? <Chip size="small" color="success" label="Stripe ready" />
                        : h.stripeAccountId ? <Chip size="small" color="warning" label="Onboarding" />
                        : <Chip size="small" label="Not set up" />}
                    </TableCell>
                    <TableCell>
                      <Stack direction="row" spacing={1} sx={{ flexWrap: "wrap", rowGap: 1 }}>
                        <Button size="small" variant="contained" disabled={!h.payable || !!busy} onClick={() => payStripe(h)}>
                          Pay via Stripe
                        </Button>
                        <Button size="small" disabled={!h.payable || !!busy} onClick={() => markManual(h)}>Mark paid</Button>
                        <Button size="small" disabled={!!busy} onClick={() => onboard(h.hostId, "")}>Set up payouts</Button>
                        {h.serviceRequestStatus === "PENDING" && (
                          <>
                            <Button size="small" color="success" variant="contained" disabled={!!busy} onClick={() => service(h, "APPROVE")}>Approve Full service</Button>
                            <Button size="small" color="error" disabled={!!busy} onClick={() => service(h, "DECLINE")}>Decline</Button>
                          </>
                        )}
                        {h.serviceLevel === "FULL" && (
                          <Button size="small" disabled={!!busy} onClick={() => service(h, "END")}>End Full service</Button>
                        )}
                        <Button size="small" disabled={!!busy}
                          onClick={() => setAcct({ hostId: h.hostId, stripeAccountId: h.stripeAccountId || "", commissionRate: h.commissionRate, email: "" })}>
                          Edit
                        </Button>
                        <Button size="small" onClick={() => toggle(h.hostId)}>{open === h.hostId ? "Hide" : "Details"}</Button>
                      </Stack>
                    </TableCell>
                  </TableRow>
                  {open === h.hostId && (
                    <TableRow>
                      <TableCell colSpan={6} sx={{ bgcolor: "action.hover" }}>
                        <Table size="small">
                          <TableHead>
                            <TableRow>
                              <TableCell>Car</TableCell>
                              <TableCell>Trip ended</TableCell>
                              <TableCell align="right">Gross</TableCell>
                              <TableCell align="right">MCR</TableCell>
                              <TableCell align="right">Stripe fee</TableCell>
                              <TableCell align="right">Host net</TableCell>
                              <TableCell>Status</TableCell>
                            </TableRow>
                          </TableHead>
                          <TableBody>
                            {detail.map((e) => (
                              <TableRow key={e.id}>
                                <TableCell>{e.vehicleName || e.vehicleId}</TableCell>
                                <TableCell>{e.tripEnd ? new Date(e.tripEnd).toLocaleDateString() : ""}</TableCell>
                                <TableCell align="right">{money(e.gross)}</TableCell>
                                <TableCell align="right">{money(e.commission)}</TableCell>
                                <TableCell align="right">
                                  {money(e.stripeFee)}{e.feeOverridden ? "" : " est."}
                                  {e.status !== "PAID" && (
                                    <Button size="small" onClick={() => adjustFee(e)}>Edit</Button>
                                  )}
                                </TableCell>
                                <TableCell align="right"><b>{money(e.net)}</b></TableCell>
                                <TableCell>
                                  <Chip size="small" label={e.status}
                                    color={e.status === "PAID" ? "success" : e.status === "PAYABLE" ? "primary" : "default"} />
                                  {e.status === "PENDING" && e.payableAt && (
                                    <Typography variant="caption" sx={{ display: "block" }}>
                                      payable {new Date(e.payableAt).toLocaleDateString()}
                                    </Typography>
                                  )}
                                  {e.status === "PAID" && e.payoutRef && (
                                    <Typography variant="caption" sx={{ display: "block" }}>{e.payoutMethod}: {e.payoutRef}</Typography>
                                  )}
                                </TableCell>
                              </TableRow>
                            ))}
                          </TableBody>
                        </Table>
                      </TableCell>
                    </TableRow>
                  )}
                </Fragment>
              ))}
            </TableBody>
          </Table>
        </Paper>
      )}

      <Dialog open={!!acct} onClose={() => setAcct(null)} fullWidth maxWidth="sm">
        <DialogTitle>Host payout account</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField label="Host id (the hostId on their vehicles)" value={acct?.hostId || ""}
              disabled={!!rows.find((r) => r.hostId === acct?.hostId)}
              onChange={(e) => setAcct({ ...acct, hostId: e.target.value })} />
            <TextField label="Commission % MCR keeps (blank = default)" value={acct?.commissionRate ?? ""}
              onChange={(e) => setAcct({ ...acct, commissionRate: e.target.value })} />
            <TextField label="Stripe account id (acct_..., optional)" value={acct?.stripeAccountId || ""}
              onChange={(e) => setAcct({ ...acct, stripeAccountId: e.target.value })} />
            <TextField label="Host email (used when creating their Stripe account)" value={acct?.email || ""}
              onChange={(e) => setAcct({ ...acct, email: e.target.value })} />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setAcct(null)}>Cancel</Button>
          <Button disabled={!acct?.hostId} onClick={() => { const a = acct; saveAcct().then(() => { if (a.email && !a.stripeAccountId) onboard(a.hostId, a.email); }); }}>
            Save
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={!!link} onClose={() => setLink(null)} fullWidth maxWidth="sm">
        <DialogTitle>Stripe onboarding link</DialogTitle>
        <DialogContent>
          <Typography variant="body2" sx={{ mb: 1 }}>
            Send this to the host. They enter their bank details on Stripe, never on our site. The link works once and expires, so
            create a new one if it lapses.
          </Typography>
          <TextField fullWidth value={link || ""} InputProps={{ readOnly: true }} />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => { if (link) navigator.clipboard.writeText(link); }}>Copy</Button>
          <Button onClick={() => setLink(null)}>Close</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}

export default AdminHostPayouts;
