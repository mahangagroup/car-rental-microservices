import { Dialog as PlanDialog, DialogTitle as PlanDialogTitle, DialogContent as PlanDialogContent, DialogActions as PlanDialogActions, TextField as PlanField } from "@mui/material";
import { useState as usePlanState } from "react";
import { useCallback, useEffect, useState, Fragment } from "react";
import {
  Alert, Box, Button, Chip, CircularProgress, Paper, Stack, Table, TableBody, TableCell,
  TableHead, TableRow, Typography,
} from "@mui/material";
import api from "../api/client";

const money = (n: number) => "$" + (n || 0).toFixed(2);
const msgOf = (e: any) => e?.response?.data?.error || e?.message || "Something went wrong";
const when = (x?: string) => (x ? new Date(x).toLocaleString() : "never");

function overdueLabel(h: number) {
  if (h <= 0) return "Due in " + Math.max(1, Math.round(-h)) + "h";
  if (h < 24) return Math.round(h) + "h overdue";
  return Math.floor(h / 24) + "d overdue";
}

function severity(h: number): { color: "default" | "warning" | "error" | "info"; bar: string } {
  if (h >= 72) return { color: "error", bar: "#b71c1c" };
  if (h >= 24) return { color: "warning", bar: "#e65100" };
  if (h > 0) return { color: "info", bar: "#f9a825" };
  return { color: "default", bar: "transparent" };
}

export function AdminCollections() {
  const [rows, setRows] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState<string | null>(null);
  const [msg, setMsg] = useState<{ type: "success" | "error" | "info"; text: string } | null>(null);
  const [open, setOpen] = useState<string | null>(null);
  const [events, setEvents] = useState<any[]>([]);

  const load = useCallback(async () => {
    try {
      const r = await api.get("/api/admin/collections");
      setRows(r.data || []);
    } catch (e) {
      setMsg({ type: "error", text: msgOf(e) });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    const t = setInterval(load, 60000);
    return () => clearInterval(t);
  }, [load]);

  const loadEvents = async (id: string) => {
    const r = await api.get("/api/admin/collections/" + id + "/events");
    setEvents(r.data || []);
  };

  const act = async (key: string, fn: () => Promise<string | void>, id?: string) => {
    setBusy(key);
    try {
      const text = await fn();
      if (text) setMsg({ type: "success", text });
      await load();
      if (id && open === id) await loadEvents(id);
    } catch (e) {
      setMsg({ type: "error", text: msgOf(e) });
    } finally {
      setBusy(null);
    }
  };

  const toggle = async (id: string) => {
    if (open === id) { setOpen(null); return; }
    setOpen(id);
    try { await loadEvents(id); } catch (e) { setMsg({ type: "error", text: msgOf(e) }); }
  };

  const remind = (r: any) => act("rem" + r.bookingId, async () => {
    if (!window.confirm("Text and email " + (r.renter || "the renter") + " a payment reminder for " + money(r.balance) + " now?")) return;
    await api.post("/api/admin/collections/" + r.bookingId + "/remind");
    return "Reminder sent.";
  }, r.bookingId);

  const note = (r: any) => act("note" + r.bookingId, async () => {
    const t = window.prompt("Note (for example: called, left voicemail):", "");
    if (!t) return;
    await api.post("/api/admin/collections/" + r.bookingId + "/note", { note: t });
    return "Note saved.";
  }, r.bookingId);

  const promise = (r: any) => act("pr" + r.bookingId, async () => {
    const d = window.prompt("They promised to pay by (YYYY-MM-DD). Automatic reminders pause until the end of that day:", "");
    if (!d) return;
    const n = window.prompt("Note (optional):", "") || "";
    await api.post("/api/admin/collections/" + r.bookingId + "/promise", { date: d, note: n });
    return "Promise saved. Reminders paused until " + d + ".";
  }, r.bookingId);

  const clearPromise = (r: any) => act("cp" + r.bookingId, async () => {
    await api.post("/api/admin/collections/" + r.bookingId + "/clear-promise");
    return "Promise cleared.";
  }, r.bookingId);

  // PAYMENT_PLAN_DIALOG
  const [planFor, setPlanFor] = usePlanState<any>(null);
  const [planRows, setPlanRows] = usePlanState<{ date: string; time: string; amount: string }[]>([]);
  const [planNote, setPlanNote] = usePlanState("");
  const plan = (r: any) => {
    const today = new Date().toLocaleDateString("en-CA", { timeZone: "America/Chicago" });
    setPlanRows([{ date: today, time: "21:00", amount: "" }]);
    setPlanNote("");
    setPlanFor(r);
  };
  const planTotal = planRows.reduce((sum, x) => sum + (parseFloat(x.amount) || 0), 0);
  const savePlan = () => act("pl" + planFor.bookingId, async () => {
    const items = planRows.map((x) => {
      if (!x.date || !x.time || !(parseFloat(x.amount) > 0)) throw new Error("Fill in the date, time and amount on every row");
      return { date: x.date, time: x.time, amount: x.amount };
    });
    await api.post("/api/admin/collections/" + planFor.bookingId + "/plan", { items, note: planNote });
    setPlanFor(null);
    return "Payment plan saved. Reminders pause while they keep to it, and you get an alert if one is missed.";
  }, planFor.bookingId);

  const sendInvoice = (r: any) => act("inv" + r.bookingId, async () => {
    const a = window.prompt("Invoice amount for " + (r.renter || "the renter") + " (balance " + money(r.balance) + "):", String(r.balance));
    if (!a) return;
    const n = window.prompt("Description (optional):", "") || "";
    const res = await api.post("/api/admin/collections/" + r.bookingId + "/invoice", { amount: Number(a), note: n });
    return "Invoice sent and the link was texted to the renter. " + (res.data.url || "");
  }, r.bookingId);

  const recordPayment = (r: any) => act("pay" + r.bookingId, async () => {
    const a = window.prompt("Amount received outside Stripe (cash, Zelle, etc.). Do NOT use this for a Stripe invoice, those credit themselves:", "");
    if (!a) return;
    const method = window.prompt("How was it paid (cash, Zelle, Cash App...)?", "cash") || "manual";
    const ref = window.prompt("Reference (optional):", "") || "";
    const res = await api.post("/api/admin/collections/" + r.bookingId + "/record-payment", { amount: Number(a), method, reference: ref });
    return res.data.message;
  }, r.bookingId);

  const linkInvoice = (r: any) => act("lnk" + r.bookingId, async () => {
    const id = window.prompt("Stripe invoice id to attach to this booking (starts with in_, found on the invoice page in Stripe):", "");
    if (!id) return;
    const res = await api.post("/api/admin/collections/" + r.bookingId + "/link-invoice", { invoiceId: id });
    return res.data.message;
  }, r.bookingId);

  const editPhone = (r: any) => act("ph" + r.bookingId, async () => {
    const p = window.prompt("New phone number for " + (r.renter || "the renter") + " (now: " + (r.phone || "none") + "):", r.phone || "");
    if (!p || p === r.phone) return;
    const res = await api.post("/api/admin/collections/" + r.bookingId + "/phone", { phone: p });
    return "Phone updated to " + res.data.phone + ". Reminders and invoice links now go to this number.";
  }, r.bookingId);

  const autoCall = (r: any) => act("call" + r.bookingId, async () => {
    if (!window.confirm("Place an automated payment call to " + (r.renter || "the renter") + " now? They also get a text with the pay link.")) return;
    const res = await api.post("/api/admin/bookings/" + r.bookingId + "/weekly-call");
    return res.data && res.data.called ? "Calling " + (r.renter || "the renter") + " now." : "The call was not placed. Check the Twilio settings and logs.";
  }, r.bookingId);

  const runNow = () => act("run", async () => {
    const r = await api.post("/api/admin/collections/run");
    return "Checked: " + r.data.remindersSent + " reminders sent, " + r.data.pausedByPromise + " paused by promise." +
      (r.data.quietHours ? " (Texts only go out 8am to 8pm Central.)" : "");
  });

  const overdue = rows.filter((r) => r.hoursOverdue > 0);
  const total = overdue.reduce((s, r) => s + (r.balance || 0), 0);

  return (
    <Box>
      <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 1, flexWrap: "wrap" }}>
        <Typography variant="h6" sx={{ flexGrow: 1 }}>Collections</Typography>
        <Button variant="outlined" disabled={busy === "run"} onClick={runNow}>Run reminders now</Button>
        <Button variant="contained" onClick={() => { setLoading(true); load(); }}>Refresh</Button>
      </Stack>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Unpaid extension balances. Reminders go to the renter automatically at 24, 48 and 72 hours overdue (texts only 8am to 8pm Central),
        and you get a text at each step plus a digest every morning at 9. A promise to pay pauses the reminders.
      </Typography>
      {msg && <Alert severity={msg.type} sx={{ mb: 2 }} onClose={() => setMsg(null)}>{msg.text}</Alert>}
      {loading ? <CircularProgress /> : rows.length === 0 ? (
        <Alert severity="success">Nothing owed right now.</Alert>
      ) : (
        <>
          <Alert severity={overdue.length ? "warning" : "info"} sx={{ mb: 2 }}>
            {overdue.length} overdue, {money(total)} outstanding{rows.length > overdue.length ? " (" + (rows.length - overdue.length) + " more due soon)" : ""}.
          </Alert>
          <Paper variant="outlined" sx={{ overflowX: "auto" }}>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Renter</TableCell>
                  <TableCell>Car</TableCell>
                  <TableCell align="right">Owed</TableCell>
                  <TableCell>Status</TableCell>
                  <TableCell>Reminders</TableCell>
                  <TableCell>Last contact</TableCell>
                  <TableCell>Actions</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((r) => {
                  const sev = severity(r.hoursOverdue);
                  const promised = r.promiseUntil && new Date(r.promiseUntil) > new Date();
                  const broken = r.promiseUntil && !promised;
                  return (
                    <Fragment key={r.bookingId}>
                      <TableRow hover sx={{ borderLeft: "4px solid " + sev.bar }}>
                        <TableCell>
                          <Typography variant="body2" fontWeight={700}>{r.renter || "Unknown"}</Typography>
                          <Typography variant="caption" color="text.secondary">{r.phone || "no phone"} · #{r.shortId}</Typography>
                        </TableCell>
                        <TableCell>{r.vehicle}</TableCell>
                        <TableCell align="right"><b>{money(r.balance)}</b></TableCell>
                        <TableCell>
                          <Chip size="small" color={sev.color} label={overdueLabel(r.hoursOverdue)} />
                          {promised && (
                            <Typography variant="caption" sx={{ display: "block" }}>
                              promised {new Date(r.promiseUntil).toLocaleDateString()}
                            </Typography>
                          )}
                          {broken && (
                            <Typography variant="caption" color="error" sx={{ display: "block" }}>
                              promise broken {new Date(r.promiseUntil).toLocaleDateString()}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>
                          {r.stepSent} of 3 sent
                          {r.plan && r.plan.map((p: any, i: number) => (
                            <Typography key={i} variant="caption" color={p.status === "MISSED" ? "error" : p.status === "PAID" ? "success.main" : "text.secondary"} sx={{ display: "block" }}>
                              {p.status === "PAID" ? "paid" : p.status === "MISSED" ? "missed" : "due"} {new Date(p.dueAt).toLocaleString("en-US", { weekday: "short", hour: "numeric", minute: "2-digit", timeZone: "America/Chicago" })} · ${Number(p.amount).toFixed(2)}
                            </Typography>
                          ))}
                        </TableCell>
                        <TableCell><Typography variant="caption">{when(r.lastContactAt)}</Typography></TableCell>
                        <TableCell>
                          <Stack direction="row" spacing={1} sx={{ flexWrap: "wrap", rowGap: 1 }}>
                            {r.phone && <Button size="small" href={"tel:" + r.phone}>Call</Button>}
                            {r.phone && <Button size="small" href={"sms:" + r.phone}>Text</Button>}
                            <Button size="small" variant="contained" disabled={!!busy} onClick={() => remind(r)}>Remind now</Button>
                            <Button size="small" variant="outlined" color="secondary" disabled={!!busy} onClick={() => autoCall(r)}>Auto call</Button>
                            <Button size="small" variant="outlined" disabled={!!busy} onClick={() => sendInvoice(r)}>Send invoice</Button>
                            <Button size="small" disabled={!!busy} onClick={() => recordPayment(r)}>Record payment</Button>
                            <Button size="small" disabled={!!busy} onClick={() => linkInvoice(r)}>Link invoice</Button>
                            <Button size="small" disabled={!!busy} onClick={() => promise(r)}>Promise</Button>
                            <Button size="small" disabled={!!busy} onClick={() => plan(r)}>Payment plan</Button>
                            <PlanDialog open={planFor?.bookingId === r.bookingId} onClose={() => setPlanFor(null)} maxWidth="sm" fullWidth>
                              <PlanDialogTitle>Payment plan: {r.renter || "renter"}</PlanDialogTitle>
                              <PlanDialogContent>
                                <Typography variant="body2" sx={{ mb: 2 }}>Owes {money(r.balance)}. Add each payment they promised (Central time).</Typography>
                                {planRows.map((x, i) => (
                                  <Stack key={i} direction="row" spacing={1} sx={{ mb: 1 }}>
                                    <PlanField type="date" size="small" label="Date" InputLabelProps={{ shrink: true }} value={x.date}
                                      onChange={(e) => setPlanRows(planRows.map((y, j) => (j === i ? { ...y, date: e.target.value } : y)))} />
                                    <PlanField type="time" size="small" label="Time" InputLabelProps={{ shrink: true }} value={x.time}
                                      onChange={(e) => setPlanRows(planRows.map((y, j) => (j === i ? { ...y, time: e.target.value } : y)))} />
                                    <PlanField type="number" size="small" label="Amount ($)" value={x.amount}
                                      onChange={(e) => setPlanRows(planRows.map((y, j) => (j === i ? { ...y, amount: e.target.value } : y)))} />
                                    <Button size="small" color="error" disabled={planRows.length === 1}
                                      onClick={() => setPlanRows(planRows.filter((_, j) => j !== i))}>Remove</Button>
                                  </Stack>
                                ))}
                                <Button size="small" onClick={() => setPlanRows([...planRows, { date: planRows[planRows.length - 1]?.date || "", time: "09:00", amount: "" }])}>+ Add payment</Button>
                                <PlanField label="Note (optional)" size="small" fullWidth sx={{ mt: 2 }} value={planNote} onChange={(e) => setPlanNote(e.target.value)} />
                                <Typography variant="body2" sx={{ mt: 2 }} color={planTotal > r.balance + 0.01 ? "error" : "text.secondary"}>
                                  Promised {money(planTotal)} of {money(r.balance)} owed
                                </Typography>
                              </PlanDialogContent>
                              <PlanDialogActions>
                                <Button onClick={() => setPlanFor(null)}>Cancel</Button>
                                <Button variant="contained" disabled={!!busy || planTotal <= 0 || planTotal > r.balance + 0.01} onClick={savePlan}>Save plan</Button>
                              </PlanDialogActions>
                            </PlanDialog>
                            {promised && <Button size="small" disabled={!!busy} onClick={() => clearPromise(r)}>Clear promise</Button>}
                            <Button size="small" disabled={!!busy} onClick={() => editPhone(r)}>Edit phone</Button>
                            <Button size="small" disabled={!!busy} onClick={() => note(r)}>Note</Button>
                            <Button size="small" onClick={() => toggle(r.bookingId)}>{open === r.bookingId ? "Hide" : "History"}</Button>
                          </Stack>
                        </TableCell>
                      </TableRow>
                      {open === r.bookingId && (
                        <TableRow>
                          <TableCell colSpan={7} sx={{ bgcolor: "action.hover" }}>
                            {events.length === 0 ? (
                              <Typography variant="body2">No contact yet.</Typography>
                            ) : events.map((e) => (
                              <Typography key={e.id} variant="body2" sx={{ mb: 0.5 }}>
                                <b>{new Date(e.at).toLocaleString()}</b> · {e.type}{e.by && e.by !== "SYSTEM" ? " (you)" : e.by === "SYSTEM" ? " (auto)" : ""}: {e.text}
                              </Typography>
                            ))}
                          </TableCell>
                        </TableRow>
                      )}
                    </Fragment>
                  );
                })}
              </TableBody>
            </Table>
          </Paper>
        </>
      )}
    </Box>
  );
}

export default AdminCollections;
