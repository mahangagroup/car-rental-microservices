import React, { useState, useEffect } from "react";
import {
  Dialog, DialogTitle, DialogContent, DialogActions,
  Button, Stack, Typography, Alert, Divider, Box,
  Chip, CircularProgress, Stepper, Step, StepLabel,
  ToggleButton, ToggleButtonGroup, FormControlLabel,
  Switch, Tooltip
} from "@mui/material";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { loadStripe } from "@stripe/stripe-js";
import { Elements, PaymentElement, useStripe, useElements } from "@stripe/react-stripe-js";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import SpeedIcon from "@mui/icons-material/Speed";
import LocalTaxiIcon from "@mui/icons-material/LocalTaxi";
import InfoOutlinedIcon from "@mui/icons-material/InfoOutlined";
import dayjs, { Dayjs } from "dayjs";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "pk_test_placeholder");

type Props = {
  open: boolean;
  onClose: () => void;
  vehicleId: string;
  onBooked?: (bookingId: string) => void;
  dailyRate?: number;
  weeklyRate?: number;
  monthlyRate?: number;
  mileageType?: string;
  milesPerDay?: number;
  extraMileRate?: number;
  rideshareEligible?: boolean;
};

type Estimate = {
  days: number;
  rentalType: string;
  basePrice: number;
  discountPercent: number;
  totalPrice: number;
  taxAmount: number;
  grandTotal: number;
  depositAmount: number;
  mileageOption: string;
};

// ─── Stripe Payment Form ─────────────────────────────────────────────────────
const PaymentForm: React.FC<{
  depositAmount: number;
  onSuccess: () => void;
  onError: (msg: string) => void;
  onBack: () => void;
}> = ({ depositAmount, onSuccess, onError, onBack }) => {
  const stripe   = useStripe();
  const elements = useElements();
  const [paying, setPaying] = useState(false);

  const handlePay = async () => {
    if (!stripe || !elements) return;
    setPaying(true);
    const result = await stripe.confirmPayment({
      elements,
      confirmParams: { return_url: window.location.href },
      redirect: "if_required",
    });
    if (result.error) {
      onError(result.error.message || "Payment failed.");
    } else if (result.paymentIntent?.status === "succeeded") {
      onSuccess();
    }
    setPaying(false);
  };

  return (
    <Stack spacing={3}>
      <Box sx={{ p: 2, backgroundColor: "warning.50", borderRadius: 2, border: "1px solid", borderColor: "warning.200" }}>
        <Typography variant="body2" color="text.secondary">Security Deposit Due Now</Typography>
        <Typography variant="h5" fontWeight={700} color="warning.dark">${depositAmount.toFixed(2)}</Typography>
        <Typography variant="caption" color="text.secondary">Held and returned after vehicle return. No deposit for extensions.</Typography>
      </Box>
      <PaymentElement />
      <Stack direction="row" spacing={2}>
        <Button variant="outlined" onClick={onBack} disabled={paying} sx={{ textTransform: "none" }}>Back</Button>
        <Button fullWidth variant="contained" onClick={handlePay} disabled={paying || !stripe} sx={{ textTransform: "none", fontWeight: 600 }}>
          {paying ? <CircularProgress size={22} color="inherit" /> : `Pay Deposit $${depositAmount.toFixed(2)}`}
        </Button>
      </Stack>
    </Stack>
  );
};

// ─── Main BookingDialog ───────────────────────────────────────────────────────
const BookingDialog: React.FC<Props> = ({
  open, onClose, vehicleId, onBooked,
  dailyRate = 0, weeklyRate, monthlyRate,
  mileageType = "UNLIMITED", milesPerDay, extraMileRate,
  rideshareEligible = false,
}) => {
  const { userId, depositAmount: userDeposit } = useAuth();
  const TAX_RATE = 8.25;

  const [step, setStep]               = useState(0);
  const [start, setStart]             = useState<Dayjs | null>(dayjs());
  const [end, setEnd]                 = useState<Dayjs | null>(dayjs().add(1, "day"));
  const [rentalType, setRentalType]   = useState("DAILY");
  const [mileageOption, setMileageOption] = useState(mileageType === "UNLIMITED" ? "UNLIMITED" : "LIMITED");
  const [rideshare, setRideshare]     = useState(false);
  const [estimate, setEstimate]       = useState<Estimate | null>(null);
  const [loading, setLoading]         = useState(false);
  const [error, setError]             = useState<string | null>(null);
  const [clientSecret, setClientSecret] = useState<string | null>(null);
  const [bookingId, setBookingId]     = useState<string | null>(null);

  const depositAmount = userDeposit ?? 100;

  useEffect(() => {
    if (!open) {
      setStep(0); setEstimate(null); setClientSecret(null);
      setBookingId(null); setError(null); setRideshare(false);
    }
  }, [open]);

  // Auto-set unlimited miles for rideshare
  useEffect(() => {
    if (rideshare) setMileageOption("UNLIMITED");
  }, [rideshare]);

  const computeEstimate = () => {
    if (!start || !end) return;
    if (!end.isAfter(start)) { setError("End date must be after start date."); return; }
    setError(null);

    const days = Math.max(1, end.diff(start, "day"));
    let base = 0;

    if (rentalType === "WEEKLY" && weeklyRate) {
      const weeks = Math.max(1, Math.floor(days / 7));
      base = weeklyRate * weeks;
    } else if (rentalType === "MONTHLY" && monthlyRate) {
      const months = Math.max(1, Math.floor(days / 30));
      base = monthlyRate * months;
    } else {
      base = dailyRate * days;
    }

    const discount   = days >= 30 ? 20 : days >= 7 ? 10 : 0;
    const total      = base * (1 - discount / 100);
    const tax        = total * (TAX_RATE / 100);
    const grandTotal = total + tax;
    const effMileage = rideshare ? "UNLIMITED" : mileageOption;

    setEstimate({ days, rentalType, basePrice: base, discountPercent: discount, totalPrice: total, taxAmount: tax, grandTotal, depositAmount, mileageOption: effMileage });
  };

  const proceedToPayment = async () => {
    if (!estimate) return;
    setLoading(true); setError(null);
    try {
      const bookingRes = await api.post("/api/bookings", {
        userId:          userId ?? "unknown",
        vehicleId,
        startDate:       start!.toISOString(),
        endDate:         end!.toISOString(),
        rentalType,
        mileageOption:   rideshare ? "UNLIMITED" : mileageOption,
        rideshareBooking: rideshare,
      });
      const createdId = bookingRes.data.id || "";
      setBookingId(createdId);

      const intentRes = await api.post("/api/payments/create-intent", {
        amount: depositAmount, bookingId: createdId,
      });
      setClientSecret(intentRes.data.clientSecret);
      setStep(1);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to create booking.");
    } finally {
      setLoading(false);
    }
  };

  const STEPS = ["Configure Rental", "Pay Deposit", "Confirmed"];

  return (
    <Dialog open={open} onClose={step < 2 ? onClose : undefined} maxWidth="sm" fullWidth>
      <DialogTitle>
        <Typography variant="h6" fontWeight={700}>Book Vehicle</Typography>
        <Stepper activeStep={step} sx={{ mt: 1.5 }}>
          {STEPS.map(l => <Step key={l}><StepLabel>{l}</StepLabel></Step>)}
        </Stepper>
      </DialogTitle>

      <DialogContent>
        <Stack spacing={2} mt={1}>

          {/* ── Step 0: Configure ── */}
          {step === 0 && (
            <>
              {/* Rental type */}
              <Box>
                <Typography variant="subtitle2" mb={1}>Rental Type</Typography>
                <ToggleButtonGroup
                  value={rentalType}
                  exclusive
                  onChange={(_, v) => { if (v) { setRentalType(v); setEstimate(null); }}}
                  size="small"
                  fullWidth
                >
                  <ToggleButton value="DAILY">Daily{dailyRate ? ` ($${dailyRate}/day)` : ""}</ToggleButton>
                  {weeklyRate && <ToggleButton value="WEEKLY">Weekly (${weeklyRate}/wk)</ToggleButton>}
                  {monthlyRate && <ToggleButton value="MONTHLY">Monthly (${monthlyRate}/mo)</ToggleButton>}
                </ToggleButtonGroup>
              </Box>

              {/* Dates */}
              <DatePicker
                label="Start date"
                value={start}
                onChange={v => { setStart(v); setEstimate(null); }}
                minDate={dayjs()}
                slotProps={{ textField: { fullWidth: true } }}
              />
              <DatePicker
                label="End date"
                value={end}
                onChange={v => { setEnd(v); setEstimate(null); }}
                minDate={start?.add(1, "day") ?? dayjs().add(1, "day")}
                slotProps={{ textField: { fullWidth: true } }}
              />

              {/* Mileage option */}
              {mileageType !== "UNLIMITED" && !rideshare && (
                <Box>
                  <Typography variant="subtitle2" mb={1}>
                    Mileage Option
                    <Tooltip title={`Limited: ${milesPerDay} mi/day. Extra miles: $${extraMileRate}/mi`}>
                      <InfoOutlinedIcon sx={{ fontSize: 14, ml: 0.5, verticalAlign: "middle", color: "text.secondary" }} />
                    </Tooltip>
                  </Typography>
                  <ToggleButtonGroup
                    value={mileageOption}
                    exclusive
                    onChange={(_, v) => { if (v) { setMileageOption(v); setEstimate(null); }}}
                    size="small"
                    fullWidth
                  >
                    <ToggleButton value="UNLIMITED">
                      <SpeedIcon sx={{ fontSize: 16, mr: 0.5 }} /> Unlimited Miles
                    </ToggleButton>
                    <ToggleButton value="LIMITED">
                      {milesPerDay} mi/day (${extraMileRate}/extra mi)
                    </ToggleButton>
                  </ToggleButtonGroup>
                </Box>
              )}

              {/* Rideshare toggle */}
              {rideshareEligible && (
                <Box sx={{ p: 1.5, backgroundColor: "primary.50", borderRadius: 2, border: "1px solid", borderColor: "primary.100" }}>
                  <FormControlLabel
                    control={<Switch checked={rideshare} onChange={e => setRideshare(e.target.checked)} color="primary" />}
                    label={
                      <Stack direction="row" alignItems="center" spacing={0.5}>
                        <LocalTaxiIcon sx={{ fontSize: 18, color: "primary.main" }} />
                        <Box>
                          <Typography variant="body2" fontWeight={600}>Rideshare Use (Uber/Lyft/DoorDash)</Typography>
                          <Typography variant="caption" color="text.secondary">Includes unlimited miles</Typography>
                        </Box>
                      </Stack>
                    }
                  />
                </Box>
              )}

              <Button variant="outlined" onClick={computeEstimate} sx={{ textTransform: "none" }}>
                Calculate Price
              </Button>

              {/* Estimate breakdown */}
              {estimate && (
                <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, border: "1px solid", borderColor: "divider" }}>
                  <Stack spacing={0.75}>
                    <Stack direction="row" justifyContent="space-between">
                      <Typography variant="body2" color="text.secondary">Duration</Typography>
                      <Typography variant="body2" fontWeight={600}>{estimate.days} day{estimate.days !== 1 ? "s" : ""} · {estimate.rentalType}</Typography>
                    </Stack>
                    <Stack direction="row" justifyContent="space-between">
                      <Typography variant="body2" color="text.secondary">Base Price</Typography>
                      <Typography variant="body2">${estimate.basePrice.toFixed(2)}</Typography>
                    </Stack>
                    {estimate.discountPercent > 0 && (
                      <Stack direction="row" justifyContent="space-between">
                        <Typography variant="body2" color="text.secondary">Discount</Typography>
                        <Typography variant="body2" color="success.main">-{estimate.discountPercent}%</Typography>
                      </Stack>
                    )}
                    <Stack direction="row" justifyContent="space-between">
                      <Typography variant="body2" color="text.secondary">Tax ({TAX_RATE}%)</Typography>
                      <Typography variant="body2">${estimate.taxAmount.toFixed(2)}</Typography>
                    </Stack>
                    <Divider sx={{ my: 0.5 }} />
                    <Stack direction="row" justifyContent="space-between">
                      <Typography variant="h6" fontWeight={700}>Total</Typography>
                      <Typography variant="h6" fontWeight={700} color="primary.main">${estimate.grandTotal.toFixed(2)}</Typography>
                    </Stack>
                    <Divider sx={{ my: 0.5 }} />
                    <Stack direction="row" justifyContent="space-between" alignItems="center">
                      <Box>
                        <Typography variant="body2" fontWeight={600}>Security Deposit</Typography>
                        <Typography variant="caption" color="text.secondary">Due now · refunded after return</Typography>
                      </Box>
                      <Chip label={`$${depositAmount.toFixed(2)}`} color="warning" sx={{ fontWeight: 700 }} />
                    </Stack>
                    <Stack direction="row" justifyContent="space-between" alignItems="center">
                      <Typography variant="body2" color="text.secondary">Mileage</Typography>
                      <Chip
                        icon={<SpeedIcon />}
                        label={estimate.mileageOption === "UNLIMITED" ? "Unlimited Miles" : `${milesPerDay} mi/day`}
                        size="small"
                        color={estimate.mileageOption === "UNLIMITED" ? "success" : "default"}
                      />
                    </Stack>
                    {rideshare && (
                      <Stack direction="row" justifyContent="space-between" alignItems="center">
                        <Typography variant="body2" color="text.secondary">Use Type</Typography>
                        <Chip icon={<LocalTaxiIcon />} label="Rideshare Eligible" size="small" color="primary" />
                      </Stack>
                    )}
                  </Stack>
                </Box>
              )}

              {error && <Alert severity="error">{error}</Alert>}
            </>
          )}

          {/* ── Step 1: Payment ── */}
          {step === 1 && clientSecret && (
            <Elements stripe={stripePromise} options={{ clientSecret }}>
              <PaymentForm
                depositAmount={depositAmount}
                onSuccess={() => { setStep(2); if (bookingId) onBooked?.(bookingId); }}
                onError={msg => setError(msg)}
                onBack={() => setStep(0)}
              />
            </Elements>
          )}
          {step === 1 && error && <Alert severity="error">{error}</Alert>}

          {/* ── Step 2: Confirmed ── */}
          {step === 2 && (
            <Stack spacing={2} alignItems="center" py={2}>
              <Typography variant="h2">✅</Typography>
              <Typography variant="h6" fontWeight={700}>Booking Confirmed!</Typography>
              <Typography variant="body2" color="text.secondary" textAlign="center">
                Deposit paid. Booking ID: <strong>#{bookingId?.slice(-8).toUpperCase()}</strong>
              </Typography>
              <Button variant="contained" onClick={onClose} sx={{ textTransform: "none", fontWeight: 600 }}>Done</Button>
            </Stack>
          )}
        </Stack>
      </DialogContent>

      {step === 0 && (
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={onClose} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button
            variant="contained"
            onClick={proceedToPayment}
            disabled={loading || !estimate}
            sx={{ textTransform: "none", fontWeight: 600 }}
          >
            {loading ? <CircularProgress size={20} color="inherit" /> : "Continue to Payment"}
          </Button>
        </DialogActions>
      )}
    </Dialog>
  );
};

export default BookingDialog;