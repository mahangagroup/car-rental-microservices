import { useState } from "react";
import { useParams } from "react-router-dom";
import { Box, Paper, Typography, Button, Stack, TextField, Alert, CircularProgress, ToggleButton, ToggleButtonGroup } from "@mui/material";
import axios from "axios";

const base = (import.meta as any).env?.VITE_API_BASE_URL ?? "";

const fmtDate = (iso: string) =>
  new Date(iso).toLocaleString("en-US", { timeZone: "America/Chicago", month: "short", day: "numeric", hour: "numeric", minute: "2-digit", timeZoneName: "short" });

export default function QuickExtendPage() {
  const { bookingId } = useParams();
  const [lastName, setLastName] = useState("");
  const [info, setInfo] = useState<any>(null);
  const [days, setDays] = useState<number>(1);
  const [loading, setLoading] = useState(false);
  const [paying, setPaying] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<any>(null);

  const lookup = async () => {
    setLoading(true); setError(null);
    try {
      const r = await axios.get(`${base}/api/bookings/quick-extend/${bookingId}`, { params: { lastName } });
      if (r.data?.payUrl) { window.location.href = r.data.payUrl; return; }
      setInfo(r.data);
      if (r.data?.options?.length) setDays(r.data.options[0].days);
    } catch (e: any) {
      setError(e?.response?.data?.error || "We could not find that trip. Please call (469) 215-5413.");
    } finally { setLoading(false); }
  };

  const pay = async () => {
    setPaying(true); setError(null);
    try {
      const r = await axios.post(`${base}/api/bookings/quick-extend/${bookingId}`, { lastName, days, currentEnd: info.currentEnd });
      if (r.data?.status === "pay_link") { window.location.href = r.data.url; return; }
      setDone(r.data);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Something went wrong. Please call (469) 215-5413.");
    } finally { setPaying(false); }
  };

  const opt = info?.options?.find((o: any) => o.days === days);

  return (
    <Box sx={{ maxWidth: 520, mx: "auto", mt: 6, px: 2, pb: 8 }}>
      <Typography variant="h5" fontWeight={800} mb={0.5}>Extend your trip</Typography>
      <Typography color="text.secondary" mb={3}>MCR Car Rental</Typography>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      {done ? (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 3, textAlign: "center" }}>
          <Typography variant="h6" fontWeight={800} color="success.main" mb={1}>Your trip is extended</Typography>
          <Typography mb={1}>New return: <strong>{fmtDate(done.newEndDate)}</strong></Typography>
          <Typography color="text.secondary">${Number(done.totalCharged).toFixed(2)} charged to your card on file. A confirmation text is on its way.</Typography>
        </Paper>
      ) : !info ? (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 3 }}>
          <Typography mb={2}>Enter the last name on the booking to continue.</Typography>
          <TextField fullWidth label="Last name" value={lastName} onChange={e => setLastName(e.target.value)}
            onKeyDown={e => { if (e.key === "Enter" && lastName.trim()) lookup(); }} autoFocus />
          <Button fullWidth variant="contained" size="large" sx={{ mt: 2, textTransform: "none", fontWeight: 700 }}
            disabled={!lastName.trim() || loading} onClick={lookup}>
            {loading ? <CircularProgress size={22} /> : "Continue"}
          </Button>
        </Paper>
      ) : !info.eligible ? (
        <Alert severity="info">{info.message || "Please call us to extend this trip: (469) 215-5413"}</Alert>
      ) : (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 3 }}>
          <Typography fontWeight={700}>{info.vehicle}</Typography>
          <Typography color="text.secondary" mb={2}>Current return: {fmtDate(info.currentEnd)}</Typography>
          <Typography variant="body2" color="text.secondary" mb={1}>Add time</Typography>
          <ToggleButtonGroup exclusive fullWidth value={days} onChange={(_, v) => { if (v) setDays(v); }} sx={{ mb: 2 }}>
            {info.options.map((o: any) => (
              <ToggleButton key={o.days} value={o.days} disabled={!o.available} sx={{ textTransform: "none", fontWeight: 700 }}>
                {o.days === 7 ? "1 week" : `${o.days} day${o.days > 1 ? "s" : ""}`}
              </ToggleButton>
            ))}
          </ToggleButtonGroup>
          {opt && !opt.available && <Alert severity="warning" sx={{ mb: 2 }}>That vehicle is booked right after your trip. Please call (469) 215-5413.</Alert>}
          {opt && opt.available && (
            <Box sx={{ bgcolor: "grey.50", borderRadius: 2, p: 2, mb: 2 }}>
              <Typography variant="body2" color="text.secondary">New return: {fmtDate(opt.newEndDate)}</Typography>
              <Typography variant="h5" fontWeight={800}>${opt.totalCost.toFixed(2)}</Typography>
              <Typography variant="caption" color="text.secondary">${opt.extensionCost.toFixed(2)} + ${opt.taxAmount.toFixed(2)} tax. No extra deposit.</Typography>
            </Box>
          )}
          <Typography variant="body2" color="text.secondary" mb={2}>
            {info.card ? <>Pay with your saved card: <strong>{info.card}</strong></> : "No saved card found. You will pay on the next page."}
          </Typography>
          <Button fullWidth variant="contained" size="large" sx={{ textTransform: "none", fontWeight: 800, py: 1.4 }}
            disabled={paying || !opt || !opt.available} onClick={pay}>
            {paying ? <CircularProgress size={22} /> : opt ? `Extend & Pay $${opt.totalCost.toFixed(2)}` : "Extend & Pay"}
          </Button>
          <Typography variant="caption" color="text.secondary" display="block" mt={1.5}>
            By tapping Extend & Pay you authorize MCR Car Rental to charge the card on file for this extension.
          </Typography>
        </Paper>
      )}
    </Box>
  );
}
