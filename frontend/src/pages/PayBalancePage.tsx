import React, { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import {
  Box, Typography, Paper, Button, Stack, Divider,
  CircularProgress, Alert
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import api from "../api/client";
import { loadStripe } from "@stripe/stripe-js";
import { Elements, CardElement, useStripe, useElements } from "@stripe/react-stripe-js";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY);

const PayBalanceForm: React.FC<{ booking: any; onSuccess: () => void }> = ({ booking, onSuccess }) => {
  const stripe    = useStripe();
  const elements  = useElements();
  const [processing, setProcessing] = useState(false);
  const [error, setError]           = useState<string | null>(null);

  const handlePay = async () => {
    if (!stripe || !elements) return;
    setProcessing(true); setError(null);
    try {
      const { data } = await api.post("/api/payments/pay-balance", { bookingId: booking.id });
      const result = await stripe.confirmCardPayment(data.clientSecret, {
        payment_method: { card: elements.getElement(CardElement)! }
      });
      if (result.error) {
        setError(result.error.message || "Payment failed.");
      } else {
        onSuccess();
      }
    } catch (e: any) {
      setError(e?.response?.data?.error || "Payment failed.");
    } finally {
      setProcessing(false); }
  };

  const searchParams = new URLSearchParams(window.location.search);
  const isDeposit = searchParams.get("type") === "deposit";
  const totalPaid = (booking?.rentalCashPaid || 0) + (booking?.rentalCardPaid || 0);
  const balanceDue = isDeposit
    ? (booking?.depositAmount || 0) - (booking?.depositCashPaid || 0) - (booking?.depositCardPaid || 0)
    : Math.max(0, (booking?.grandTotal || 0) - totalPaid);

  const handlePay2 = async () => {
    if (!stripe || !elements) return;
    setProcessing(true); setError(null);
    try {
      const endpoint = isDeposit ? "/api/payments/pay-deposit" : "/api/payments/pay-balance";
      const { data } = await api.post(endpoint, { bookingId: booking.id, amount: balanceDue });
      const result = await stripe.confirmCardPayment(data.clientSecret, {
        payment_method: { card: elements.getElement(CardElement)! }
      });
      if (result.error) {
        setError(result.error.message || "Payment failed.");
      } else {
        onSuccess();
      }
    } catch (e: any) {
      setError(e?.response?.data?.error || "Payment failed.");
    } finally { setProcessing(false); }
  };

  if (balanceDue <= 0.01) return (
    <Box maxWidth={480} mx="auto" px={2} py={8} textAlign="center">
      <Typography variant="h6">No balance due on this booking.</Typography>
      <Button sx={{ mt: 2, textTransform: "none" }} onClick={() => navigate("/dashboard")}>
        Go to Dashboard
      </Button>
    </Box>
  );

  return (
    <Stack spacing={2}>
      <Paper variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
        <Typography variant="caption" color="text.secondary">Balance Due</Typography>
        <Typography variant="h5" fontWeight={700} color="error.main">
          ${balanceDue.toFixed(2)}
        </Typography>
        <Typography variant="caption" color="text.secondary">
          Booking #{booking.id?.slice(-8).toUpperCase()} · {booking.vehicleName || "Vehicle"}
        </Typography>
      </Paper>

      <Paper variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
        <Typography variant="subtitle2" fontWeight={600} mb={1}>Card Details</Typography>
        <CardElement options={{ style: { base: { fontSize: "16px" } } }} />
      </Paper>

      {error && <Alert severity="error">{error}</Alert>}

      <Button variant="contained" size="large" onClick={handlePay}
        disabled={processing || !stripe}
        sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
        {processing ? <CircularProgress size={20} color="inherit" /> :
          `Pay $${balanceDue.toFixed(2)}`}
      </Button>
    </Stack>
  );
};

const PayBalancePage: React.FC = () => {
  const { bookingId } = useParams<{ bookingId: string }>();
  const navigate      = useNavigate();
  const [booking, setBooking] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [success, setSuccess] = useState(false);
  const [error, setError]     = useState<string | null>(null);

  useEffect(() => {
    api.get(`/api/bookings/${bookingId}`)
      .then(r => setBooking(r.data))
      .catch(() => setError("Booking not found."))
      .finally(() => setLoading(false));
  }, [bookingId]);

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress /></Box>;
  if (error)   return <Box maxWidth={480} mx="auto" px={2} mt={8}><Alert severity="error">{error}</Alert></Box>;

  if (success) return (
    <Box maxWidth={480} mx="auto" px={2} py={8} textAlign="center">
      <CheckCircleIcon sx={{ fontSize: 64, color: "success.main", mb: 2 }} />
      <Typography variant="h5" fontWeight={700} mb={1}>Payment Successful!</Typography>
      <Typography color="text.secondary" mb={3}>Your balance has been cleared.</Typography>
      <Button variant="contained" onClick={() => navigate("/dashboard")}
        sx={{ textTransform: "none", borderRadius: 2 }}>
        Go to Dashboard
      </Button>
    </Box>
  );

  if (!booking) return (
    <Box maxWidth={480} mx="auto" px={2} py={8} textAlign="center">
      <Typography variant="h6">No balance due on this booking.</Typography>
      <Button sx={{ mt: 2, textTransform: "none" }} onClick={() => navigate("/dashboard")}>
        Go to Dashboard
      </Button>
    </Box>
  );

  return (
    <Box maxWidth={480} mx="auto" px={2} py={4}>
      <Typography variant="h5" fontWeight={700} mb={3}>Pay Outstanding Balance</Typography>
      <Elements stripe={stripePromise}>
        <PayBalanceForm booking={booking} onSuccess={() => setSuccess(true)} />
      </Elements>
    </Box>
  );
};

export default PayBalancePage;
