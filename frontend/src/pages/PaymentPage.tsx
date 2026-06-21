import React, { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import {
  Box, Typography, Stack, Paper, Button, Divider, Chip,
  Alert, CircularProgress, Radio, RadioGroup, FormControlLabel, FormControl
} from "@mui/material";
import { loadStripe } from "@stripe/stripe-js";
import { Elements } from "@stripe/react-stripe-js";
import { PaymentForm } from "../components/BookingDialog";
import api from "../api/client";
import dayjs from "dayjs";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "");

const PaymentPage: React.FC = () => {
  const { bookingId } = useParams<{ bookingId: string }>();
  const navigate = useNavigate();
  const [booking, setBooking]           = useState<any>(null);
  const [loading, setLoading]           = useState(true);
  const [error, setError]               = useState<string | null>(null);
  const [success, setSuccess]           = useState<string | null>(null);
  const [payMode, setPayMode]           = useState<"both"|"deposit"|"rental">("both");
  const [clientSecret, setClientSecret] = useState<string | null>(null);
  const [paying, setPaying]             = useState(false);

  useEffect(() => {
    if (!bookingId) return;
    api.get(`/api/bookings/${bookingId}`)
      .then(r => setBooking(r.data))
      .catch(() => setError("Booking not found."))
      .finally(() => setLoading(false));
  }, [bookingId]);

  const initPayment = async (type: "both"|"deposit"|"rental") => {
    if (!booking) return;
    setPaying(true);
    setClientSecret(null);
    try {
      const amount = type === "both"
        ? booking.depositAmount + booking.grandTotal
        : type === "deposit"
        ? booking.depositAmount
        : booking.grandTotal;
      const r = await api.post("/api/payments/create-intent", { amount, bookingId });
      setClientSecret(r.data.clientSecret);
      setPayMode(type);
    } catch {
      setError("Failed to initialize payment. Please try again.");
    } finally { setPaying(false); }
  };

  const handleCashDeposit = async () => {
    try {
      await api.post("/api/payments/record-cash", { bookingId, type: "deposit", amount: booking.depositAmount });
      setSuccess("Cash deposit recorded! We'll confirm your booking once rental fee is also received.");
      const r = await api.get(`/api/bookings/${bookingId}`);
      setBooking(r.data);
    } catch { setError("Failed to record cash payment."); }
  };

  const handleCashRental = async () => {
    try {
      await api.post("/api/payments/record-cash", { bookingId, type: "rental", amount: booking.grandTotal });
      setSuccess("Cash rental fee recorded!");
      const r = await api.get(`/api/bookings/${bookingId}`);
      setBooking(r.data);
    } catch { setError("Failed to record cash payment."); }
  };

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress/></Box>;
  if (error && !booking) return <Alert severity="error" sx={{ m: 4 }}>{error}</Alert>;
  if (!booking) return null;

  const depositDone  = booking.depositCollected;
  const rentalDone   = booking.rentalFeeCollected;
  const bothDone     = depositDone && rentalDone;

  return (
    <Box maxWidth={600} mx="auto" px={2} py={4}>
      <Typography variant="h5" fontWeight={700} mb={0.5}>Complete Your Payment</Typography>
      <Typography variant="body2" color="text.secondary" mb={3}>
        Booking #{booking.id?.slice(-8).toUpperCase()} · {booking.vehicleName || "Vehicle"} ·{" "}
        {dayjs(booking.startDate).format("MMM D")} → {dayjs(booking.endDate).format("MMM D, YYYY")}
      </Typography>

      {success && <Alert severity="success" sx={{ mb: 2 }}>{success}</Alert>}
      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      {bothDone && (
        <Alert severity="success" sx={{ mb: 2 }}>
          ✅ All payments received! Your booking is confirmed.
          <Button size="small" sx={{ ml: 2, textTransform: "none" }} onClick={() => navigate("/dashboard")}>
            Go to Dashboard
          </Button>
        </Alert>
      )}

      {/* Deposit Section */}
      <Paper variant="outlined" sx={{ p: 2.5, mb: 2, borderRadius: 2,
        borderColor: depositDone ? "success.main" : "divider" }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1}>
          <Typography fontWeight={700}>Security Deposit</Typography>
          <Stack direction="row" spacing={1} alignItems="center">
            <Typography fontWeight={700} color="primary">${booking.depositAmount?.toFixed(2)}</Typography>
            {depositDone && <Chip label="✅ Paid" color="success" size="small"/>}
          </Stack>
        </Stack>
        <Typography variant="caption" color="text.secondary" display="block" mb={1.5}>
          Refundable hold — released after your trip ends with no issues.
        </Typography>
        {!depositDone && (
          <Stack direction={{ xs: "column", sm: "row" }} spacing={1}>
            <Button variant="contained" fullWidth
              onClick={() => initPayment("deposit")} disabled={paying}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              💳 Pay Deposit Online
            </Button>
            <Button variant="outlined" fullWidth color="warning"
              onClick={handleCashDeposit} disabled={paying}
              sx={{ textTransform: "none", fontWeight: 600 }}>
              💵 I'll Pay Cash
            </Button>
          </Stack>
        )}
      </Paper>

      {/* Rental Fee Section */}
      <Paper variant="outlined" sx={{ p: 2.5, mb: 2, borderRadius: 2,
        borderColor: rentalDone ? "success.main" : "divider" }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1}>
          <Typography fontWeight={700}>Rental Fee</Typography>
          <Stack direction="row" spacing={1} alignItems="center">
            <Typography fontWeight={700} color="primary">${booking.grandTotal?.toFixed(2)}</Typography>
            {rentalDone && <Chip label="✅ Paid" color="success" size="small"/>}
          </Stack>
        </Stack>
        <Typography variant="caption" color="text.secondary" display="block" mb={1.5}>
          Includes tax. Covers your full rental period.
        </Typography>
        {!rentalDone && (
          <Stack direction={{ xs: "column", sm: "row" }} spacing={1}>
            <Button variant="contained" fullWidth
              onClick={() => initPayment("rental")} disabled={paying}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              💳 Pay Rental Fee Online
            </Button>
            <Button variant="outlined" fullWidth color="warning"
              onClick={handleCashRental} disabled={paying}
              sx={{ textTransform: "none", fontWeight: 600 }}>
              💵 I'll Pay Cash
            </Button>
          </Stack>
        )}
      </Paper>

      {/* Pay Both */}
      {!depositDone && !rentalDone && (
        <Paper variant="outlined" sx={{ p: 2.5, mb: 2, borderRadius: 2, backgroundColor: "primary.50" }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1.5}>
            <Typography fontWeight={700}>Pay Everything Now</Typography>
            <Typography fontWeight={700} color="primary">
              ${(booking.depositAmount + booking.grandTotal)?.toFixed(2)}
            </Typography>
          </Stack>
          <Button variant="contained" fullWidth size="large"
            onClick={() => initPayment("both")} disabled={paying}
            sx={{ textTransform: "none", fontWeight: 700, py: 1.4 }}>
            {paying ? <CircularProgress size={22} color="inherit"/> : "💳 Pay Deposit + Rental Fee"}
          </Button>
        </Paper>
      )}

      {/* Stripe Payment Form */}
      {clientSecret && (
        <Paper variant="outlined" sx={{ p: 2.5, borderRadius: 2, mt: 2 }}>
          <Typography fontWeight={700} mb={2}>
            {payMode === "both" ? "Pay Total" : payMode === "deposit" ? "Pay Deposit" : "Pay Rental Fee"}
            {" "}— ${payMode === "both"
              ? (booking.depositAmount + booking.grandTotal).toFixed(2)
              : payMode === "deposit"
              ? booking.depositAmount?.toFixed(2)
              : booking.grandTotal?.toFixed(2)}
          </Typography>
          <Elements stripe={stripePromise} options={{ clientSecret }}>
            <PaymentForm
              depositAmount={payMode === "both"
                ? booking.depositAmount + booking.grandTotal
                : payMode === "deposit"
                ? booking.depositAmount
                : booking.grandTotal}
              onSuccess={async () => {
                if (payMode === "deposit" || payMode === "both") {
                  await api.post("/api/payments/record-cash", { bookingId, type: "deposit", amount: booking.depositAmount });
                }
                if (payMode === "rental" || payMode === "both") {
                  await api.post("/api/payments/record-cash", { bookingId, type: "rental", amount: booking.grandTotal });
                }
                setClientSecret(null);
                setSuccess(payMode === "both"
                  ? "All payments received! Your booking is confirmed."
                  : payMode === "deposit"
                  ? "Deposit paid! Please also pay your rental fee to confirm booking."
                  : "Rental fee paid! Your booking is confirmed once deposit is received.");
                const r = await api.get(`/api/bookings/${bookingId}`);
                setBooking(r.data);
              }}
              onError={(e: string) => setError(e)}
              onBack={() => setClientSecret(null)}
            />
          </Elements>
        </Paper>
      )}

      <Button variant="text" sx={{ mt: 2, textTransform: "none" }} onClick={() => navigate("/dashboard")}>
        ← Back to Dashboard
      </Button>
    </Box>
  );
};

export default PaymentPage;
