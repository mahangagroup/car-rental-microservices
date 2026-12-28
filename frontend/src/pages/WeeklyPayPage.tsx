import React, { useEffect, useState } from "react";
import { Box, Paper, Typography, Button, Stack, TextField, Alert, CircularProgress } from "@mui/material";
import { useParams } from "react-router-dom";
import api from "../api/client";

type Info = {
  found: boolean; firstName?: string; total?: number; remaining?: number;
  half?: number; minPayment?: number; newReturn?: string;
};

const money = (n?: number) => `$${(n ?? 0).toFixed(2)}`;

const WeeklyPayPage: React.FC = () => {
  const { bookingId } = useParams();
  const [info, setInfo] = useState<Info | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [custom, setCustom] = useState("");

  useEffect(() => {
    api.get(`/api/bookings/weekly-pay/${bookingId}`)
      .then(r => setInfo(r.data))
      .catch(() => setInfo({ found: false }))
      .finally(() => setLoading(false));
  }, [bookingId]);

  const pay = async (mode: "full" | "half" | "custom") => {
    setError(null);
    if (mode === "custom") {
      const v = parseFloat(custom);
      if (isNaN(v)) { setError("Enter an amount."); return; }
      if (v < (info?.minPayment ?? 0) - 0.001) { setError(`The minimum payment is ${money(info?.minPayment)}.`); return; }
      if (v > (info?.remaining ?? 0) + 0.01) { setError(`The most you can pay is ${money(info?.remaining)}.`); return; }
    }
    setBusy(true);
    try {
      const body: any = { mode };
      if (mode === "custom") body.amount = parseFloat(custom);
      const r = await api.post(`/api/bookings/weekly-pay/${bookingId}`, body);
      if (r.data?.url) { window.location.href = r.data.url; return; }
      setError(r.data?.error || "Something went wrong. Please call (469) 215-5413.");
    } catch (e: any) {
      setError(e?.response?.data?.error || "Something went wrong. Please call (469) 215-5413.");
    } finally { setBusy(false); }
  };

  if (loading) return <Box textAlign="center" py={8}><CircularProgress /></Box>;

  if (!info?.found) return (
    <Paper sx={{ p: 4, maxWidth: 460, mx: "auto", mt: 6, borderRadius: 3, textAlign: "center" }}>
      <Typography variant="h5" fontWeight={700} mb={1}>Nothing due right now</Typography>
      <Typography color="text.secondary">
        There is no weekly payment waiting on this booking. If you think this is a mistake, call (469) 215-5413.
      </Typography>
    </Paper>
  );

  const showHalf = (info.half ?? 0) >= (info.minPayment ?? 0) && (info.half ?? 0) < (info.remaining ?? 0) - 0.01;

  return (
    <Paper sx={{ p: 4, maxWidth: 460, mx: "auto", mt: 6, borderRadius: 3 }}>
      <Typography variant="h5" fontWeight={700} mb={0.5}>Weekly rental payment</Typography>
      <Typography color="text.secondary" mb={2}>
        Hi {info.firstName}, here is what is due for your next week.
      </Typography>
      <Box sx={{ p: 2, bgcolor: "grey.50", borderRadius: 2, mb: 3, textAlign: "center" }}>
        <Typography variant="caption" color="text.secondary">Balance due</Typography>
        <Typography variant="h3" fontWeight={800}>{money(info.remaining)}</Typography>
        <Typography variant="body2" color="text.secondary" mt={0.5}>
          Your rental extends to {info.newReturn} once the full week is paid.
        </Typography>
      </Box>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <Stack spacing={1.5}>
        <Button variant="contained" size="large" disabled={busy} onClick={() => pay("full")}
          sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.4 }}>
          Pay in full — {money(info.remaining)}
        </Button>
        {showHalf && (
          <Button variant="outlined" size="large" disabled={busy} onClick={() => pay("half")}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.4 }}>
            Pay {money(info.half)} now
          </Button>
        )}
        <Stack direction="row" spacing={1}>
          <TextField size="small" fullWidth label="Other amount ($)" value={custom}
            onChange={e => setCustom(e.target.value.replace(/[^0-9.]/g, ""))}
            inputProps={{ inputMode: "decimal" }}
            helperText={`Minimum ${money(info.minPayment)}`} />
          <Button variant="outlined" disabled={busy || !custom} onClick={() => pay("custom")}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, alignSelf: "flex-start", height: 40 }}>
            Pay
          </Button>
        </Stack>
      </Stack>

      <Typography variant="caption" color="text.secondary" display="block" mt={3} textAlign="center">
        You will be taken to a secure Stripe page to pay by card, Apple Pay or Google Pay.
        Part payments are fine, but your trip is extended only when the full week is paid.
        Questions? (469) 215-5413.
      </Typography>
    </Paper>
  );
};

export default WeeklyPayPage;
