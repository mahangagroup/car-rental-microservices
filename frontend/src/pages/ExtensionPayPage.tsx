import React, { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import {
  Box, Typography, Paper, Stack, Button, Divider,
  Alert, CircularProgress, Chip
} from "@mui/material";
import CreditCardIcon  from "@mui/icons-material/CreditCard";
import LocalAtmIcon    from "@mui/icons-material/LocalAtm";
import AccountBalanceIcon from "@mui/icons-material/AccountBalance";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import { loadStripe } from "@stripe/stripe-js";
import { Elements, PaymentElement, useStripe, useElements } from "@stripe/react-stripe-js";
import api from "../api/client";
import dayjs from "dayjs";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "pk_live_51NpNayEfIWnhA9dgEUBNBdS1na4tubAgmC1yn0g2cR9QLV15yUBmKmPe5jQhufU2Btqcz7gZGIRyodxHhHnjOX0Y005zXtpWfH");

const CardForm: React.FC<{ clientSecret: string; bookingId: string; onSuccess: () => void }> = ({ clientSecret, bookingId, onSuccess }) => {
  const stripe   = useStripe();
  const elements = useElements();
  const [paying, setPaying] = useState(false);
  const [error,  setError]  = useState<string|null>(null);

  const handlePay = async () => {
    if (!stripe || !elements) return;
    setPaying(true); setError(null);
    const { error: stripeErr } = await stripe.confirmPayment({
      elements,
      redirect: "if_required",
    });
    if (stripeErr) { setError(stripeErr.message || "Payment failed"); setPaying(false); return; }
    await api.post("/api/payments/confirm-extension", { bookingId, method: "CARD" });
    onSuccess();
    setPaying(false);
  };

  return (
    <Stack spacing={2}>
      <PaymentElement/>
      {/* CARD_SAVE_NOTICE */}
      <Typography variant="caption" color="text.secondary" sx={{ display: "block", mt: 1.5 }}>
        By paying, you agree that MCR may save this card and charge it for future rental extensions you request.
        You can ask us to remove your saved card at any time.
      </Typography>
      {error && <Alert severity="error">{error}</Alert>}
      <Button fullWidth variant="contained" size="large" disabled={paying}
        onClick={handlePay}
        sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.5 }}>
        {paying ? <CircularProgress size={22} color="inherit"/> : "Pay Now →"}
      </Button>
    </Stack>
  );
};

const ExtensionPayPage: React.FC = () => {
  const { bookingId } = useParams<{ bookingId: string }>();
  const navigate = useNavigate();
  const { isAuthenticated, roles, accessToken } = useAuth() as any;
  const isAdmin = roles?.includes("ADMIN") || roles?.includes("DELEGATE_FINANCIAL");
  const [booking,      setBooking]      = useState<any>(null);
  const [loading,      setLoading]      = useState(true);
  const [method,       setMethod]       = useState<"CARD"|"CASH"|"DEPOSIT"|null>(null);
  const [clientSecret, setClientSecret] = useState<string|null>(null);
  const [success,      setSuccess]      = useState(false);
  const [cashPending,  setCashPending]  = useState(false);
  const [error,        setError]        = useState<string|null>(null);
  const [processing,   setProcessing]   = useState(false);
  const [authChecked,  setAuthChecked]  = useState(false);

  useEffect(() => {
    // Wait a tick for auth state to hydrate from localStorage
    const timer = setTimeout(() => setAuthChecked(true), 100);
    return () => clearTimeout(timer);
  }, []);

  useEffect(() => {
    if (!authChecked) return;
    if (!accessToken) {
      navigate(`/login?redirect=/pay-extension/${bookingId}`);
      return;
    }
    api.get(`/api/bookings/${bookingId}`)
      .then(r => setBooking(r.data))
      .catch(() => setError("Booking not found."))
      .finally(() => setLoading(false));
  }, [authChecked, bookingId]);

  const handleSelectCard = async () => {
    setMethod("CARD"); setError(null);
    try {
      const r = await api.post("/api/payments/create-extension-intent", { bookingId });
      setClientSecret(r.data.clientSecret);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to create payment.");
    }
  };

  const handleCash = async () => {
    setProcessing(true); setError(null);
    try {
      const r = await api.post("/api/payments/confirm-extension", { bookingId, method: "CASH" });
      if (r.data?.status === "pending_cash") {
        setCashPending(true);
      } else {
        setSuccess(true);
      }
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed.");
    } finally { setProcessing(false); }
  };

  const handleDeposit = async () => {
    setProcessing(true); setError(null);
    try {
      await api.post("/api/payments/confirm-extension", { bookingId, method: "DEPOSIT" });
      setSuccess(true);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed.");
    } finally { setProcessing(false); }
  };

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress/></Box>;

  if (cashPending) return (
    <Box maxWidth={500} mx="auto" px={2} py={8} textAlign="center">
      <Typography fontSize="3rem" mb={1}>💵</Typography>
      <Typography variant="h5" fontWeight={700} mb={1}>Cash Payment Registered</Typography>
      <Typography color="text.secondary" mb={3}>
        Your cash payment request has been submitted. MCR will confirm your extension
        once the cash is collected. You'll receive your updated contract by email.
      </Typography>
      <Button variant="contained" onClick={() => navigate("/dashboard")}
        sx={{ textTransform: "none", borderRadius: 2 }}>
        Go to Dashboard
      </Button>
    </Box>
  );

  if (success) return (
    <Box maxWidth={500} mx="auto" px={2} py={8} textAlign="center">
      <CheckCircleIcon sx={{ fontSize: 64, color: "success.main", mb: 2 }}/>
      <Typography variant="h5" fontWeight={700} mb={1}>Trip Extended!</Typography>
      <Typography color="text.secondary" mb={3}>
        Your trip has been successfully extended. Your updated contract will be emailed to you.
      </Typography>
      <Button variant="contained" onClick={() => navigate("/dashboard")}
        sx={{ textTransform: "none", borderRadius: 2 }}>
        Go to Dashboard
      </Button>
    </Box>
  );

  const hasOutstanding = booking && (
    ["PENDING_PAYMENT", "BALANCE_DUE"].includes(booking.extensionPaymentStatus) ||
    (booking.extensionAmountDue > 0 && booking.extensionPaymentStatus !== "PAID") ||
    (booking.pendingExtensionTotal > 0 && booking.extensionPaymentStatus !== "PAID")
  );

  if (!booking || !hasOutstanding) return (
    <Box maxWidth={500} mx="auto" px={2} py={8} textAlign="center">
      <Alert severity="info">No pending extension found for this booking.</Alert>
      <Button sx={{ mt: 2, textTransform: "none" }} onClick={() => navigate("/login")}>
        Go to Login
      </Button>
    </Box>
  );

  const newEnd   = booking.pendingExtensionEndDate ? dayjs(booking.pendingExtensionEndDate) : null;
  const currEnd  = booking.endDate ? dayjs(booking.endDate) : null;
  const addDays  = newEnd && currEnd ? newEnd.diff(currEnd, "day") : 0;
  const total    = booking.pendingExtensionTotal || booking.extensionAmountDue || 0;
  const cost     = booking.pendingExtensionCost  || 0;
  const tax      = booking.pendingExtensionTax   || 0;
  const deposit  = booking.depositAmount         || 0;
  const canUseDeposit = deposit >= total;

  const handleAdminRecord = async (type: "CARD" | "CASH") => {
    setProcessing(true); setError(null);
    try {
      await api.put(`/api/bookings/${bookingId}`, {
        extensionPaymentStatus: "PAID",
        rentalCardPaid: type === "CARD" ? (booking.rentalCardPaid || 0) + total : booking.rentalCardPaid,
        rentalCashPaid: type === "CASH" ? (booking.rentalCashPaid || 0) + total : booking.rentalCashPaid,
      });
      setSuccess(true);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to record payment.");
    } finally { setProcessing(false); }
  };

  return (
    <Box maxWidth={540} mx="auto" px={2} py={4}>
      <Typography variant="h5" fontWeight={800} mb={0.5}>Trip Extension Payment</Typography>
      <Typography color="text.secondary" mb={3}>
        Choose how you'd like to pay for your trip extension.
      </Typography>

      {error && <Alert severity="error" onClose={() => setError(null)} sx={{ mb: 2 }}>{error}</Alert>}

      {/* Summary */}
      <Paper variant="outlined" sx={{ p: 2.5, borderRadius: 2, mb: 3 }}>
        <Typography variant="subtitle2" fontWeight={700} mb={1.5}>Extension Summary</Typography>
        <Stack spacing={0.8}>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">Booking</Typography>
            <Typography variant="body2" fontWeight={600}>#{bookingId?.slice(-8).toUpperCase()}</Typography>
          </Stack>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">Current End Date</Typography>
            <Typography variant="body2">{currEnd?.format("MMM D, YYYY")}</Typography>
          </Stack>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">New End Date</Typography>
            <Typography variant="body2" fontWeight={600} color="primary.main">
              {newEnd?.format("MMM D, YYYY")}
            </Typography>
          </Stack>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">Additional Days</Typography>
            <Typography variant="body2">{addDays} day{addDays !== 1 ? "s" : ""}</Typography>
          </Stack>
          <Divider sx={{ my: 0.5 }}/>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">Extension Cost</Typography>
            <Typography variant="body2">${cost.toFixed(2)}</Typography>
          </Stack>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">Tax (8.25%)</Typography>
            <Typography variant="body2">${tax.toFixed(2)}</Typography>
          </Stack>
          <Divider sx={{ my: 0.5 }}/>
          <Stack direction="row" justifyContent="space-between">
            <Typography fontWeight={700}>Total Due</Typography>
            <Typography fontWeight={700} color="primary.main">${total.toFixed(2)}</Typography>
          </Stack>
        </Stack>
      </Paper>

      {/* Admin record payment panel */}
      {isAdmin && (
        <Paper variant="outlined" sx={{ p: 2.5, mb: 3, borderRadius: 2,
          borderColor: "warning.main", backgroundColor: "#fff8e1" }}>
          <Typography variant="subtitle2" fontWeight={700} mb={0.5} color="warning.dark">
            Admin — Record Payment
          </Typography>
          <Typography variant="caption" color="text.secondary" display="block" mb={2}>
            Record payment on behalf of customer for ${total.toFixed(2)}.
          </Typography>
          <Stack direction="row" spacing={1.5}>
            <Button variant="contained" color="success" fullWidth disabled={processing}
              onClick={() => handleAdminRecord("CARD")}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              💳 Record Card
            </Button>
            <Button variant="outlined" fullWidth disabled={processing}
              onClick={() => handleAdminRecord("CASH")}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              💵 Record Cash
            </Button>
          </Stack>
          <Button size="small" sx={{ mt: 1.5, textTransform: "none" }}
            onClick={() => navigate(`/admin/bookings/${bookingId}`)}>
            ← Back to booking detail
          </Button>
        </Paper>
      )}

      {/* Payment Options */}
      {!method && !isAdmin && (
        <Stack spacing={2}>
          <Typography variant="subtitle2" fontWeight={700}>Select Payment Method</Typography>

          <Button fullWidth variant="outlined" size="large" startIcon={<CreditCardIcon/>}
            onClick={handleSelectCard}
            sx={{ textTransform: "none", borderRadius: 2, py: 1.5, justifyContent: "flex-start", px: 3 }}>
            <Box textAlign="left">
              <Typography fontWeight={700}>Pay by Card</Typography>
              <Typography variant="caption" color="text.secondary">Visa, Mastercard, Amex — secure payment</Typography>
            </Box>
          </Button>

          <Button fullWidth variant="outlined" size="large" startIcon={<AccountBalanceIcon/>}
            disabled={!canUseDeposit} onClick={handleDeposit}
            sx={{ textTransform: "none", borderRadius: 2, py: 1.5, justifyContent: "flex-start", px: 3 }}>
            <Box textAlign="left">
              <Typography fontWeight={700}>Use Security Deposit</Typography>
              <Typography variant="caption" color="text.secondary">
                {canUseDeposit
                  ? `Available deposit: $${deposit.toFixed(2)} — enough to cover $${total.toFixed(2)}`
                  : `Deposit ($${deposit.toFixed(2)}) is less than amount due ($${total.toFixed(2)})`}
              </Typography>
            </Box>
          </Button>

          <Button fullWidth variant="outlined" size="large" startIcon={<LocalAtmIcon/>}
            onClick={handleCash}
            sx={{ textTransform: "none", borderRadius: 2, py: 1.5, justifyContent: "flex-start", px: 3 }}>
            <Box textAlign="left">
              <Typography fontWeight={700}>Pay Cash</Typography>
              <Typography variant="caption" color="text.secondary">
                Pay ${total.toFixed(2)} in cash to the MCR agent — extension confirmed immediately
              </Typography>
            </Box>
          </Button>
        </Stack>
      )}

      {/* Card payment form */}
      {method === "CARD" && clientSecret && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
            <Typography fontWeight={700}>Pay ${total.toFixed(2)} by Card</Typography>
            <Button size="small" onClick={() => { setMethod(null); setClientSecret(null); }}
              sx={{ textTransform: "none" }}>Change</Button>
          </Stack>
          <Elements stripe={stripePromise} options={{ clientSecret }}>
            <CardForm clientSecret={clientSecret} bookingId={bookingId!} onSuccess={() => setSuccess(true)}/>
          </Elements>
        </Paper>
      )}

      {method === "CARD" && !clientSecret && (
        <Box textAlign="center" py={3}><CircularProgress/></Box>
      )}
    </Box>
  );
};

export default ExtensionPayPage;
