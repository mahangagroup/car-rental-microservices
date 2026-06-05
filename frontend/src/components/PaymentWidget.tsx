import React, { useState, useEffect } from "react";
import {
  Box, Typography, Stack, TextField, Button, Divider, Alert,
  Chip, Card, CardContent, CircularProgress, Collapse,
  ToggleButton, ToggleButtonGroup, InputAdornment
} from "@mui/material";
import CreditCardIcon    from "@mui/icons-material/CreditCard";
import PaymentsIcon      from "@mui/icons-material/Payments";
import AppleIcon         from "@mui/icons-material/Apple";
import GoogleIcon        from "@mui/icons-material/Google";
import CheckCircleIcon   from "@mui/icons-material/CheckCircle";
import HourglassTopIcon  from "@mui/icons-material/HourglassTop";
import axios from "axios";
import {
  useStripe, useElements,
  PaymentElement, Elements
} from "@stripe/react-stripe-js";
import { loadStripe } from "@stripe/stripe-js";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "");

type PaymentMethod = "CARD_ONLY" | "CASH_ONLY" | "SPLIT";

type Props = {
  bookingId:   string;
  totalAmount: number;
  purpose?:    string;  // DEPOSIT, BALANCE, PARTIAL
  onSuccess?:  () => void;
};

// ── Inner Stripe form ────────────────────────────────────────────────────────
const StripePaymentForm: React.FC<{
  clientSecret: string;
  cardAmount:   number;
  cashAmount:   number;
  onSuccess:    () => void;
}> = ({ clientSecret, cardAmount, cashAmount, onSuccess }) => {
  const stripe   = useStripe();
  const elements = useElements();
  const [loading, setLoading] = useState(false);
  const [error,   setError]   = useState<string | null>(null);

  const handlePay = async () => {
    if (!stripe || !elements) return;
    setLoading(true); setError(null);
    const { error } = await stripe.confirmPayment({
      elements,
      confirmParams: { return_url: window.location.href },
      redirect: "if_required",
    });
    if (error) {
      setError(error.message || "Payment failed");
      setLoading(false);
    } else {
      onSuccess();
    }
  };

  return (
    <Box>
      <PaymentElement options={{
        layout: "tabs",
        // Apple Pay and Google Pay appear automatically via wallets
        wallets: { applePay: "auto", googlePay: "auto" }
      }}/>

      {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}

      <Button fullWidth variant="contained" size="large" onClick={handlePay}
        disabled={loading || !stripe}
        sx={{ mt: 2, fontWeight: 700, borderRadius: 2, py: 1.5 }}>
        {loading ? <CircularProgress size={22} color="inherit"/> :
          cashAmount > 0
            ? `Pay $${cardAmount.toFixed(2)} by Card / Apple Pay`
            : `Pay $${cardAmount.toFixed(2)}`}
      </Button>

      <Stack direction="row" spacing={1} justifyContent="center" mt={1.5}>
        <CreditCardIcon sx={{ fontSize: 18, color: "text.secondary" }}/>
        <AppleIcon      sx={{ fontSize: 18, color: "text.secondary" }}/>
        <GoogleIcon     sx={{ fontSize: 18, color: "#4285f4" }}/>
        <Typography variant="caption" color="text.secondary">
          Cards, Apple Pay & Google Pay accepted
        </Typography>
      </Stack>
    </Box>
  );
};

// ── Main Payment Widget ───────────────────────────────────────────────────────
const PaymentWidget: React.FC<Props> = ({
  bookingId, totalAmount, purpose = "DEPOSIT", onSuccess
}) => {
  const [method,       setMethod]       = useState<PaymentMethod>("CARD_ONLY");
  const [cashAmount,   setCashAmount]   = useState<string>("");
  const [cashNotes,    setCashNotes]    = useState("");
  const [clientSecret, setClientSecret] = useState<string | null>(null);
  const [cardAmount,   setCardAmount]   = useState(totalAmount);
  const [loading,      setLoading]      = useState(false);
  const [error,        setError]        = useState<string | null>(null);
  const [cashSubmitted,setCashSubmitted] = useState(false);
  const [cashPaymentId,setCashPaymentId] = useState<string | null>(null);
  const [success,      setSuccess]      = useState(false);

  const cashNum = parseFloat(cashAmount) || 0;
  const remaining = Math.max(0, totalAmount - cashNum);

  // Create Stripe PaymentIntent when ready
  const createIntent = async () => {
    setLoading(true); setError(null);
    try {
      const res = await axios.post("/api/payments/create-intent", {
        bookingId,
        amount:     totalAmount,
        cashAmount: method === "SPLIT" ? cashNum : 0,
        currency:   "usd",
      });

      if (res.data.status === "CASH_ONLY") {
        setSuccess(true);
        onSuccess?.();
        return;
      }

      setClientSecret(res.data.clientSecret);
      setCardAmount(res.data.cardAmount);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Could not initialize payment");
    } finally { setLoading(false); }
  };

  // Submit cash payment claim
  const submitCash = async () => {
    setLoading(true); setError(null);
    try {
      const res = await axios.post("/api/payments/cash/submit", {
        bookingId,
        amount:  cashNum,
        purpose,
        notes:   cashNotes,
      });
      setCashPaymentId(res.data.cashPaymentId);
      setCashSubmitted(true);

      // If split, also create card intent for remainder
      if (method === "SPLIT" && remaining > 0) {
        await createIntent();
      } else {
        // Cash only — done
        setSuccess(true);
        onSuccess?.();
      }
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to submit cash payment");
    } finally { setLoading(false); }
  };

  const handleProceed = async () => {
    if (method === "CARD_ONLY") {
      await createIntent();
    } else {
      await submitCash();
    }
  };

  if (success) return (
    <Card sx={{ backgroundColor: "#f0fdf4", border: "1px solid #86efac" }}>
      <CardContent>
        <Stack direction="row" spacing={1.5} alignItems="center">
          <CheckCircleIcon sx={{ color: "#22c55e", fontSize: 32 }}/>
          <Box>
            <Typography fontWeight={700}>Payment Submitted</Typography>
            <Typography variant="body2" color="text.secondary">
              {method === "CASH_ONLY"
                ? "Cash payment pending admin approval."
                : "Card payment complete. Cash portion pending admin approval."}
            </Typography>
          </Box>
        </Stack>
      </CardContent>
    </Card>
  );

  return (
    <Box>
      {/* Total due */}
      <Card sx={{ backgroundColor: "#f8fafc", mb: 2.5 }}>
        <CardContent sx={{ py: 1.5 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Typography variant="body2" color="text.secondary">
              {purpose === "DEPOSIT" ? "Deposit due" : "Amount due"}
            </Typography>
            <Typography variant="h5" fontWeight={800} color="primary.main">
              ${totalAmount.toFixed(2)}
            </Typography>
          </Stack>
        </CardContent>
      </Card>

      {/* Payment method toggle */}
      <Typography variant="subtitle2" fontWeight={600} mb={1}>
        How would you like to pay?
      </Typography>
      <ToggleButtonGroup value={method} exclusive size="small"
        onChange={(_, v) => { if (v) { setMethod(v); setClientSecret(null); setCashSubmitted(false); }}}
        sx={{ mb: 2.5, width: "100%" }}>
        <ToggleButton value="CARD_ONLY" sx={{ flex: 1, textTransform: "none", py: 1 }}>
          <Stack direction="row" spacing={0.5} alignItems="center">
            <CreditCardIcon sx={{ fontSize: 18 }}/>
            <span>Card / Apple Pay</span>
          </Stack>
        </ToggleButton>
        <ToggleButton value="SPLIT" sx={{ flex: 1, textTransform: "none", py: 1 }}>
          <Stack direction="row" spacing={0.5} alignItems="center">
            <PaymentsIcon sx={{ fontSize: 18 }}/>
            <span>Cash + Card</span>
          </Stack>
        </ToggleButton>
        <ToggleButton value="CASH_ONLY" sx={{ flex: 1, textTransform: "none", py: 1 }}>
          <Stack direction="row" spacing={0.5} alignItems="center">
            <PaymentsIcon sx={{ fontSize: 18 }}/>
            <span>Cash Only</span>
          </Stack>
        </ToggleButton>
      </ToggleButtonGroup>

      {/* Cash input — for CASH_ONLY and SPLIT */}
      <Collapse in={method === "SPLIT" || method === "CASH_ONLY"}>
        <Box sx={{ p: 2, backgroundColor: "#fffbeb", border: "1px solid #fde68a",
          borderRadius: 2, mb: 2 }}>
          <Typography variant="subtitle2" fontWeight={600} mb={1.5}>
            💵 Cash Payment Details
          </Typography>
          <TextField
            fullWidth
            label={method === "CASH_ONLY" ? "Cash amount" : "How much are you paying in cash?"}
            type="number"
            value={cashAmount}
            onChange={e => setCashAmount(e.target.value)}
            InputProps={{
              startAdornment: <InputAdornment position="start">$</InputAdornment>,
              inputProps: { min: 0, max: totalAmount, step: "0.01" }
            }}
            helperText={
              method === "SPLIT" && cashNum > 0
                ? `Remaining $${remaining.toFixed(2)} will be charged to your card`
                : "Enter the amount you will pay in cash"
            }
            sx={{ mb: 1.5 }}
          />
          <TextField
            fullWidth
            label="Notes (optional)"
            value={cashNotes}
            onChange={e => setCashNotes(e.target.value)}
            placeholder="e.g. Paying at pickup, already paid in person..."
            size="small"
          />

          {method === "SPLIT" && cashNum > 0 && remaining > 0 && (
            <Box sx={{ mt: 1.5, p: 1.5, backgroundColor: "white",
              borderRadius: 1.5, border: "1px solid #e5e7eb" }}>
              <Stack direction="row" justifyContent="space-between" mb={0.5}>
                <Typography variant="caption" color="text.secondary">Cash (pending approval)</Typography>
                <Typography variant="caption" fontWeight={600}>${cashNum.toFixed(2)}</Typography>
              </Stack>
              <Stack direction="row" justifyContent="space-between">
                <Typography variant="caption" color="text.secondary">Card / Apple Pay</Typography>
                <Typography variant="caption" fontWeight={600}>${remaining.toFixed(2)}</Typography>
              </Stack>
              <Divider sx={{ my: 0.75 }}/>
              <Stack direction="row" justifyContent="space-between">
                <Typography variant="caption" fontWeight={700}>Total</Typography>
                <Typography variant="caption" fontWeight={700}>${totalAmount.toFixed(2)}</Typography>
              </Stack>
            </Box>
          )}

          {cashSubmitted && (
            <Alert severity="info" icon={<HourglassTopIcon/>} sx={{ mt: 1.5, fontSize: "0.8rem" }}>
              Cash payment submitted — pending admin approval.
              {remaining > 0 && " Please complete card payment below."}
            </Alert>
          )}
        </Box>
      </Collapse>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      {/* Card payment form (Stripe) */}
      {clientSecret ? (
        <Elements stripe={stripePromise} options={{ clientSecret }}>
          <StripePaymentForm
            clientSecret={clientSecret}
            cardAmount={cardAmount}
            cashAmount={cashNum}
            onSuccess={() => { setSuccess(true); onSuccess?.(); }}
          />
        </Elements>
      ) : (
        // Proceed button — shows before Stripe form is initialized
        !cashSubmitted || method === "SPLIT" ? (
          <Button fullWidth variant="contained" size="large"
            onClick={handleProceed}
            disabled={
              loading ||
              (method !== "CARD_ONLY" && (cashNum <= 0 || cashNum > totalAmount))
            }
            sx={{ fontWeight: 700, borderRadius: 2, py: 1.5 }}>
            {loading ? <CircularProgress size={22} color="inherit"/> :
              method === "CASH_ONLY"   ? "Submit Cash Payment" :
              method === "SPLIT"       ? "Continue to Card Payment →" :
              "Continue to Payment →"}
          </Button>
        ) : null
      )}

      <Typography variant="caption" color="text.secondary"
        display="block" textAlign="center" mt={1.5}>
        🔒 Payments secured by Stripe · Apple Pay & Google Pay supported
      </Typography>
    </Box>
  );
};

export default PaymentWidget;
