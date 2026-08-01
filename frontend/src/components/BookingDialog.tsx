import React, { useState, useEffect, useRef } from "react";
import {
  Dialog, DialogTitle, DialogContent, DialogActions,
  Button, Stack, Typography, Alert, Divider, Box,
  Chip, CircularProgress, Stepper, Step, StepLabel,
  ToggleButton, ToggleButtonGroup, FormControlLabel,
  Switch, Tooltip, Card, CardActionArea, CardContent,
  Radio, TextField, InputAdornment, IconButton
} from "@mui/material";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { loadStripe } from "@stripe/stripe-js";
import { Elements, PaymentElement, useStripe, useElements } from "@stripe/react-stripe-js";
import DirectionsCarIcon  from "@mui/icons-material/DirectionsCar";
import SpeedIcon          from "@mui/icons-material/Speed";
import LocalTaxiIcon      from "@mui/icons-material/LocalTaxi";
import InfoOutlinedIcon   from "@mui/icons-material/InfoOutlined";
import ShieldIcon         from "@mui/icons-material/Shield";
import UploadFileIcon     from "@mui/icons-material/UploadFile";
import WarningAmberIcon   from "@mui/icons-material/WarningAmber";
import CheckCircleIcon    from "@mui/icons-material/CheckCircle";
import StarIcon           from "@mui/icons-material/Star";
import LocalOfferIcon     from "@mui/icons-material/LocalOffer";
import CancelIcon         from "@mui/icons-material/Cancel";
import EventBusyIcon      from "@mui/icons-material/EventBusy";
import dayjs, { Dayjs }  from "dayjs";
import api                from "../api/client";
import { useAuth }        from "../auth/AuthContext";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "pk_live_51NpNayEfIWnhA9dgEUBNBdS1na4tubAgmC1yn0g2cR9QLV15yUBmKmPe5jQhufU2Btqcz7gZGIRyodxHhHnjOX0Y005zXtpWfH");

// ── Types ─────────────────────────────────────────────────────────────────────

type Props = {
  open: boolean;
  onClose: () => void;
  vehicleId: string;
  referralCode?: string;
  vehicleName?: string;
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

type BookedRange = {
  startDate: string;
  endDate: string;
  status: string;
};

type PromoResult = {
  valid: boolean;
  code: string;
  description: string;
  discountLabel: string;
  discountAmount: number;
  discountedTotal: number;
  discountType: string;
  discountValue: number;
  fixedTotal: number;
};

type InsurancePlan = {
  planId: string;
  provider: string;
  planName: string;
  description: string;
  dailyRate: number;
  totalCost: number;
  coverageLimit: string;
  deductible: string;
  recommended: boolean;
};

// ── Stripe Payment Form ───────────────────────────────────────────────────────

export const PaymentForm: React.FC<{
  depositAmount: number;
  onSuccess: (paymentIntentId: string) => void;
  onError: (msg: string) => void;
  onBack: () => void;
  label?: string;
}> = ({ depositAmount, onSuccess, onError, onBack, label }) => {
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
      onSuccess(result.paymentIntent.id);
    }
    setPaying(false);
  };

  return (
    <Stack spacing={3}>
      <Box sx={{ p: 2, backgroundColor: "#fff8e1", borderRadius: 2, border: "1px solid", borderColor: "#ffe082" }}>
        <Typography variant="body2" color="text.secondary" fontWeight={600} mb={0.5}>
          {label || "🔒 Security Deposit Due Now"}
        </Typography>
        <Typography variant="h5" fontWeight={700} color="primary.main">${depositAmount.toFixed(2)}</Typography>
        {!label && (
          <Typography variant="caption" color="text.secondary">
            This is a <strong>refundable security deposit only</strong> — not the rental fee.
            The deposit will be released after the vehicle is returned in good condition.
            Rental payment is collected separately at pickup.
          </Typography>
        )}
      </Box>
      <PaymentElement />
      <Stack direction="row" spacing={2}>
        <Button variant="outlined" onClick={onBack} disabled={paying} sx={{ textTransform: "none" }}>Back</Button>
        <Button fullWidth variant="contained" onClick={handlePay} disabled={paying || !stripe}
          sx={{ textTransform: "none", fontWeight: 600 }}>
          {paying ? <CircularProgress size={22} color="inherit" /> : `Pay $${depositAmount.toFixed(2)}`}
        </Button>
      </Stack>
    </Stack>
  );
};

// ── Price Summary ─────────────────────────────────────────────────────────────

const PriceSummary: React.FC<{
  estimate: Estimate | null;
  insuranceCost?: number;
  insuranceName?: string;
  milesPerDay?: number;
  TAX_RATE: number;
  promoResult?: PromoResult | null;
}> = ({ estimate, insuranceCost = 0, insuranceName, milesPerDay, TAX_RATE, promoResult }) => {
  if (!estimate) return (
    <Box sx={{ p: 2, borderRadius: 2, border: "1px dashed", borderColor: "divider",
      backgroundColor: "grey.50", display: "flex", alignItems: "center",
      justifyContent: "center", minHeight: 140 }}>
      <Typography variant="body2" color="text.secondary" textAlign="center">
        Select dates and click<br /><strong>Calculate Price</strong> to see estimate
      </Typography>
    </Box>
  );

  const subtotal   = estimate.grandTotal + insuranceCost;
  const finalTotal = promoResult ? promoResult.discountedTotal : subtotal;

  return (
    <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, border: "1px solid", borderColor: "divider" }}>
      <Typography variant="subtitle2" fontWeight={700} mb={1.5}>Price Summary</Typography>
      <Stack spacing={0.75}>
        <Stack direction="row" justifyContent="space-between">
          <Typography variant="body2" color="text.secondary">Duration</Typography>
          <Typography variant="body2" fontWeight={600}>
            {estimate.days} day{estimate.days !== 1 ? "s" : ""} · {estimate.rentalType}
          </Typography>
        </Stack>
        <Stack direction="row" justifyContent="space-between">
          <Typography variant="body2" color="text.secondary">Base price</Typography>
          <Typography variant="body2">${estimate.basePrice.toFixed(2)}</Typography>
        </Stack>
        {estimate.discountPercent > 0 && (
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">Volume discount</Typography>
            <Typography variant="body2" color="success.main" fontWeight={600}>
              -{estimate.discountPercent}%
            </Typography>
          </Stack>
        )}
        <Stack direction="row" justifyContent="space-between">
          <Typography variant="body2" color="text.secondary">Tax ({TAX_RATE}%)</Typography>
          <Typography variant="body2">${estimate.taxAmount.toFixed(2)}</Typography>
        </Stack>
        {insuranceCost > 0 && (
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">{insuranceName ?? "Insurance"}</Typography>
            <Typography variant="body2" color="primary.main">+${insuranceCost.toFixed(2)}</Typography>
          </Stack>
        )}
        {promoResult && (
          <Stack direction="row" justifyContent="space-between">
            <Stack direction="row" alignItems="center" spacing={0.5}>
              <LocalOfferIcon sx={{ fontSize: 14, color: "success.main" }} />
              <Typography variant="body2" color="success.main" fontWeight={600}>
                Promo ({promoResult.code})
              </Typography>
            </Stack>
            <Typography variant="body2" color="success.main" fontWeight={600}>
              -${promoResult.discountAmount.toFixed(2)}
            </Typography>
          </Stack>
        )}
        <Divider sx={{ my: 0.5 }} />
        <Stack direction="row" justifyContent="space-between">
          <Typography fontWeight={700}>Total</Typography>
          <Stack alignItems="flex-end">
            {promoResult && (
              <Typography variant="caption" color="text.secondary"
                sx={{ textDecoration: "line-through" }}>${subtotal.toFixed(2)}</Typography>
            )}
            <Typography fontWeight={700} color={promoResult ? "success.main" : "primary.main"}>
              ${finalTotal.toFixed(2)}
            </Typography>
          </Stack>
        </Stack>
        <Divider sx={{ my: 0.5 }} />
        <Stack direction="row" justifyContent="space-between" alignItems="center">
          <Box>
            <Typography variant="body2" fontWeight={600}>Deposit due now</Typography>
            <Typography variant="caption" color="text.secondary">Refunded after return</Typography>
          </Box>
          <Chip label={`$${estimate.depositAmount.toFixed(2)}`} color="warning" size="small" sx={{ fontWeight: 700 }} />
        </Stack>
        <Stack direction="row" justifyContent="space-between" alignItems="center">
          <Typography variant="body2" color="text.secondary">Mileage</Typography>
          <Chip icon={<SpeedIcon />}
            label={estimate.mileageOption === "UNLIMITED" ? "Unlimited" : `${milesPerDay} mi/day`}
            size="small" color={estimate.mileageOption === "UNLIMITED" ? "success" : "default"} />
        </Stack>
      </Stack>
    </Box>
  );
};

// ── Insurance Step ─────────────────────────────────────────────────────────────

const providerColor = (p: string) => p === "BONZAH" ? "#1565C0" : "#2E7D32";

const InsuranceStep: React.FC<{
  rentalDays: number;
  onSelect: (type: string, plan?: InsurancePlan, fileUrl?: string) => void;
  onBack: () => void;
}> = ({ rentalDays, onSelect, onBack }) => {
  const [plans, setPlans]               = useState<InsurancePlan[]>([]);
  const [loading, setLoading]           = useState(true);
  const [mode, setMode]                 = useState<"PROVIDER" | "OWN" | "DECLINED">("PROVIDER");
  const [provider, setProvider]         = useState<"BONZAH" | "SURE">("BONZAH");
  const [selectedPlan, setSelectedPlan] = useState<InsurancePlan | null>(null);
  const [uploadedFile, setUploadedFile] = useState<File | null>(null);
  const [uploadedUrl, setUploadedUrl]   = useState("");
  const [uploading, setUploading]       = useState(false);
  const [error, setError]               = useState<string | null>(null);
  const fileRef                         = useRef<HTMLInputElement>(null);

  useEffect(() => {
    api.get(`/api/bookings/insurance/plans?days=${rentalDays}`)
      .then(res => {
        setPlans(res.data);
        const rec = res.data.find((p: InsurancePlan) => p.provider === "BONZAH" && p.recommended);
        if (rec) setSelectedPlan(rec);
      })
      .catch(() => {
        // Insurance API unavailable — still allow user to proceed
        setError("Insurance plans temporarily unavailable. You may decline or upload your own policy.");
      })
      .finally(() => setLoading(false));
  }, [rentalDays]);

  const filteredPlans = plans.filter(p => p.provider === provider);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadedFile(file);
    setUploading(true);
    try {
      const fd = new FormData();
      fd.append("file", file);
      const res = await api.post("/api/uploads/insurance", fd, {
        headers: { "Content-Type": "multipart/form-data" },
      });
      setUploadedUrl(res.data.url);
    } catch {
      setError("Upload failed. Please try again.");
      setUploadedFile(null);
    } finally {
      setUploading(false);
    }
  };

  const handleContinue = () => {
    setError(null);
    if (mode === "PROVIDER") {
      if (plans.length === 0) {
        // Insurance unavailable — treat as declined and note admin
        onSelect("DECLINED");
        return;
      }
      if (!selectedPlan) { setError("Please select a plan to continue."); return; }
      onSelect("PROVIDER", selectedPlan);
    } else if (mode === "OWN") {
      if (!uploadedUrl) { setError("Please upload your insurance document."); return; }
      onSelect("OWN", undefined, uploadedUrl);
    } else {
      onSelect("DECLINED");
    }
  };

  if (loading) return (
    <Box display="flex" justifyContent="center" py={4}><CircularProgress /></Box>
  );

  return (
    <Stack spacing={2}>
      {error && <Alert severity="warning" onClose={() => setError(null)}>{error}</Alert>}

      <ToggleButtonGroup value={mode} exclusive
        onChange={(_, v) => { if (v) { setMode(v); setError(null); }}}
        fullWidth size="small">
        <ToggleButton value="PROVIDER" sx={{ textTransform: "none", fontWeight: 600, fontSize: 12 }}>
          <ShieldIcon sx={{ fontSize: 15, mr: 0.5 }} /> Get Coverage
        </ToggleButton>
        <ToggleButton value="OWN" sx={{ textTransform: "none", fontWeight: 600, fontSize: 12 }}>
          <UploadFileIcon sx={{ fontSize: 15, mr: 0.5 }} /> I Have Insurance
        </ToggleButton>
        <ToggleButton value="DECLINED" sx={{ textTransform: "none", fontWeight: 600, fontSize: 12 }}>
          <WarningAmberIcon sx={{ fontSize: 15, mr: 0.5 }} /> Decline
        </ToggleButton>
      </ToggleButtonGroup>

      {mode === "PROVIDER" && (
        <>
          {plans.length === 0 ? (
            <Alert severity="info">
              Insurance plans are temporarily unavailable. You can still proceed — our team will
              contact you with insurance options. Alternatively, upload your own policy or decline.
            </Alert>
          ) : (
            <>
              <Stack direction="row" spacing={1}>
                {(["BONZAH", "SURE"] as const).map(p => (
                  <Button key={p} size="small"
                    variant={provider === p ? "contained" : "outlined"}
                    onClick={() => {
                      setProvider(p);
                      const rec = plans.find(pl => pl.provider === p && pl.recommended);
                      setSelectedPlan(rec ?? null);
                    }}
                    sx={{
                      textTransform: "none", fontWeight: 600, fontSize: 12,
                      borderColor: providerColor(p),
                      backgroundColor: provider === p ? providerColor(p) : "transparent",
                      color: provider === p ? "white" : providerColor(p),
                      "&:hover": { backgroundColor: providerColor(p), color: "white" }
                    }}>
                    {p === "BONZAH" ? "Bonzah" : "Sure / Rental Cover"}
                  </Button>
                ))}
              </Stack>
              <Stack spacing={1}>
                {filteredPlans.map(plan => {
                  const sel = selectedPlan?.planId === plan.planId;
                  return (
                    <Card key={plan.planId} variant="outlined" sx={{
                      borderColor: sel ? providerColor(plan.provider) : "divider",
                      borderWidth: sel ? 2 : 1, borderRadius: 2,
                    }}>
                      <CardActionArea onClick={() => setSelectedPlan(plan)}>
                        <CardContent sx={{ py: 1.5, px: 2, "&:last-child": { pb: 1.5 } }}>
                          <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                            <Stack direction="row" spacing={1} alignItems="center">
                              <Radio checked={sel} size="small" sx={{ p: 0 }}
                                style={{ color: providerColor(plan.provider) }} />
                              <Box>
                                <Stack direction="row" spacing={0.5} alignItems="center">
                                  <Typography variant="body2" fontWeight={700}>{plan.planName}</Typography>
                                  {plan.recommended && (
                                    <Chip label="Best value" size="small"
                                      icon={<StarIcon sx={{ fontSize: "11px !important" }} />}
                                      sx={{ height: 18, fontSize: "0.6rem", fontWeight: 700,
                                        backgroundColor: providerColor(plan.provider), color: "white" }} />
                                  )}
                                </Stack>
                                <Typography variant="caption" color="text.secondary">{plan.description}</Typography>
                              </Box>
                            </Stack>
                            <Box textAlign="right" sx={{ minWidth: 80, ml: 1 }}>
                              <Typography variant="body2" fontWeight={700} color={providerColor(plan.provider)}>
                                ${plan.dailyRate.toFixed(2)}/day
                              </Typography>
                              <Typography variant="caption" color="text.secondary">
                                ${plan.totalCost.toFixed(2)} total
                              </Typography>
                            </Box>
                          </Stack>
                          <Stack direction="row" spacing={2} mt={0.75} ml={3.5}>
                            <Box>
                              <Typography variant="caption" color="text.secondary">Limit</Typography>
                              <Typography variant="caption" fontWeight={600} display="block">{plan.coverageLimit}</Typography>
                            </Box>
                            <Box>
                              <Typography variant="caption" color="text.secondary">Deductible</Typography>
                              <Typography variant="caption" fontWeight={600} display="block">{plan.deductible}</Typography>
                            </Box>
                          </Stack>
                        </CardContent>
                      </CardActionArea>
                    </Card>
                  );
                })}
              </Stack>
            </>
          )}
        </>
      )}

      {mode === "OWN" && (
        <Box sx={{ p: 2.5, borderRadius: 2, border: "1px dashed", borderColor: "primary.300",
          textAlign: "center", backgroundColor: "primary.50" }}>
          <UploadFileIcon sx={{ fontSize: 36, color: "primary.main", mb: 0.5 }} />
          <Typography variant="body2" fontWeight={600} mb={0.5}>Upload Insurance Document</Typography>
          <Typography variant="caption" color="text.secondary" display="block" mb={1.5}>
            PDF or image of your current insurance policy
          </Typography>
          <input type="file" accept=".pdf,image/*" ref={fileRef} style={{ display: "none" }}
            onChange={handleFileChange} />
          <Button variant="outlined" size="small" onClick={() => fileRef.current?.click()}
            disabled={uploading} sx={{ textTransform: "none", mb: 1 }}>
            {uploading ? <><CircularProgress size={14} sx={{ mr: 1 }} />Uploading...</> : "Choose File"}
          </Button>
          {uploadedFile && !uploading && (
            <Stack direction="row" justifyContent="center" alignItems="center" spacing={0.5}>
              <CheckCircleIcon color="success" sx={{ fontSize: 16 }} />
              <Typography variant="caption" color="success.main" fontWeight={600}>{uploadedFile.name}</Typography>
            </Stack>
          )}
          <Alert severity="info" sx={{ mt: 1.5, textAlign: "left", fontSize: "0.75rem" }}>
            Staff will verify your policy before check-in.
          </Alert>
        </Box>
      )}

      {mode === "DECLINED" && (
        <Alert severity="warning" icon={<WarningAmberIcon />}>
          <Typography variant="body2" fontWeight={600} mb={0.25}>You are declining coverage</Typography>
          <Typography variant="caption">
            You remain liable for any damage or theft during the rental. Proof of personal insurance
            must be provided before vehicle pickup.
          </Typography>
        </Alert>
      )}

      <Stack direction="row" spacing={2}>
        <Button variant="outlined" onClick={onBack} sx={{ textTransform: "none" }}>Back</Button>
        <Button fullWidth variant="contained" onClick={handleContinue}
          disabled={mode === "OWN" && !uploadedUrl}
          sx={{ textTransform: "none", fontWeight: 600 }}>
          {mode === "DECLINED" ? "Continue Without Coverage" :
           mode === "PROVIDER" && plans.length === 0 ? "Continue (Insurance Pending)" :
           "Confirm & Continue"}
        </Button>
      </Stack>
    </Stack>
  );
};

// ── Main BookingDialog ────────────────────────────────────────────────────────

const BookingDialog: React.FC<Props> = ({
  open, onClose, vehicleId, vehicleName,
  onBooked, dailyRate = 0, weeklyRate, monthlyRate,
  mileageType = "UNLIMITED", milesPerDay, extraMileRate,
  rideshareEligible = false,
}) => {
  const { userId, depositAmount: userDeposit } = useAuth();
  const TAX_RATE = 8.25;

  const [step, setStep]                   = useState(0);
  const [start, setStart]                 = useState<Dayjs | null>(dayjs());
  const [end, setEnd]                     = useState<Dayjs | null>(dayjs().add(1, "day"));
  const [rentalType, setRentalType]       = useState("DAILY");
  const [mileageOption, setMileageOption] = useState(mileageType === "UNLIMITED" ? "UNLIMITED" : "LIMITED");
  const [renterAddress, setRenterAddress] = useState("");
  const [renterCity,    setRenterCity]    = useState("");
  const [renterState,   setRenterState]   = useState("");
  const [renterZip,     setRenterZip]     = useState("");
  const [rideshare, setRideshare]         = useState(false);
  const [estimate, setEstimate]           = useState<Estimate | null>(null);
  const [loading, setLoading]             = useState(false);
  const [error, setError]                 = useState<string | null>(null);
  const [clientSecret, setClientSecret]   = useState<string | null>(null);
  const [bookingId, setBookingId]         = useState<string | null>(null);
  const [bookedRanges, setBookedRanges]   = useState<BookedRange[]>([]);

  // Insurance state
  const [insuranceType, setInsuranceType]   = useState<string | null>(null);
  const [insurancePlan, setInsurancePlan]   = useState<InsurancePlan | null>(null);
  const [insuranceCost, setInsuranceCost]   = useState(0);

  // Promo code state
  const [promoCode, setPromoCode]       = useState("");
  const [promoResult, setPromoResult]   = useState<PromoResult | null>(null);
  const [promoLoading, setPromoLoading] = useState(false);
  const [promoError, setPromoError]     = useState<string | null>(null);

  const depositAmount = (userDeposit && userDeposit > 0) ? userDeposit : 100;

  // Pickup/dropoff time
  const [pickupTime, setPickupTime]       = useState<string>("10:00");
  const [dropoffTime, setDropoffTime]     = useState<string>("10:00");
  const [allowedTimes, setAllowedTimes]   = useState<string[]>([]);
  const [minLeadHours, setMinLeadHours]   = useState<number>(2);
  const [settingsLoaded, setSettingsLoaded] = useState(false);

  // DL state
  const [dlStatus, setDlStatus]         = useState<string>("NONE");
  const [dlApprovedBy, setDlApprovedBy] = useState<string | null>(null);
  const [dlApprovedAt, setDlApprovedAt] = useState<string | null>(null);
  const [dlChecked, setDlChecked]       = useState(false);
  const [dlFile, setDlFile]             = useState<File | null>(null);
  const [dlUploading, setDlUploading]   = useState(false);
  const [dlConfirmed, setDlConfirmed]   = useState(false);
  const [dlError, setDlError]           = useState<string | null>(null);
  const [payMethod, setPayMethod]       = useState<"CARD"|"CASH"|"SPLIT">("CARD");
  const [cashAmount, setCashAmount]     = useState("");
  const [cardAmount, setCardAmount]     = useState("");
  const [cashSubmitting, setCashSubmitting] = useState(false);

  // Steps: 0=Configure, 1=DL Upload, 2=Insurance, 3=Pay Deposit, 4=Confirmed
  // If DL already valid: 0=Configure, 1=Insurance, 2=Pay Deposit, 3=Confirmed
  const dlApprovalExpired = dlApprovedAt
    ? (Date.now() - new Date(dlApprovedAt).getTime()) > 365 * 24 * 60 * 60 * 1000
    : true;
  const dlValid = dlStatus === "APPROVED" && !!dlApprovedBy && !dlApprovalExpired;
  const STEPS = dlValid
    ? ["Configure", "Insurance", "Pay Deposit", "Confirmed"]
    : ["Configure", "Driver License", "Insurance & Payment", "Confirmed"];

  // Load rental settings and DL status when dialog opens
  useEffect(() => {
    if (open && !settingsLoaded) {
      api.get("/api/rental-settings")
        .then(r => {
          setAllowedTimes(r.data?.allowedPickupTimes || []);
          setMinLeadHours(r.data?.minLeadTimeHours || 2);
          setSettingsLoaded(true);
          // Set default pickup time to first allowed time
          if (r.data?.allowedPickupTimes?.length > 0 && pickupTime === "10:00") {
            setPickupTime(r.data.allowedPickupTimes[0]);
          }
        })
        .catch(() => setSettingsLoaded(true));
    }
  }, [open]);

  // Check DL status when dialog opens
  useEffect(() => {
    if (open && !dlChecked) {
      api.get("/api/bookings/dl-check")
        .then(r => {
          setDlStatus(r.data?.dlStatus || "NONE");
        setDlApprovedBy(r.data?.dlApprovedBy || null);
        setDlApprovedAt(r.data?.dlApprovedAt || null);
          setDlChecked(true);
        })
        .catch(() => { setDlStatus("NONE"); setDlChecked(true); });
    }
  }, [open]);

  // Load booked dates when dialog opens — merge booking conflicts + admin blocked dates
  useEffect(() => {
    if (open && vehicleId) {
      Promise.all([
        api.get(`/api/bookings/vehicle/${vehicleId}/booked-dates`).catch(() => ({ data: [] })),
        api.get(`/api/vehicles/${vehicleId}/blocked-dates`).catch(() => ({ data: [] })),
      ]).then(([bookingRes, blockedRes]) => {
        const bookingRanges = Array.isArray(bookingRes.data) ? bookingRes.data : [];
        const blockedRanges = Array.isArray(blockedRes.data) ? blockedRes.data : [];
        setBookedRanges([...bookingRanges, ...blockedRanges]);
      });
    }
  }, [open, vehicleId]);

  useEffect(() => {
    if (!open) {
      setStep(0); setEstimate(null); setClientSecret(null);
      setBookingId(null); setError(null); setRideshare(false);
      setInsuranceType(null); setInsurancePlan(null); setInsuranceCost(0);
      setDlFile(null); setDlUploading(false); setDlConfirmed(false); setDlError(null); setDlChecked(false);
      setSettingsLoaded(false);
      setPromoCode(""); setPromoResult(null); setPromoError(null);
    }
  }, [open]);

  useEffect(() => { if (rideshare) setMileageOption("UNLIMITED"); }, [rideshare]);

  // Check if a day falls within any booked range
  const isDateBooked = (day: Dayjs): boolean => {
    return bookedRanges.some(range => {
      const rangeStart = dayjs(range.startDate);
      const rangeEnd   = dayjs(range.endDate);
      return (day.isSame(rangeStart, "day") || day.isAfter(rangeStart)) &&
             (day.isSame(rangeEnd, "day")   || day.isBefore(rangeEnd));
    });
  };

  // Check if selecting this start date would conflict with any booking
  const isStartDateDisabled = (day: Dayjs): boolean => {
    // Disable past days
    if (day.isBefore(dayjs(), "day")) return true;
    // Disable today if we are within lead time window
    if (day.isSame(dayjs(), "day")) {
      const minAllowed = dayjs().add(minLeadHours > 0 ? minLeadHours : 2, "hour");
      // If the latest pickup time today is before minAllowed, disable today entirely
      if (allowedTimes.length > 0) {
        const lastTime = allowedTimes[allowedTimes.length - 1];
        const [h, m] = lastTime.split(":").map(Number);
        const lastPickupToday = day.hour(h).minute(m);
        if (lastPickupToday.isBefore(minAllowed)) return true;
      }
    }
    return isDateBooked(day);
  };

  // Check if selecting this end date would conflict — also disable if range spans a booked period
  const isEndDateDisabled = (day: Dayjs): boolean => {
    if (!start) return false;
    if (day.isBefore(start, "day") || day.isSame(start, "day")) return true;
    // Check if the range start→day spans any booked date
    let d = start.add(1, "day");
    while (d.isBefore(day) || d.isSame(day, "day")) {
      if (isDateBooked(d)) return true;
      d = d.add(1, "day");
    }
    return false;
  };

  const computeEstimate = () => {
    if (!start || !end) { setError("Please select both dates."); return; }
    if (!end.isAfter(start)) { setError("End date must be after start date."); return; }
    setError(null);
    setPromoResult(null);
    setPromoError(null);

    const days = Math.max(1, end.diff(start, "day"));
    let base = 0;
    if (rentalType === "WEEKLY" && weeklyRate) {
      base = weeklyRate * Math.max(1, Math.floor(days / 7));
    } else if (rentalType === "MONTHLY" && monthlyRate) {
      base = monthlyRate * Math.max(1, Math.floor(days / 30));
    } else {
      base = dailyRate * days;
    }

    const discount   = days >= 30 ? 20 : days >= 7 ? 10 : 0;
    const total      = base * (1 - discount / 100);
    const tax        = total * (TAX_RATE / 100);
    const grandTotal = total + tax;
    const effMileage = rideshare ? "UNLIMITED" : mileageOption;

    setEstimate({ days, rentalType, basePrice: base, discountPercent: discount,
      totalPrice: total, taxAmount: tax, grandTotal, depositAmount, mileageOption: effMileage });
    setInsuranceCost(0); setInsurancePlan(null); setInsuranceType(null);
  };

  const applyPromo = async () => {
    if (!promoCode.trim()) return;
    if (!estimate) { setPromoError("Please calculate price first."); return; }
    setPromoLoading(true); setPromoError(null); setPromoResult(null);
    try {
      const res = await api.post("/api/promo-codes/validate", {
        code: promoCode.trim(), grandTotal: estimate.grandTotal + insuranceCost,
      });
      setPromoResult(res.data);
    } catch (e: any) {
      setPromoError(e?.response?.data?.error || "Invalid promo code.");
    } finally { setPromoLoading(false); }
  };

  const clearPromo = () => { setPromoCode(""); setPromoResult(null); setPromoError(null); };

  const proceedFromDL = async () => {
    // Called after DL upload — create booking then go to insurance
    await proceedToInsurance();
  };

  const proceedToInsurance = async () => {
    if (!estimate) { setError("Please calculate the price first."); return; }
    if (!start || !end) { setError("Please select your start and end dates."); return; }
    if (!renterAddress.trim()) { setError("Please enter your street address."); return; }
    if (!renterCity.trim())    { setError("Please enter your city."); return; }
    if (!renterState.trim())   { setError("Please enter your state."); return; }
    if (!renterZip.trim())     { setError("Please enter your ZIP code."); return; }
    if (!pickupTime) { setError("Please select a pickup time."); return; }
    setLoading(true); setError(null);
    try {
      const res = await api.post("/api/bookings", {
        userId: userId ?? "unknown", vehicleId,
        startDate: start!.toISOString(), endDate: end!.toISOString(),
        rentalType, mileageOption: rideshare ? "UNLIMITED" : mileageOption,
        pickupTime,
        dropoffTime: dropoffTime,
        rideshareBooking: rideshare,
        referralCode: referralCode || undefined,
        promoCode: promoResult ? promoCode.trim().toUpperCase() : undefined,
        renterAddress, renterCity, renterState, renterZip,
      });
      setBookingId(res.data.id || "");
      // If DL is valid go to insurance (step 1), otherwise go to DL upload (step 1 too, but DL step renders)
      setStep(1);
    } catch (e: any) {
      const apiError = e?.response?.data?.error;
      const status   = e?.response?.status;
      if (status === 409) {
        setError("These dates are already booked. Please select different dates.");
      } else if (status === 401 || status === 403) {
        setError("Session expired. Please log out and log back in.");
      } else if (status === 400 && apiError) {
        setError(apiError);
      } else if (apiError) {
        setError(apiError);
      } else {
        setError("Unable to create booking. Please try again or contact support@drivemcr.com");
      }
      console.error("[BookingDialog] Booking error:", status, e?.response?.data);
    } finally { setLoading(false); }
  };

  const handleInsuranceSelect = async (type: string, plan?: InsurancePlan, fileUrl?: string) => {
    setError(null);
    try {
      const payload: Record<string, any> = { type };
      if (type === "PROVIDER" && plan) { payload.planId = plan.planId; payload.provider = plan.provider; }
      if (type === "OWN" && fileUrl) { payload.uploadedPolicyUrl = fileUrl; }
      await api.put(`/api/bookings/${bookingId}/insurance`, payload);
      setInsuranceType(type);
      setInsurancePlan(plan ?? null);
      setInsuranceCost(type === "PROVIDER" && plan ? plan.totalCost : 0);
    } catch { /* Non-blocking */ }

    try {
      // Always use booking's depositAmount from server, not JWT (JWT may have 0 for returning customers)
      const bookingRes = await api.get(`/api/bookings/${bookingId}`);
      const bookingDepositAmount = bookingRes.data?.depositAmount || depositAmount || 100;
      const intentRes = await api.post("/api/payments/create-intent", { amount: bookingDepositAmount, bookingId });
      setClientSecret(intentRes.data.clientSecret);
      setStep(2);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to initialize payment.");
    }
  };

  return (
    <Dialog open={open} onClose={step < 3 ? onClose : undefined} maxWidth="sm" fullWidth
      PaperProps={{ sx: { borderRadius: 3, maxHeight: "90vh" } }}>
      <DialogTitle sx={{ pb: 1 }}>
        <Stack direction="row" alignItems="center" spacing={1} mb={1.5}>
          <DirectionsCarIcon color="primary" />
          <Typography variant="h6" fontWeight={700}>
            Book Vehicle{vehicleName ? ` — ${vehicleName}` : ""}
          </Typography>
        </Stack>
        <Stepper activeStep={step} alternativeLabel>
          {STEPS.map(l => <Step key={l}><StepLabel sx={{ "& .MuiStepLabel-label": { fontSize: 11 } }}>{l}</StepLabel></Step>)}
        </Stepper>
      </DialogTitle>

      {error && (
        <Box sx={{ px: 3, pt: 0.5 }}>
          <Alert severity="error" onClose={() => setError(null)} sx={{ borderRadius: 2 }}>{error}</Alert>
        </Box>
      )}

      <DialogContent sx={{ pt: 1.5, pb: 1, overflowY: "auto" }}>
        <Stack spacing={1.5}>

          {/* ── Step 0: Configure ── */}
          {step === 0 && (
            <>
              {/* Booked dates notice */}
              {bookedRanges.length > 0 && (
                <Alert severity="info" icon={<EventBusyIcon />} sx={{ py: 0.5 }}>
                  <Typography variant="caption" fontWeight={600}>
                    Some dates are unavailable — they will be grayed out in the calendar.
                  </Typography>
                </Alert>
              )}

              {/* Rental type — compact, no label */}
              <ToggleButtonGroup value={rentalType} exclusive fullWidth size="small"
                onChange={(_, v) => { if (v) { setRentalType(v); setEstimate(null); setPromoResult(null); }}}>
                <ToggleButton value="DAILY" sx={{ textTransform: "none", fontSize: 12 }}>
                  Daily{dailyRate ? ` ($${dailyRate}/day)` : ""}
                </ToggleButton>
                {weeklyRate && (
                  <ToggleButton value="WEEKLY" sx={{ textTransform: "none", fontSize: 12 }}>
                    Weekly (${weeklyRate}/wk)
                  </ToggleButton>
                )}
                {monthlyRate && (
                  <ToggleButton value="MONTHLY" sx={{ textTransform: "none", fontSize: 12 }}>
                    Monthly (${monthlyRate}/mo)
                  </ToggleButton>
                )}
              </ToggleButtonGroup>

              {/* Dates */}
              <Stack direction="row" spacing={1.5}>
                <DatePicker label="Start date" value={start}
                  onChange={v => { setStart(v); setEnd(null); setEstimate(null); setPromoResult(null); }}
                  minDate={dayjs().add(minLeadHours > 0 ? minLeadHours : 2, 'hour')}
                  shouldDisableDate={isStartDateDisabled}
                  slotProps={{
                    textField: { fullWidth: true, size: "small" },
                    day: { sx: { "&.Mui-disabled": { color: "error.light", textDecoration: "line-through" } } }
                  }}
                />
                <DatePicker label="End date" value={end}
                  onChange={v => { setEnd(v); setEstimate(null); setPromoResult(null); }}
                  minDate={start?.add(1, "day") ?? dayjs().add(1, "day")}
                  shouldDisableDate={isEndDateDisabled}
                  slotProps={{
                    textField: { fullWidth: true, size: "small" },
                    day: { sx: { "&.Mui-disabled": { color: "error.light", textDecoration: "line-through" } } }
                  }}
                />
              </Stack>

              {/* Mileage — compact no label */}
              {mileageType !== "UNLIMITED" && !rideshare && (
                <ToggleButtonGroup value={mileageOption} exclusive fullWidth size="small"
                  onChange={(_, v) => { if (v) { setMileageOption(v); setEstimate(null); }}}>
                  <ToggleButton value="UNLIMITED" sx={{ textTransform: "none", fontSize: 12 }}>
                    <SpeedIcon sx={{ fontSize: 14, mr: 0.5 }} /> Unlimited Miles
                  </ToggleButton>
                  <ToggleButton value="LIMITED" sx={{ textTransform: "none", fontSize: 12 }}>
                    {milesPerDay} mi/day — ${extraMileRate}/extra mi
                  </ToggleButton>
                </ToggleButtonGroup>
              )}

              {/* Pickup & Dropoff Time — compact inline */}
              {allowedTimes.length > 0 && (
                <Stack direction="row" spacing={1}>
                  <TextField select fullWidth size="small" label="Pickup time"
                    value={pickupTime}
                    onChange={e => { setPickupTime(e.target.value); setEstimate(null); }}
                    SelectProps={{ native: true }}>
                    {allowedTimes.map(t => {
                      const [h, m] = t.split(":").map(Number);
                      const ampm = h >= 12 ? "PM" : "AM";
                      const h12  = h % 12 || 12;
                      return <option key={t} value={t}>{`${h12}:${m.toString().padStart(2,"0")} ${ampm}`}</option>;
                    })}
                  </TextField>
                  <TextField select fullWidth size="small" label="Dropoff time"
                    value={dropoffTime}
                    onChange={e => setDropoffTime(e.target.value)}
                    SelectProps={{ native: true }}>
                    {allowedTimes.map(t => {
                      const [h, m] = t.split(":").map(Number);
                      const ampm = h >= 12 ? "PM" : "AM";
                      const h12  = h % 12 || 12;
                      return <option key={t} value={t}>{`${h12}:${m.toString().padStart(2,"0")} ${ampm}`}</option>;
                    })}
                  </TextField>
                </Stack>
              )}
              {minLeadHours > 0 && (
                <Typography variant="caption" color="text.secondary">
                  ⏰ Must book at least {minLeadHours}hr before pickup
                </Typography>
              )}

              {rideshareEligible && (
                <FormControlLabel sx={{ m: 0 }}
                  control={<Switch checked={rideshare} onChange={e => setRideshare(e.target.checked)} color="primary" size="small" />}
                  label={
                    <Stack direction="row" alignItems="center" spacing={0.5}>
                      <LocalTaxiIcon sx={{ fontSize: 16, color: "primary.main" }} />
                      <Typography variant="body2" fontWeight={600}>Rideshare Use (Uber/Lyft/DoorDash)</Typography>
                    </Stack>
                  }
                />
              )}

              {/* Discount notice */}
              {estimate === null && start && end && end.diff(start, "day") >= 7 && (
                <Alert severity="info" sx={{ py: 0.5 }}>
                  {end.diff(start, "day") >= 30
                    ? "🎉 20% long-term discount applies for 30+ days!"
                    : "🎉 10% weekly discount applies for 7+ days!"}
                </Alert>
              )}

              <Button variant="outlined" onClick={computeEstimate} fullWidth
                sx={{ textTransform: "none", fontWeight: 600 }}>
                Calculate Price
              </Button>

              {/* Promo code */}
              {estimate && (
                <Box sx={{ p: 1.5, borderRadius: 2, border: "1px solid",
                  borderColor: promoResult ? "success.300" : "divider",
                  backgroundColor: promoResult ? "success.50" : "grey.50" }}>
                  <Stack direction="row" alignItems="center" spacing={0.5} mb={1}>
                    <LocalOfferIcon sx={{ fontSize: 16, color: promoResult ? "success.main" : "text.secondary" }} />
                    <Typography variant="caption" fontWeight={600} color={promoResult ? "success.main" : "text.secondary"}>
                      {promoResult ? "Promo Applied!" : "Have a promo code?"}
                    </Typography>
                  </Stack>
                  {promoResult ? (
                    <Stack direction="row" justifyContent="space-between" alignItems="center">
                      <Box>
                        <Typography variant="body2" fontWeight={700} color="success.main">
                          {promoResult.code} — {promoResult.discountLabel}
                        </Typography>
                        <Typography variant="body2" color="success.main">
                          You save ${promoResult.discountAmount.toFixed(2)}
                        </Typography>
                      </Box>
                      <IconButton size="small" onClick={clearPromo} color="error">
                        <CancelIcon fontSize="small" />
                      </IconButton>
                    </Stack>
                  ) : (
                    <Stack direction="row" spacing={1}>
                      <TextField size="small" placeholder="Enter code"
                        value={promoCode}
                        onChange={e => { setPromoCode(e.target.value.toUpperCase()); setPromoError(null); }}
                        onKeyDown={e => { if (e.key === "Enter") applyPromo(); }}
                        error={!!promoError} helperText={promoError}
                        sx={{ flex: 1 }}
                        InputProps={{
                          startAdornment: (
                            <InputAdornment position="start">
                              <LocalOfferIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                            </InputAdornment>
                          ),
                        }}
                      />
                      <Button variant="contained" size="small" onClick={applyPromo}
                        disabled={promoLoading || !promoCode.trim()}
                        sx={{ textTransform: "none", fontWeight: 600, minWidth: 70 }}>
                        {promoLoading ? <CircularProgress size={16} color="inherit" /> : "Apply"}
                      </Button>
                    </Stack>
                  )}
                </Box>
              )}

              <PriceSummary estimate={estimate} insuranceCost={insuranceCost}
                insuranceName={insurancePlan?.planName} milesPerDay={milesPerDay}
                TAX_RATE={TAX_RATE} promoResult={promoResult} />
            </>
          )}

          {/* ── Step 1: DL Upload (skipped if DL already valid) ── */}
          {step === 1 && !dlValid && (
            <Stack spacing={3} py={1}>
              {dlStatus === "PENDING_REVIEW" ? (
                <Box sx={{ textAlign: "center", py: 3 }}>
                  <Typography variant="h6" fontWeight={700} color="warning.main" mb={1}>
                    🕐 Driver License Under Review
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    Your driver license has been submitted and is being reviewed by our team.
                    You'll receive an email once it's approved.
                  </Typography>
                  <Typography variant="caption" color="text.secondary" display="block" mt={2}>
                    Booking ID: #{bookingId?.slice(-8).toUpperCase()}
                  </Typography>
                  <Alert severity="info" sx={{ mt: 2, textAlign: "left" }}>
                    <strong>What happens next:</strong><br/>
                    1. MCR reviews your driver license (usually within 1 hour)<br/>
                    2. You'll receive an email once approved<br/>
                    3. Return here to select insurance and complete payment
                  </Alert>
                  <Button variant="outlined" sx={{ textTransform: "none", mt: 1 }}
                    onClick={async () => {
                      try {
                        const r = await api.get("/api/bookings/dl-check");
                        const newStatus = r.data?.dlStatus || "PENDING_REVIEW";
                        setDlStatus(newStatus);
                        if (newStatus === "APPROVED") {
                          setSuccess("Driver license approved! You can now proceed.");
                          setStep(2);
                        } else {
                          setError("Still under review. Please check back shortly.");
                        }
                      } catch { setError("Could not check status. Try again."); }
                    }}>
                    🔄 Check Approval Status
                  </Button>
                </Box>
              ) : dlStatus === "REJECTED" ? (
                <Alert severity="error" sx={{ mb: 2 }}>
                  Your previous driver license was not accepted. Please upload a new one.
                </Alert>
              ) : null}

              {dlStatus !== "PENDING_REVIEW" && (
                <>
                  <Typography variant="subtitle1" fontWeight={700}>
                    Upload Driver License
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    Please upload a clear photo of your driver license (front side).
                    Our team will review it before confirming your booking.
                  </Typography>

                  <Box sx={{ border: "2px dashed", borderColor: dlFile ? "success.main" : "divider",
                    borderRadius: 2, p: 3, textAlign: "center", backgroundColor: "grey.50",
                    cursor: "pointer" }}
                    onClick={() => document.getElementById("dl-upload-input")?.click()}>
                    <input id="dl-upload-input" type="file" accept="image/*,.pdf" hidden
                      onChange={e => { if (e.target.files?.[0]) setDlFile(e.target.files[0]); }} />
                    {dlFile ? (
                      <Stack alignItems="center" spacing={1}>
                        <Typography color="success.main" fontWeight={700}>✓ {dlFile.name}</Typography>
                        <Typography variant="caption" color="text.secondary">Click to change</Typography>
                      </Stack>
                    ) : (
                      <Stack alignItems="center" spacing={1}>
                        <Typography variant="h4">🪪</Typography>
                        <Typography variant="body2" fontWeight={600}>Click to upload DL photo</Typography>
                        <Typography variant="caption" color="text.secondary">JPG, PNG or PDF — max 10MB</Typography>
                      </Stack>
                    )}
                  </Box>

                  {dlError && <Alert severity="error">{dlError}</Alert>}

                  <Stack direction="row" spacing={2}>
                    <Button variant="outlined" onClick={() => setStep(0)} sx={{ textTransform: "none" }}>Back</Button>
                    <Button fullWidth variant="contained" disabled={!dlFile || dlUploading}
                      onClick={async () => {
                        if (!dlFile) return;
                        setDlUploading(true); setDlError(null);
                        try {
                          // Create booking first if not yet created
                          let bId = bookingId;
                          if (!bId) {
                            const res = await api.post("/api/bookings", {
                              userId: userId ?? "unknown", vehicleId,
                              startDate: start!.toISOString(), endDate: end!.toISOString(),
                              rentalType, mileageOption: rideshare ? "UNLIMITED" : mileageOption,
                              pickupTime, dropoffTime, rideshareBooking: rideshare,
                              promoCode: promoResult ? promoCode.trim().toUpperCase() : undefined,
                            });
                            bId = res.data.id || "";
                            setBookingId(bId);
                          }
                          // Upload DL
                          const fd = new FormData();
                          fd.append("file", dlFile);
                          await api.post(`/api/bookings/${bId}/dl-upload`, fd,
                            { headers: { "Content-Type": "multipart/form-data" } });
                          setDlStatus("PENDING_REVIEW");
                          // Stay on DL step — show pending review message
                          // Admin must approve before insurance/payment steps unlock
                        } catch (e: any) {
                          setDlError(e?.response?.data?.error || "Upload failed. Please try again.");
                        } finally { setDlUploading(false); }
                      }}
                      sx={{ textTransform: "none", fontWeight: 700 }}>
                      {dlUploading ? "Creating booking & uploading..." : "Submit Driver License & Continue"}
                    </Button>
                  </Stack>
                </>
              )}
            </Stack>
          )}

          {/* ── Step 1 (DL valid) or Step 2 (DL needed): Insurance ── */}
          {((dlValid && step === 1) || (!dlValid && step === 2)) && bookingId && (
            <InsuranceStep rentalDays={estimate?.days ?? 1}
              onSelect={handleInsuranceSelect} onBack={() => setStep(dlValid ? 0 : 1)} />
          )}

          {/* ── Step 2 (DL valid) or Step 3 (DL needed): Payment ── */}
          {((dlValid && step === 2) || (!dlValid && step === 3)) && bookingId && (
            <Stack spacing={2} py={1}>
              <Typography variant="h6" fontWeight={700}>Payment</Typography>
              <Typography variant="body2" color="text.secondary">
                Total: <strong>${estimate ? (estimate.grandTotal + insuranceCost).toFixed(2) : "—"}</strong>
                {" "}· Security Deposit: <strong>${depositAmount.toFixed(2)}</strong>
              </Typography>

              {/* Payment method selector */}
              <Stack direction="row" spacing={1}>
                {(["CARD","CASH","SPLIT"] as const).map(m => (
                  <Button key={m} variant={payMethod === m ? "contained" : "outlined"}
                    onClick={() => setPayMethod(m)}
                    sx={{ textTransform: "none", flex: 1, fontWeight: 600 }}>
                    {m === "CARD" ? "💳 Card" : m === "CASH" ? "💵 Cash" : "🔀 Split"}
                  </Button>
                ))}
              </Stack>

              {payMethod === "CARD" && clientSecret && (
                <Elements stripe={stripePromise} options={{ clientSecret }}>
                  <PaymentForm depositAmount={depositAmount}
                    onSuccess={async (paymentIntentId: string) => {
                      if (bookingId && paymentIntentId) {
                        try {
                          await api.patch(`/api/bookings/${bookingId}/deposit-intent`, {
                            depositPaymentIntentId: paymentIntentId
                          });
                        } catch (e) { console.warn("Failed to save deposit intent ID", e); }
                      }
                      const confirmedStep = dlValid ? 3 : 4;
                      setStep(confirmedStep);
                      if (bookingId) onBooked?.(bookingId);
                    }}
                    onError={msg => setError(msg)}
                    onBack={() => setStep(dlValid ? 1 : 2)} />
                </Elements>
              )}

              {payMethod === "CASH" && (
                <Stack spacing={2}>
                  <Alert severity="info">
                    Pay in cash at pickup. Your booking will be held as <strong>REQUESTED</strong> until
                    MCR confirms cash receipt. Enter the amount you plan to pay:
                  </Alert>
                  <TextField fullWidth label="Cash Amount ($)" type="number"
                    value={cashAmount} onChange={e => setCashAmount(e.target.value)}
                    helperText="Enter full amount or partial — admin will confirm receipt"/>
                  <Stack direction="row" spacing={1}>
                    <Button variant="outlined" onClick={() => setStep(dlValid ? 1 : 2)}
                      sx={{ textTransform: "none" }}>Back</Button>
                    <Button fullWidth variant="contained" color="success"
                      disabled={cashSubmitting || !cashAmount}
                      onClick={async () => {
                        setCashSubmitting(true);
                        try {
                          await api.post(`/api/bookings/${bookingId}/cash-payment`, {
                            amount: parseFloat(cashAmount), method: "CASH"
                          });
                          const confirmedStep = dlValid ? 3 : 4;
                          setStep(confirmedStep);
                          if (bookingId) onBooked?.(bookingId);
                        } catch (e: any) {
                          setError(e?.response?.data?.error || "Failed to submit cash payment");
                        } finally { setCashSubmitting(false); }
                      }}
                      sx={{ textTransform: "none", fontWeight: 700 }}>
                      {cashSubmitting ? "Submitting..." : "Submit Cash Payment Intent"}
                    </Button>
                  </Stack>
                </Stack>
              )}

              {payMethod === "SPLIT" && (
                <Stack spacing={2}>
                  <Alert severity="info">
                    Split payment: pay part by cash and part by card.
                  </Alert>
                  <Stack direction="row" spacing={2}>
                    <TextField label="Cash Amount ($)" type="number" value={cashAmount}
                      onChange={e => { setCashAmount(e.target.value);
                        const total = estimate ? estimate.grandTotal + insuranceCost : 0;
                        setCardAmount((total - parseFloat(e.target.value || "0")).toFixed(2)); }}
                      sx={{ flex: 1 }}/>
                    <TextField label="Card Amount ($)" type="number" value={cardAmount}
                      onChange={e => setCardAmount(e.target.value)} sx={{ flex: 1 }}/>
                  </Stack>
                  {clientSecret && parseFloat(cardAmount) > 0 && (
                    <Elements stripe={stripePromise} options={{ clientSecret }}>
                      <PaymentForm depositAmount={parseFloat(cardAmount) || depositAmount}
                        onSuccess={async () => {
                          if (parseFloat(cashAmount) > 0) {
                            await api.post(`/api/bookings/${bookingId}/cash-payment`, {
                              amount: parseFloat(cashAmount), method: "SPLIT_CASH"
                            }).catch(() => {});
                          }
                          const confirmedStep = dlValid ? 3 : 4;
                          setStep(confirmedStep);
                          if (bookingId) onBooked?.(bookingId);
                        }}
                        onError={msg => setError(msg)}
                        onBack={() => setStep(dlValid ? 1 : 2)} />
                    </Elements>
                  )}
                </Stack>
              )}
            </Stack>
          )}

          {/* ── Step 3 (DL valid) or Step 4 (DL needed): Confirmed ── */}
          {((dlValid && step === 3) || (!dlValid && step === 4)) && (
            <Stack spacing={2} alignItems="center" py={3}>
              <CheckCircleIcon sx={{ fontSize: 64, color: "success.main" }} />
              <Typography variant="h6" fontWeight={700}>Booking Confirmed!</Typography>
              <Typography variant="body2" color="text.secondary" textAlign="center">
                Deposit paid. Your booking ID is<br />
                <strong>#{bookingId?.slice(-8).toUpperCase()}</strong>
              </Typography>
              {promoResult && (
                <Alert severity="success" sx={{ width: "100%" }} icon={<LocalOfferIcon />}>
                  Promo code <strong>{promoResult.code}</strong> applied — you saved ${promoResult.discountAmount.toFixed(2)}!
                </Alert>
              )}
              {insuranceType === "DECLINED" && (
                <Alert severity="warning" sx={{ width: "100%" }}>
                  Remember to bring proof of insurance at vehicle pickup.
                </Alert>
              )}
              {insuranceType === "OWN" && (
                <Alert severity="info" sx={{ width: "100%" }}>
                  Your uploaded insurance will be verified by staff before check-in.
                </Alert>
              )}
              {insuranceType === "PROVIDER" && insurancePlan && (
                <Alert severity="success" sx={{ width: "100%" }}>
                  {insurancePlan.planName} coverage confirmed for this trip.
                </Alert>
              )}
              <Button variant="contained" onClick={onClose}
                sx={{ textTransform: "none", fontWeight: 600, px: 4 }}>
                Done
              </Button>
            </Stack>
          )}
        </Stack>
      </DialogContent>

      {step === 0 && (
        <DialogActions sx={{ px: 3, pb: 2, pt: 1 }}>
          <Button onClick={onClose} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={estimate ? (dlValid ? proceedToInsurance : () => setStep(1)) : computeEstimate}
            disabled={loading}
            sx={{ textTransform: "none", fontWeight: 600, minWidth: 160 }}>
            {loading ? <CircularProgress size={20} color="inherit" /> : estimate ? (dlValid ? "Continue to Insurance" : "Continue to Driver License") : "Calculate Price First"}
          </Button>
        </DialogActions>
      )}
    </Dialog>
  );
};

export default BookingDialog;
