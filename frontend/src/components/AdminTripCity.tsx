import { useCallback, useEffect, useState, Fragment } from "react";
import {
  Alert, Box, Button, Chip, CircularProgress, Paper, Stack, Table, TableBody, TableCell,
  TableHead, TableRow, Typography,
} from "@mui/material";
import api from "../api/client";

const msgOf = (e: any) => e?.response?.data?.error || e?.message || "Something went wrong";
const when = (x?: string) => (x ? new Date(x).toLocaleString() : "never");

function dueLabel(h: number) {
  if (h <= 0) {
    const o = -h;
    return o < 24 ? Math.round(o) + "h overdue" : Math.floor(o / 24) + "d overdue";
  }
  if (h < 24) return "Due in " + Math.max(1, Math.round(h)) + "h";
  return "Due in " + Math.floor(h / 24) + "d";
}

function tone(h: number): { color: "default" | "warning" | "error" | "info"; bar: string } {
  if (h <= 0) return { color: "error", bar: "#b71c1c" };
  if (h <= 3) return { color: "warning", bar: "#e65100" };
  if (h <= 24) return { color: "info", bar: "#f9a825" };
  return { color: "default", bar: "transparent" };
}

export function AdminTripCity() {
  const [rows, setRows] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState<string | null>(null);
  const [msg, setMsg] = useState<{ type: "success" | "error" | "info"; text: string } | null>(null);
  const [open, setOpen] = useState<string | null>(null);
  const [events, setEvents] = useState<any[]>([]);

  const load = useCallback(async () => {
    try {
      const r = await api.get("/api/admin/tripcity");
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
    const r = await api.get("/api/admin/tripcity/" + id + "/events");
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

  const remind = (r: any) => act("rem" + r.tripId, async () => {
    if (!window.confirm("Text " + (r.renter || "the renter") + " a TripCity reminder now?")) return;
    await api.post("/api/admin/tripcity/" + r.tripId + "/remind");
    return "Reminder sent.";
  }, r.tripId);

  const editPhone = (r: any) => act("ph" + r.tripId, async () => {
    const p = window.prompt("New phone number for " + (r.renter || "this renter") + ":", r.phone || "");
    if (!p) return;
    await api.post("/api/admin/tripcity/" + r.tripId + "/phone", { phone: p });
    return "Phone updated.";
  }, r.tripId);

  const editId = (r: any) => act("id" + r.tripId, async () => {
    const p = window.prompt("Correct TripCity trip number (now " + r.tripId + "):", r.tripId);
    if (!p || p.trim().toUpperCase().replace("#", "") === r.tripId) return;
    await api.post("/api/admin/tripcity/" + r.tripId + "/id", { newId: p });
    if (open === r.tripId) setOpen(null);
    return "Trip number updated.";
  }, r.tripId);

  const editEnd = (r: any) => act("end" + r.tripId, async () => {
    const p = window.prompt("Return time (Central), format 2026-12-22 14:00:", "");
    if (!p) return;
    await api.post("/api/admin/tripcity/" + r.tripId + "/end", { end: p });
    return "Return time updated.";
  }, r.tripId);

  const note = (r: any) => act("note" + r.tripId, async () => {
    const t = window.prompt("Note:", "");
    if (!t) return;
    await api.post("/api/admin/tripcity/" + r.tripId + "/note", { note: t });
    return "Note saved.";
  }, r.tripId);

  const returned = (r: any) => act("ret" + r.tripId, async () => {
    if (!window.confirm("Mark " + (r.renter || r.tripId) + " as returned? Reminders stop and the trip leaves this list.")) return;
    await api.post("/api/admin/tripcity/" + r.tripId + "/returned");
    return "Marked returned.";
  });

  const addTrip = () => act("add", async () => {
    const tripId = window.prompt("TripCity trip number (for example TRIP2936458):", "");
    if (!tripId) return;
    const name = window.prompt("Renter name:", "") || "";
    const phone = window.prompt("Renter phone:", "") || "";
    const vehicle = window.prompt("Car (for example 2019 Ford Fusion):", "") || "";
    const end = window.prompt("Return time (Central), format 2026-12-22 14:00:", "");
    if (!end) return;
    await api.post("/api/admin/tripcity", { tripId, name, phone, vehicle, end });
    return "Trip added.";
  });

  const runNow = () => act("run", async () => {
    const r = await api.post("/api/admin/tripcity/run");
    return "Checked: " + r.data.remindersSent + " reminders sent." +
      (r.data.quietHours ? " (Texts only go out 8am to 8pm Central.)" : "");
  });

  const late = rows.filter((r) => r.hoursToEnd <= 0).length;

  return (
    <Box>
      <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 1, flexWrap: "wrap" }}>
        <Typography variant="h6" sx={{ flexGrow: 1 }}>TripCity trips</Typography>
        <Button variant="outlined" onClick={addTrip} disabled={!!busy}>Add trip</Button>
        <Button variant="outlined" disabled={busy === "run"} onClick={runNow}>Run reminders now</Button>
        <Button variant="contained" onClick={() => { setLoading(true); load(); }}>Refresh</Button>
      </Stack>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Trips rented through TripCity. They appear here when a TripCity extension email arrives. Every extension is logged and
        marked LATE if it was requested after the return time. The renter is texted 24 hours and 3 hours before the return time,
        and again once it passes, telling them they have a TripCity booking and to extend in the TripCity app.
        Texts only go out 8am to 8pm Central, and you get a copy of each.
      </Typography>
      {msg && <Alert severity={msg.type} sx={{ mb: 2 }} onClose={() => setMsg(null)}>{msg.text}</Alert>}
      {loading ? <CircularProgress /> : rows.length === 0 ? (
        <Alert severity="info">No active TripCity trips yet. They appear when the next TripCity extension email arrives, or use Add trip.</Alert>
      ) : (
        <>
          <Alert severity={late ? "warning" : "info"} sx={{ mb: 2 }}>
            {rows.length} active trip{rows.length === 1 ? "" : "s"}{late ? ", " + late + " past the return time" : ""}.
          </Alert>
          <Paper variant="outlined" sx={{ overflowX: "auto" }}>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Renter</TableCell>
                  <TableCell>Car</TableCell>
                  <TableCell>Return time</TableCell>
                  <TableCell>Extensions</TableCell>
                  <TableCell>Reminders</TableCell>
                  <TableCell>Actions</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((r) => {
                  const t = tone(r.hoursToEnd);
                  return (
                    <Fragment key={r.tripId}>
                      <TableRow hover sx={{ borderLeft: "4px solid " + t.bar }}>
                        <TableCell>
                          <Typography variant="body2" fontWeight={700}>{r.renter || "Unknown"}</Typography>
                          <Typography variant="caption" color="text.secondary">{r.phone || "no phone"} · {r.tripId}</Typography>
                        </TableCell>
                        <TableCell>{r.vehicle || "-"}</TableCell>
                        <TableCell>
                          <Typography variant="body2">{r.endAt ? new Date(r.endAt).toLocaleString() : "unknown"}</Typography>
                          <Chip size="small" color={t.color} label={dueLabel(r.hoursToEnd)} />
                        </TableCell>
                        <TableCell>
                          {r.extensionCount} total
                          {r.lateExtensions > 0 && (
                            <Chip size="small" color="warning" sx={{ ml: 1 }} label={r.lateExtensions + " late"} />
                          )}
                          <Typography variant="caption" sx={{ display: "block" }}>last: {when(r.lastExtensionAt)}</Typography>
                        </TableCell>
                        <TableCell>{r.stepSent} of 3 sent</TableCell>
                        <TableCell>
                          <Stack direction="row" spacing={1} sx={{ flexWrap: "wrap", rowGap: 1 }}>
                            {r.phone && <Button size="small" href={"tel:" + r.phone}>Call</Button>}
                            {r.phone && <Button size="small" href={"sms:" + r.phone}>Text</Button>}
                            <Button size="small" variant="contained" disabled={!!busy} onClick={() => remind(r)}>Remind now</Button>
                            <Button size="small" disabled={!!busy} onClick={() => editPhone(r)}>Edit phone</Button>
                            <Button size="small" disabled={!!busy} onClick={() => editId(r)}>Edit trip #</Button>
                            <Button size="small" disabled={!!busy} onClick={() => editEnd(r)}>Edit return time</Button>
                            <Button size="small" disabled={!!busy} onClick={() => note(r)}>Note</Button>
                            <Button size="small" color="success" disabled={!!busy} onClick={() => returned(r)}>Mark returned</Button>
                            <Button size="small" onClick={() => toggle(r.tripId)}>{open === r.tripId ? "Hide" : "History"}</Button>
                          </Stack>
                        </TableCell>
                      </TableRow>
                      {open === r.tripId && (
                        <TableRow>
                          <TableCell colSpan={6} sx={{ bgcolor: "action.hover" }}>
                            {events.length === 0 ? (
                              <Typography variant="body2">No history yet.</Typography>
                            ) : events.map((e) => (
                              <Typography key={e.id} variant="body2" sx={{ mb: 0.5 }}>
                                <b>{new Date(e.at).toLocaleString()}</b> · {e.type}: {e.text}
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

export default AdminTripCity;
