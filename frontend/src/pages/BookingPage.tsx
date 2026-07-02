import React, { useEffect, useState } from "react";
import { useParams, useNavigate, useSearchParams } from "react-router-dom";
import {
  Box, Stack, Typography, Button, ToggleButtonGroup, ToggleButton,
  TextField, Alert, CircularProgress, Chip, Divider, Card, CardContent,
  FormControlLabel, Switch, Paper
} from "@mui/material";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import dayjs, { Dayjs } from "dayjs";
import SpeedIcon      from "@mui/icons-material/Speed";
import LocalTaxiIcon  from "@mui/icons-material/LocalTaxi";
import ArrowBackIcon  from "@mui/icons-material/ArrowBack";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { loadStripe } from "@stripe/stripe-js";
import { Elements } from "@stripe/react-stripe-js";
import { PaymentForm } from "../components/BookingDialog";
const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "pk_live_51NpNayEfIWnhA9dgEUBNBdS1na4tubAgmC1yn0g2cR9QLV15yUBmKmPe5jQhufU2Btqcz7gZGIRyodxHhHnjOX0Y005zXtpWfH");

const TAX_RATE = 8.25;
const CAR_FALLBACK = "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

const BookingPage: React.FC = () => {
  const { vehicleId } = useParams<{ vehicleId: string }>();
  const navigate = useNavigate();
  const { accessToken, userId } = useAuth();

  // Vehicle
  const [vehicle,   setVehicle]   = useState<any>(null);
  const [vLoading,  setVLoading]  = useState(true);

  // Booking settings
  const [allowedTimes,    setAllowedTimes]    = useState<string[]>([]);
  const [minLeadHours,    setMinLeadHours]    = useState(2);
  const [bookedRanges,    setBookedRanges]    = useState<any[]>([]);
  const [depositAmount,   setDepositAmount]   = useState(100);

  // Form state
  const [rentalType,   setRentalType]   = useState("DAILY");
  const [start,        setStart]        = useState<Dayjs | null>(null);
  const [end,          setEnd]          = useState<Dayjs | null>(null);
  const [pickupTime,   setPickupTime]   = useState("10:00");
  const [dropoffTime,  setDropoffTime]  = useState("10:00");
  const [mileageOption,setMileageOption]= useState("UNLIMITED");
  const [rideshare,    setRideshare]    = useState(false);
  const [promoCode,    setPromoCode]    = useState("");
  const [promoResult,  setPromoResult]  = useState<any>(null);
  const [specialReqs,  setSpecialReqs]  = useState("");
  const [pickupLocation, setPickupLocation] = useState("Prosper, TX (Home Location)");

  // Estimate
  const [estimate,  setEstimate]  = useState<any>(null);
  const [loading,   setLoading]   = useState(false);
  const [error,     setError]     = useState<string | null>(null);
  const [bookingId, setBookingId] = useState<string | null>(() => sessionStorage.getItem("mcr_pending_booking"));
  const persistBookingId = (id: string) => { setBookingId(id); sessionStorage.setItem("mcr_pending_booking", id); sessionStorage.setItem("mcr_pending_vehicle", vehicleId || ""); };
  const [step,      setStep]      = useState<"configure"|"dl"|"pending"|"insurance"|"payment"|"confirmed">(() => (sessionStorage.getItem("mcr_pending_booking") ? "pending" : "configure") as any);
  const [bookingStatus, setBookingStatus] = useState<string>("");
  const [insuranceType, setInsuranceType] = useState<string | null>(null);
  const [insurancePolicyUrl, setInsurancePolicyUrl] = useState<string>("");
  const [insuranceUploading, setInsuranceUploading] = useState(false);
  const [insurancePlans, setInsurancePlans] = useState<any[]>([]);
  const [selectedPlan, setSelectedPlan] = useState<any>(null);
  const [clientSecret, setClientSecret] = useState<string | null>(null);
  const [payMethod, setPayMethod] = useState<"CARD"|"CASH"|"SPLIT">("CARD");
  const [cashAmount, setCashAmount] = useState("");
  const [cashSubmitting, setCashSubmitting] = useState(false);
  const [paymentTotal, setPaymentTotal] = useState(0);
  const [searchParams] = useSearchParams();

  // Resume existing booking after DL approval
  const resumeId = searchParams.get("resume");
  useEffect(() => {
    if (resumeId) {
      persistBookingId(resumeId);
      api.get(`/api/bookings/${resumeId}`)
        .then(r => {
          const b = r.data;
          setBookingStatus(b.status);
          if (b.dlApprovedAt || b.status === "REQUESTED") {
            setStep("insurance");
          } else if (b.status === "LICENSE_REVIEW") {
            setStep("pending");
          }
        })
        .catch(() => {});
    }
  }, [resumeId]);

  // Fetch insurance plans when insurance step is active
  useEffect(() => {
    if (step === "insurance" && insurancePlans.length === 0) {
      const days = estimate?.days || 1;
      api.get(`/api/bookings/insurance/plans?days=${days}`)
        .then(r => setInsurancePlans(Array.isArray(r.data) ? r.data : []))
        .catch(() => {});
    }
  }, [step]);
  const [dlFile,    setDlFile]    = useState<File | null>(null);
  const [dlUploading, setDlUploading] = useState(false);
  const [dlError,   setDlError]   = useState<string | null>(null);

  useEffect(() => {
    if (!accessToken) { navigate("/login"); return; }
    if (!vehicleId) return;

    // Load vehicle
    api.get(`/api/vehicles/${vehicleId}`)
      .then(r => { setVehicle(r.data); setMileageOption(r.data.mileageType === 'LIMITED' ? 'LIMITED' : 'UNLIMITED'); })
      .catch(() => navigate("/vehicles"))
      .finally(() => setVLoading(false));

    // Load settings
    api.get("/api/rental-settings").then(r => {
      setAllowedTimes(r.data?.allowedPickupTimes || []);
      setMinLeadHours(r.data?.minLeadTimeHours || 2);
      if (r.data?.allowedPickupTimes?.length > 0) setPickupTime(r.data.allowedPickupTimes[0]);
    }).catch(() => {});

    // Load booked dates
    Promise.all([
      api.get(`/api/bookings/vehicle/${vehicleId}/booked-dates`).catch(() => ({ data: [] })),
      api.get(`/api/vehicles/${vehicleId}/blocked-dates`).catch(() => ({ data: [] })),
    ]).then(([b, bl]) => setBookedRanges([...(b.data || []), ...(bl.data || [])]));

    // Load deposit
    api.get("/api/bookings/dl-check").then(r => {}).catch(() => {});
  }, [vehicleId, accessToken]);

  const isDateBooked = (day: Dayjs) =>
    bookedRanges.some(r => {
      const s = dayjs(r.startDate), e = dayjs(r.endDate);
      return (day.isSame(s,"day") || day.isAfter(s)) && (day.isSame(e,"day") || day.isBefore(e));
    });

  const isStartDisabled = (day: Dayjs) =>
    day.isBefore(dayjs(),"day") || isDateBooked(day);

  const isEndDisabled = (day: Dayjs) => {
    if (!start) return false;
    if (day.isBefore(start,"day") || day.isSame(start,"day")) return true;
    let d = start.add(1,"day");
    while (d.isBefore(day) || d.isSame(day,"day")) { if (isDateBooked(d)) return true; d = d.add(1,"day"); }
    return false;
  };

  const computeEstimate = () => {
    if (!start || !end || !vehicle) return;
    const days = Math.max(1, end.diff(start,"day"));
    const dr = vehicle.dailyRate || 0;
    const wr = vehicle.weeklyRate;
    const mr = vehicle.monthlyRate;
    let base = 0;
    if (rentalType === "WEEKLY" && wr) base = wr * Math.max(1, Math.floor(days/7));
    else if (rentalType === "MONTHLY" && mr) base = mr * Math.max(1, Math.floor(days/30));
    else base = dr * days;
    const discount   = 0;
    const total      = base;
    const tax        = total * (TAX_RATE/100);
    const grandTotal = total + tax;
    setEstimate({ days, rentalType, basePrice: base, discountPercent: discount,
      totalPrice: total, taxAmount: tax, grandTotal, depositAmount });
  };

  useEffect(() => {
    if (!start || !end || !vehicle) return;
    const days = Math.max(1, end.diff(start, "day"));
    if (days >= 30 && vehicle.monthlyRate && rentalType !== "MONTHLY") {
      setRentalType("MONTHLY");
    } else if (days >= 7 && days < 30 && vehicle.weeklyRate && rentalType !== "WEEKLY") {
      setRentalType("WEEKLY");
    } else if (days < 7 && rentalType !== "DAILY") {
      setRentalType("DAILY");
    }
  }, [start, end, vehicle]);

  useEffect(() => { setEstimate(null); }, [start, end, rentalType, mileageOption, rideshare]);
  useEffect(() => { if (start && end) computeEstimate(); }, [start, end, rentalType, mileageOption, rideshare, vehicle]);

  const handleBook = async () => {
    if (!start || !end) { setError("Please select dates."); return; }
    if (!estimate) { setError("Please wait for price calculation."); return; }
    // Go to DL upload step first
    setError(null);
    setStep("dl");
  };

  const submitWithDL = async () => {
    if (!dlFile) { setDlError("Please upload a photo of your driver license."); return; }
    setDlUploading(true); setDlError(null);
    try {
      // Create booking
      const res = await api.post("/api/bookings", {
        userId: userId ?? "unknown", vehicleId,
        startDate: start!.toISOString(), endDate: end!.toISOString(),
        rentalType, mileageOption: rideshare ? "UNLIMITED" : mileageOption,
        pickupTime, dropoffTime, rideshareBooking: rideshare,
      });
      const bId = res.data.id;
      persistBookingId(bId);
      // Upload DL
      const fd = new FormData();
      fd.append("file", dlFile);
      await api.post(`/api/bookings/${bId}/dl-upload`, fd,
        { headers: { "Content-Type": "multipart/form-data" } });
      setBookingStatus("LICENSE_REVIEW");
      setStep("pending");
    } catch (e: any) {
      const apiError = e?.response?.data?.error;
      const status   = e?.response?.status;
      if (status === 409) setDlError("These dates are already booked. Please go back and select different dates.");
      else if (status === 401 || status === 403) setDlError("Session expired. Please log in again.");
      else setDlError(apiError || "Failed to submit booking. Please try again.");
    } finally { setDlUploading(false); }
  };

  const fmtTime = (t: string) => {
    const [h, m] = t.split(":").map(Number);
    return `${h%12||12}:${m.toString().padStart(2,"0")} ${h>=12?"PM":"AM"}`;
  };

  // Show pending screen even if vehicle hasn't loaded
  if (step === "pending" || step === "success") {
    const savedVehicleId = vehicleId || sessionStorage.getItem("mcr_pending_vehicle") || "";
    return (
      <Box sx={{ maxWidth: 600, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
        <CheckCircleIcon sx={{ fontSize: 72, color: "warning.main", mb: 2 }}/>
        <Typography variant="h5" fontWeight={700} mb={1}>Driver License Under Review</Typography>
        <Typography color="text.secondary" mb={3}>
          Your driver license has been submitted. MCR will review and approve within 1 hour. You'll receive an email once approved.
        </Typography>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <Stack direction="row" spacing={2} justifyContent="center">
          <Button variant="contained" color="primary" sx={{ textTransform: "none", fontWeight: 700 }}
            onClick={async () => {
              try {
                let bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                if (!bId) {
                  const bRes = await api.get(`/api/bookings/user/${userId}`);
                  const bks = Array.isArray(bRes.data) ? bRes.data : [];
                  const pending = bks.find((b: any) => ["LICENSE_REVIEW","REQUESTED"].includes(b.status));
                  if (pending) { bId = pending.id; persistBookingId(pending.id); }
                }
                if (!bId) { navigate("/dashboard"); return; }
                const r = await api.get(`/api/bookings/${bId}`);
                const s = r.data?.status || "";
                if (r.data?.dlApprovedAt || s === "REQUESTED") {
                  persistBookingId(bId);
                  // Load vehicle if needed
                  if (!vehicle && r.data?.vehicleId) {
                    const vRes = await api.get(`/api/vehicles/${r.data.vehicleId}`);
                    setVehicle(vRes.data);
                  }
                  setStep("insurance");
                } else {
                  setError("Still under review. Please check back shortly.");
                }
              } catch (e) { setError("Could not check status. Try again."); }
            }}>
            🔄 Check Approval Status
          </Button>
          <Button variant="contained" onClick={() => navigate("/dashboard")}>View My Bookings</Button>
          <Button variant="outlined" onClick={() => navigate("/vehicles")}>Back to Fleet</Button>
        </Stack>
      </Box>
    );
  }

  // Show pending screen even if vehicle hasn't loaded
  if (step === "pending" || step === "success") {
    const savedVehicleId = vehicleId || sessionStorage.getItem("mcr_pending_vehicle") || "";
    return (
      <Box sx={{ maxWidth: 600, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
        <CheckCircleIcon sx={{ fontSize: 72, color: "warning.main", mb: 2 }}/>
        <Typography variant="h5" fontWeight={700} mb={1}>Driver License Under Review</Typography>
        <Typography color="text.secondary" mb={3}>
          Your driver license has been submitted. MCR will review and approve within 1 hour. You'll receive an email once approved.
        </Typography>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <Stack direction="row" spacing={2} justifyContent="center">
          <Button variant="contained" color="primary" sx={{ textTransform: "none", fontWeight: 700 }}
            onClick={async () => {
              try {
                let bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                if (!bId) {
                  const bRes = await api.get(`/api/bookings/user/${userId}`);
                  const bks = Array.isArray(bRes.data) ? bRes.data : [];
                  const pending = bks.find((b: any) => ["LICENSE_REVIEW","REQUESTED"].includes(b.status));
                  if (pending) { bId = pending.id; persistBookingId(pending.id); }
                }
                if (!bId) { navigate("/dashboard"); return; }
                const r = await api.get(`/api/bookings/${bId}`);
                const s = r.data?.status || "";
                if (r.data?.dlApprovedAt || s === "REQUESTED") {
                  persistBookingId(bId);
                  // Load vehicle if needed
                  if (!vehicle && r.data?.vehicleId) {
                    const vRes = await api.get(`/api/vehicles/${r.data.vehicleId}`);
                    setVehicle(vRes.data);
                  }
                  setStep("insurance");
                } else {
                  setError("Still under review. Please check back shortly.");
                }
              } catch (e) { setError("Could not check status. Try again."); }
            }}>
            🔄 Check Approval Status
          </Button>
          <Button variant="contained" onClick={() => navigate("/dashboard")}>View My Bookings</Button>
          <Button variant="outlined" onClick={() => navigate("/vehicles")}>Back to Fleet</Button>
        </Stack>
      </Box>
    );
  }

  if (vLoading) return <Box display="flex" justifyContent="center" pt={10}><CircularProgress/></Box>;
  if (!vehicle) return null;

  if (step === "dl") return (
    <Box sx={{ maxWidth: 600, mx: "auto", mt: 6, px: 2 }}>
      <Button startIcon={<ArrowBackIcon/>} onClick={() => setStep("configure")}
        sx={{ textTransform: "none", mb: 3 }}>Back to booking details</Button>
      <Typography variant="h5" fontWeight={700} mb={1}>Upload Driver License</Typography>
      <Typography color="text.secondary" mb={3}>
        We require a valid driver license before confirming your booking.
        MCR will review and approve your booking within 1 hour.
      </Typography>
      {dlError && <Alert severity="error" sx={{ mb: 2 }}>{dlError}</Alert>}
      <Box sx={{ border: "2px dashed", borderColor: dlFile ? "success.main" : "divider",
        borderRadius: 2, p: 4, textAlign: "center", cursor: "pointer", mb: 2,
        backgroundColor: dlFile ? "success.50" : "background.paper" }}
        onClick={() => document.getElementById("dl-upload-input")?.click()}>
        <input id="dl-upload-input" type="file" accept="image/*,.pdf" hidden
          onChange={e => { setDlFile(e.target.files?.[0] || null); setDlError(null); }}/>
        {dlFile ? (
          <Box>
            <Typography variant="h4">✅</Typography>
            <Typography fontWeight={600} color="success.main">{dlFile.name}</Typography>
            <Typography variant="caption" color="text.secondary">Click to change</Typography>
          </Box>
        ) : (
          <Box>
            <Typography variant="h4">🪪</Typography>
            <Typography fontWeight={600}>Click to upload driver license photo</Typography>
            <Typography variant="caption" color="text.secondary">JPG, PNG or PDF — max 10MB</Typography>
          </Box>
        )}
      </Box>
      <Button fullWidth variant="contained" size="large" disabled={!dlFile || dlUploading}
        onClick={submitWithDL}
        sx={{ textTransform: "none", fontWeight: 700, py: 1.5 }}>
        {dlUploading ? <><CircularProgress size={20} color="inherit" sx={{ mr: 1 }}/> Submitting...</> :
          "Submit Booking with Driver License"}
      </Button>
      <Typography variant="caption" color="text.secondary" display="block" textAlign="center" mt={2}>
        🔒 Your license is securely stored and only used for identity verification
      </Typography>
    </Box>
  );


  // ── Insurance Step ─────────────────────────────────────────────────────
  if (step === "insurance") return (
    <Box sx={{ maxWidth: 600, mx: "auto", mt: 4, px: 2 }}>
      <Typography variant="h5" fontWeight={700} mb={1}>Select Insurance</Typography>
      <Typography color="text.secondary" mb={3}>
        Booking #{bookingId?.slice(-8).toUpperCase()} · {vehicle.year} {vehicle.make} {vehicle.model}
      </Typography>
      <Stack spacing={2}>
        <Alert severity="info">Choose your insurance option before completing payment.</Alert>
        {[
          { type: "DECLINED", label: "❌ Decline Insurance", desc: "I have my own personal auto insurance" },
          { type: "OWN",      label: "📄 Upload My Insurance", desc: "Upload proof of your own coverage" },
          { type: "PROVIDER", label: "🛡️ MCR Protection Plan", desc: "MCR will contact you with coverage options" },
        ].map(opt => (
          <Box key={opt.type} onClick={() => setInsuranceType(opt.type)}
            sx={{ border: "2px solid", borderColor: insuranceType === opt.type ? "primary.main" : "divider",
              borderRadius: 2, p: 2, cursor: "pointer", backgroundColor: insuranceType === opt.type ? "primary.50" : "background.paper" }}>
            <Typography fontWeight={700}>{opt.label}</Typography>
            <Typography variant="body2" color="text.secondary">{opt.desc}</Typography>
          </Box>
        ))}
        {insuranceType === "PROVIDER" && insurancePlans.length > 0 && (
          <Box sx={{ border: "1px solid", borderColor: "divider", borderRadius: 2, p: 2 }}>
            <Typography variant="body2" fontWeight={600} mb={1}>Select Coverage Level</Typography>
            <Stack spacing={1}>
              {insurancePlans.map((plan: any) => (
                <Box key={plan.planId} onClick={() => setSelectedPlan(plan)}
                  sx={{ border: "2px solid", borderColor: selectedPlan?.planId === plan.planId ? "primary.main" : "divider",
                    borderRadius: 2, p: 1.5, cursor: "pointer", backgroundColor: selectedPlan?.planId === plan.planId ? "primary.50" : "background.paper" }}>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography fontWeight={600} fontSize="0.9rem">{plan.planName}</Typography>
                    <Typography fontWeight={700} color="primary.main">${plan.dailyRate}/day · ${plan.totalCost} total</Typography>
                  </Stack>
                  <Typography variant="caption" color="text.secondary">{plan.description}</Typography>
                </Box>
              ))}
            </Stack>
          </Box>
        )}
        {insuranceType === "OWN" && (
          <Box sx={{ border: "1px solid", borderColor: "divider", borderRadius: 2, p: 2 }}>
            <Typography variant="body2" fontWeight={600} mb={1}>Upload Insurance Document</Typography>
            <Box sx={{ border: "2px dashed", borderColor: insurancePolicyUrl ? "success.main" : "divider",
              borderRadius: 2, p: 2, textAlign: "center", cursor: "pointer" }}
              onClick={() => document.getElementById("ins-upload")?.click()}>
              <input id="ins-upload" type="file" accept="image/*,.pdf" hidden
                onChange={async e => {
                  const file = e.target.files?.[0]; if (!file) return;
                  setInsuranceUploading(true);
                  try {
                    const fd = new FormData(); fd.append("file", file);
                    const r = await api.post("/api/uploads/evidence", fd,
                      { headers: { "Content-Type": "multipart/form-data" }});
                    setInsurancePolicyUrl(r.data?.url || r.data?.fileUrl || r.data?.s3Url || "");
                  } catch { setError("Failed to upload. Try again."); }
                  finally { setInsuranceUploading(false); }
                }}/>
              {insuranceUploading ? <CircularProgress size={20}/> :
                insurancePolicyUrl ? <Typography color="success.main" fontWeight={600}>✅ Document uploaded</Typography> :
                <Typography variant="body2" color="text.secondary">Click to upload PDF or image (max 10MB)</Typography>}
            </Box>
          </Box>
        )}
        <Stack direction="row" spacing={2} mt={1}>
          <Button variant="outlined" onClick={() => setStep("pending")} sx={{ textTransform: "none" }}>Back</Button>
          <Button fullWidth variant="contained" disabled={!insuranceType}
            onClick={async () => {
              try {
                const bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                if (!bId) { setError("No booking found."); return; }
                // Build payload based on type
                let insurancePayload: any = { type: insuranceType };
                if (insuranceType === "OWN") {
                  if (!insurancePolicyUrl) { setError("Please upload your insurance document first."); return; }
                  insurancePayload.uploadedPolicyUrl = insurancePolicyUrl;
                } else if (insuranceType === "PROVIDER") {
                  if (!selectedPlan) { setError("Please select a coverage plan."); return; }
                  insurancePayload = { type: "PROVIDER", planId: selectedPlan.planId, provider: selectedPlan.provider };
                }
                await api.put(`/api/bookings/${bId}/insurance`, insurancePayload);
                // Get booking total — insurance cost NOT included (insurance billing not yet live)
                const insuranceCostAdd = 0; // TODO: re-enable when Bonzah/Sure integration is live
                let amount = (estimate?.grandTotal || 0) + insuranceCostAdd;
                if (!amount) {
                  const bRes = await api.get(`/api/bookings/${bId}`);
                  amount = bRes.data?.grandTotal || bRes.data?.totalPrice || 100;
                }
                setPaymentTotal(amount);
                const intentRes = await api.post("/api/payments/create-intent", {
                  amount, bookingId: bId
                });
                setClientSecret(intentRes.data.clientSecret);
                setBookingId(bId);
                setStep("payment");
              } catch (e: any) {
                setError(e?.response?.data?.error || "Failed to proceed. Try again.");
              }
            }}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            Continue to Payment →
          </Button>
        </Stack>
      </Stack>
    </Box>
  );

  // ── Payment Step ────────────────────────────────────────────────────────
  if (step === "payment") return (
    <Box sx={{ maxWidth: 600, mx: "auto", mt: 4, px: 2 }}>
      <Typography variant="h5" fontWeight={700} mb={1}>Complete Payment</Typography>
      <Typography color="text.secondary" mb={3}>
        Total: <strong>${paymentTotal ? paymentTotal.toFixed(2) : estimate ? estimate.grandTotal.toFixed(2) : "—"}</strong> · Security Deposit: <strong>$100.00</strong> refundable
      </Typography>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
      <Stack direction="row" spacing={1} mb={2}>
        {(["CARD","CASH","SPLIT"] as const).map(m => (
          <Button key={m} variant={payMethod === m ? "contained" : "outlined"}
            onClick={() => setPayMethod(m)} sx={{ textTransform: "none", flex: 1, fontWeight: 600 }}>
            {m === "CARD" ? "💳 Card" : m === "CASH" ? "💵 Cash" : "🔀 Split"}
          </Button>
        ))}
      </Stack>

      {payMethod === "CASH" && (
        <Stack spacing={2}>
          <Alert severity="info">Pay in cash at pickup. Your booking will be held pending admin confirmation of cash receipt.</Alert>
          <TextField fullWidth label="Cash Amount ($)" type="number"
            value={cashAmount} onChange={e => setCashAmount(e.target.value)}/>
          <Stack direction="row" spacing={1}>
            <Button variant="outlined" onClick={() => setStep("insurance")} sx={{ textTransform: "none" }}>Back</Button>
            <Button fullWidth variant="contained" color="success" disabled={cashSubmitting || !cashAmount}
              onClick={async () => {
                setCashSubmitting(true);
                try {
                  await api.post(`/api/bookings/${bookingId}/cash-payment`, {
                    amount: parseFloat(cashAmount), method: "CASH"
                  });
                  setStep("confirmed");
                  onBooked?.(bookingId!);
                } catch (e: any) {
                  setError(e?.response?.data?.error || "Failed to submit.");
                } finally { setCashSubmitting(false); }
              }}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              {cashSubmitting ? "Submitting..." : "Submit Cash Payment Intent"}
            </Button>
          </Stack>
        </Stack>
      )}

      {payMethod === "CARD" && clientSecret && (
        <Elements stripe={stripePromise} options={{ clientSecret }}>
          <PaymentForm depositAmount={paymentTotal || estimate?.grandTotal || estimate?.depositAmount || 100}
            onSuccess={() => { setStep("confirmed"); onBooked?.(bookingId!); }}
            onError={msg => setError(msg)}
            onBack={() => setStep("insurance")} />
        </Elements>
      )}

      {payMethod === "SPLIT" && (
        <Stack spacing={2}>
          <Alert severity="info">Split: part cash, part card.</Alert>
          <Stack direction="row" spacing={2}>
            <TextField label="Cash Amount ($)" type="number" value={cashAmount}
              onChange={e => { setCashAmount(e.target.value);
                const total = estimate?.grandTotal || 0;
                setClientSecret(null);
              }} sx={{ flex: 1 }}/>
            <TextField label="Card Amount ($)" type="number"
              value={cashAmount ? ((estimate?.grandTotal || 0) - parseFloat(cashAmount || "0")).toFixed(2) : ""}
              sx={{ flex: 1 }} InputProps={{ readOnly: true }}/>
          </Stack>
          {clientSecret && (
            <Elements stripe={stripePromise} options={{ clientSecret }}>
              <PaymentForm depositAmount={parseFloat(((estimate?.grandTotal || 0) - parseFloat(cashAmount || "0")).toFixed(2))}
                onSuccess={async () => {
                  await api.post(`/api/bookings/${bookingId}/cash-payment`, {
                    amount: parseFloat(cashAmount), method: "SPLIT_CASH"
                  }).catch(() => {});
                  setStep("confirmed");
                  onBooked?.(bookingId!);
                }}
                onError={msg => setError(msg)}
                onBack={() => setStep("insurance")} />
            </Elements>
          )}
          <Button variant="outlined" onClick={async () => {
            try {
              const intentRes = await api.post("/api/payments/create-intent", {
                amount: (estimate?.grandTotal || 0) - parseFloat(cashAmount || "0"), bookingId
              });
              setClientSecret(intentRes.data.clientSecret);
            } catch (e: any) { setError("Failed to initialize card payment."); }
          }} sx={{ textTransform: "none" }}>Setup Card Payment</Button>
        </Stack>
      )}
    </Box>
  );

  // ── Confirmed Step ──────────────────────────────────────────────────────
  if (step === "confirmed") return (
    <Box sx={{ maxWidth: 600, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <CheckCircleIcon sx={{ fontSize: 72, color: "success.main", mb: 2 }}/>
      <Typography variant="h5" fontWeight={700} mb={1}>Booking Confirmed! 🎉</Typography>
      <Typography color="text.secondary" mb={3}>
        Your booking for the {vehicle?.year} {vehicle?.make} {vehicle?.model} is confirmed. Check your email for details.
      </Typography>
      {extendSuccess && <Alert severity="success" sx={{ mb: 2 }}>Trip extended successfully!</Alert>}
      {extendError && <Alert severity="error" sx={{ mb: 2 }}>{extendError}</Alert>}
      {extendOpen && (
        <Box sx={{ textAlign: "left", border: "1px solid", borderColor: "divider", borderRadius: 2, p: 2, mb: 2 }}>
          <Typography fontWeight={700} mb={1}>📅 Extend Your Trip</Typography>
          {!extendPreview && !extendPaid && (
            <>
              <Typography variant="body2" color="text.secondary" mb={2}>
                Select a new end date to see pricing. No additional deposit required.
              </Typography>
              <LocalizationProvider dateAdapter={AdapterDayjs}>
                <DatePicker label="New End Date" value={newEndDate}
                  onChange={(d) => { setNewEndDate(d); setExtendPreview(null); }}
                  minDate={dayjs().add(1, "day")}
                  slotProps={{ textField: { fullWidth: true, size: "small" } }}/>
              </LocalizationProvider>
              <Stack direction="row" spacing={1} mt={2}>
                <Button variant="outlined" onClick={() => { setExtendOpen(false); setExtendPreview(null); }}
                  sx={{ textTransform: "none" }}>Cancel</Button>
                <Button fullWidth variant="contained" disabled={!newEndDate || extending}
                  onClick={async () => {
                    setExtending(true); setExtendError(null);
                    try {
                      const bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                      const r = await api.post(`/api/bookings/${bId}/extend-preview`, {
                        newEndDate: newEndDate.toISOString()
                      });
                      setExtendPreview(r.data);
                    } catch (e: any) {
                      setExtendError(e?.response?.data?.error || "Dates not available.");
                    } finally { setExtending(false); }
                  }}
                  sx={{ textTransform: "none", fontWeight: 700 }}>
                  {extending ? "Checking..." : "Check Availability & Price"}
                </Button>
              </Stack>
            </>
          )}
          {extendPreview && !extendPaid && (
            <Stack spacing={2}>
              <Alert severity="success">✅ Dates available!</Alert>
              <Box sx={{ backgroundColor: "grey.50", borderRadius: 2, p: 2 }}>
                <Typography variant="body2" color="text.secondary">Additional {extendPreview.additionalDays} day{extendPreview.additionalDays > 1 ? "s" : ""}</Typography>
                <Typography variant="h6" fontWeight={700}>${extendPreview.totalCost.toFixed(2)}</Typography>
                <Typography variant="caption" color="text.secondary">
                  ${extendPreview.extensionCost.toFixed(2)} + ${extendPreview.taxAmount.toFixed(2)} tax · No additional deposit
                </Typography>
              </Box>
              <Stack direction="row" spacing={1}>
                <Button variant="outlined" onClick={() => setExtendPreview(null)} sx={{ textTransform: "none" }}>Back</Button>
                <Button fullWidth variant="contained" disabled={extending}
                  onClick={async () => {
                    setExtending(true); setExtendError(null);
                    try {
                      const bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                      const r = await api.post("/api/payments/create-intent", {
                        amount: extendPreview.totalCost, bookingId: bId
                      });
                      setExtendClientSecret(r.data.clientSecret);
                    } catch (e: any) {
                      setExtendError("Failed to initialize payment.");
                    } finally { setExtending(false); }
                  }}
                  sx={{ textTransform: "none", fontWeight: 700 }}>
                  Pay ${extendPreview?.totalCost?.toFixed(2)} to Extend
                </Button>
              </Stack>
              {extendClientSecret && (
                <Elements stripe={stripePromise} options={{ clientSecret: extendClientSecret }}>
                  <PaymentForm depositAmount={extendPreview.totalCost}
                    onSuccess={async () => {
                      try {
                        const bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                        await api.post(`/api/bookings/${bId}/extend-customer`, {
                          newEndDate: newEndDate.toISOString()
                        });
                        setExtendPaid(true); setExtendSuccess(true); setExtendOpen(false);
                      } catch (e: any) {
                        setExtendError("Payment succeeded but extension failed. Contact support.");
                      }
                    }}
                    onError={msg => setExtendError(msg)}
                    onBack={() => setExtendClientSecret(null)} />
                </Elements>
              )}
            </Stack>
          )}
        </Box>
      )}
      <Stack spacing={2} alignItems="center">
        <Button variant="contained" onClick={() => navigate("/dashboard")}
          sx={{ textTransform: "none", fontWeight: 700, minWidth: 200 }}>
          View My Bookings
        </Button>
        {!extendOpen && !extendSuccess && (
          <Button variant="outlined" onClick={() => setExtendOpen(true)}
            sx={{ textTransform: "none", fontWeight: 600, minWidth: 200 }}>
            📅 Extend My Trip
          </Button>
        )}
        <Button variant="text" onClick={() => navigate("/vehicles")}
          sx={{ textTransform: "none", color: "text.secondary" }}>
          Back to Fleet
        </Button>
      </Stack>
    </Box>
  );

  if (step === "pending_old_remove" || step === "success_old_remove") return (
    <Box sx={{ maxWidth: 600, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <CheckCircleIcon sx={{ fontSize: 72, color: step === "confirmed" ? "success.main" : "warning.main", mb: 2 }}/>
      <Typography variant="h5" fontWeight={700} mb={1}>
        {step === "confirmed" ? "Booking Confirmed!" : "Driver License Under Review"}
      </Typography>
      <Typography color="text.secondary" mb={3}>
        {step === "confirmed"
          ? `Your booking for the ${vehicle.make} ${vehicle.model} has been confirmed.`
          : `Your driver license has been submitted. MCR will review and approve within 1 hour. You'll receive an email once approved.`}
        You'll receive a confirmation email shortly.
      </Typography>
      <Stack direction="row" spacing={2} justifyContent="center">
        {step !== "confirmed" && (
          <Button variant="contained" color="primary" sx={{ textTransform: "none", fontWeight: 700, mb: 1 }}
            onClick={async () => {
              try {
                let bId = bookingId || sessionStorage.getItem("mcr_pending_booking");
                if (!bId) {
                  // Find latest pending booking for this user
                  const bRes = await api.get(`/api/bookings/user/${userId}`);
                  const bookings = Array.isArray(bRes.data) ? bRes.data : [];
                  const pending = bookings.find((b: any) => ["LICENSE_REVIEW","REQUESTED"].includes(b.status));
                  if (pending) { bId = pending.id; persistBookingId(pending.id); }
                }
                if (!bId) { navigate("/dashboard"); return; }
                const r = await api.get(`/api/bookings/${bId}`);
                const s = r.data?.status || "";
                setBookingStatus(s);
                if (r.data?.dlApprovedAt || s === "REQUESTED") {
                  setStep("insurance");
                } else {
                  setError("Still under review. Please check back shortly.");
                }
              } catch { setError("Could not check status. Try again."); }
            }}>
            🔄 Check Approval Status
          </Button>
        )}
        <Button variant="contained" onClick={() => navigate("/dashboard")}>View My Bookings</Button>
        <Button variant="outlined" onClick={() => navigate("/vehicles")}>Back to Fleet</Button>
      </Stack>
    </Box>
  );

  return (
    <LocalizationProvider dateAdapter={AdapterDayjs}>
      <Box sx={{ maxWidth: 1100, mx: "auto", px: { xs: 2, md: 4 }, py: 4 }}>

        {/* Back button */}
        <Button startIcon={<ArrowBackIcon/>} onClick={() => navigate("/vehicles")}
          sx={{ textTransform: "none", mb: 2 }}>
          Back to Fleet
        </Button>

        <Stack direction={{ xs: "column", lg: "row" }} spacing={4}>

          {/* ── Left: Vehicle info ── */}
          <Box sx={{ flex: "0 0 340px" }}>
            <Card sx={{ borderRadius: 3, overflow: "hidden", position: "sticky", top: 80 }}>
              <Box sx={{ height: 220, overflow: "hidden" }}>
                <img src={vehicle.imageUrl || CAR_FALLBACK} alt={vehicle.make}
                  style={{ width: "100%", height: "100%", objectFit: "cover" }}/>
              </Box>
              <CardContent>
                <Typography variant="h6" fontWeight={700}>
                  {vehicle.year} {vehicle.make} {vehicle.model}
                </Typography>
                <Stack direction="row" spacing={1} mt={1} flexWrap="wrap">
                  {vehicle.dailyRate && <Chip label={`$${vehicle.dailyRate}/day`} size="small" color="primary"/>}
                  {vehicle.weeklyRate && <Chip label={`$${vehicle.weeklyRate}/wk`} size="small" variant="outlined"/>}
                  {vehicle.monthlyRate && <Chip label={`$${vehicle.monthlyRate}/mo`} size="small" variant="outlined"/>}
                  {vehicle.rideshareEligible && <Chip icon={<LocalTaxiIcon sx={{fontSize:"0.9rem !important"}}/>} label="Rideshare OK" size="small" color="success"/>}
                </Stack>
                {vehicle.location && (
                  <Typography variant="body2" color="text.secondary" mt={1}>
                    📍 {vehicle.location}
                  </Typography>
                )}
                {vehicle.mileageType !== "UNLIMITED" && vehicle.milesPerDay && (
                  <Typography variant="body2" color="text.secondary" mt={0.5}>
                    <SpeedIcon sx={{fontSize:14, mr:0.5, verticalAlign:"middle"}}/>
                    {vehicle.milesPerDay} mi/day · ${vehicle.extraMileRate}/extra mi
                  </Typography>
                )}

                {/* Price summary — shows after estimate */}
                {estimate && (
                  <>
                    <Divider sx={{ my: 1.5 }}/>
                    <Typography variant="subtitle2" fontWeight={700} mb={1}>Price Summary</Typography>
                    <Stack spacing={0.5}>
                      <Stack direction="row" justifyContent="space-between">
                        <Typography variant="body2" color="text.secondary">Duration</Typography>
                        <Typography variant="body2" fontWeight={600}>{estimate.days} day{estimate.days>1?"s":""} · {rentalType}</Typography>
                      </Stack>
                      <Stack direction="row" justifyContent="space-between">
                        <Typography variant="body2" color="text.secondary">Base price</Typography>
                        <Typography variant="body2">${estimate.basePrice.toFixed(2)}</Typography>
                      </Stack>
                      <Stack direction="row" justifyContent="space-between">
                        <Typography variant="body2" color="text.secondary">Tax (8.25%)</Typography>
                        <Typography variant="body2">${estimate.taxAmount.toFixed(2)}</Typography>
                      </Stack>
                      <Divider/>
                      <Stack direction="row" justifyContent="space-between">
                        <Typography fontWeight={700}>Total</Typography>
                        <Typography fontWeight={800} color="primary.main">${estimate.grandTotal.toFixed(2)}</Typography>
                      </Stack>
                      <Box sx={{ p: 1.5, backgroundColor: "primary.50", borderRadius: 1.5, mt: 0.5 }}>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" fontWeight={600}>Deposit due now</Typography>
                          <Typography variant="body2" fontWeight={800} color="primary.main">${depositAmount.toFixed(2)}</Typography>
                        </Stack>
                        <Typography variant="caption" color="text.secondary">Refundable security deposit</Typography>
                      </Box>
                    </Stack>
                  </>
                )}
              </CardContent>
            </Card>
          </Box>

          {/* ── Right: Booking form ── */}
          <Box flex={1}>
            <Typography variant="h5" fontWeight={700} mb={3}>Book This Vehicle</Typography>

            {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

            <Stack spacing={2.5}>

              {/* Rental type */}
              <Box>
                <Typography variant="subtitle2" fontWeight={600} mb={1}>Rental Type</Typography>
                <ToggleButtonGroup value={rentalType} exclusive fullWidth size="small"
                  onChange={(_, v) => { if (v) setRentalType(v); }}>
                  <ToggleButton value="DAILY" sx={{ textTransform: "none" }}>
                    Daily {vehicle.dailyRate ? `· $${vehicle.dailyRate}/day` : ""}
                  </ToggleButton>
                  {vehicle.weeklyRate && (
                    <ToggleButton value="WEEKLY" sx={{ textTransform: "none" }}>
                      Weekly · ${vehicle.weeklyRate}/wk
                    </ToggleButton>
                  )}
                  {vehicle.monthlyRate && (
                    <ToggleButton value="MONTHLY" sx={{ textTransform: "none" }}>
                      Monthly · ${vehicle.monthlyRate}/mo
                    </ToggleButton>
                  )}
                </ToggleButtonGroup>
              </Box>

              {/* Dates */}
              <Box>
                <Typography variant="subtitle2" fontWeight={600} mb={1}>Select Dates</Typography>
                <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
                  <DatePicker label="Start date" value={start}
                    onChange={v => { setStart(v); setEnd(null); }}
                    minDate={dayjs().add(minLeadHours || 2, "hour")}
                    shouldDisableDate={isStartDisabled}
                    slotProps={{ textField: { fullWidth: true } }}
                  />
                  <DatePicker label="End date" value={end}
                    onChange={v => setEnd(v)}
                    minDate={start?.add(1,"day") ?? dayjs().add(1,"day")}
                    shouldDisableDate={isEndDisabled}
                    slotProps={{ textField: { fullWidth: true } }}
                  />
                </Stack>
                {bookedRanges.length > 0 && (
                  <Typography variant="caption" color="text.secondary" mt={0.5} display="block">
                    Grayed dates are unavailable
                  </Typography>
                )}
              </Box>

              {/* Pickup & dropoff time */}
              {allowedTimes.length > 0 && (
                <Box>
                  <Typography variant="subtitle2" fontWeight={600} mb={1}>Pickup & Dropoff Times</Typography>
                  <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
                    <TextField select fullWidth label="Pickup time" value={pickupTime}
                      onChange={e => setPickupTime(e.target.value)}
                      SelectProps={{ native: true }}>
                      {allowedTimes.map(t => <option key={t} value={t}>{fmtTime(t)}</option>)}
                    </TextField>
                    <TextField select fullWidth label="Dropoff time" value={dropoffTime}
                      onChange={e => setDropoffTime(e.target.value)}
                      SelectProps={{ native: true }}>
                      {allowedTimes.map(t => <option key={t} value={t}>{fmtTime(t)}</option>)}
                    </TextField>
                  </Stack>
                  {minLeadHours > 0 && (
                    <Typography variant="caption" color="text.secondary" mt={0.5} display="block">
                      ⏰ Must book at least {minLeadHours}hr before pickup
                    </Typography>
                  )}
                </Box>
              )}

              {/* Mileage */}
              {vehicle.mileageType !== "UNLIMITED" && !rideshare && (
                <Box>
                  <Typography variant="subtitle2" fontWeight={600} mb={1}>Mileage Option</Typography>
                  <ToggleButtonGroup value={mileageOption} exclusive fullWidth size="small"
                    onChange={(_, v) => { if (v) setMileageOption(v); }}>
                    <ToggleButton value="UNLIMITED" sx={{ textTransform: "none" }}>
                      <SpeedIcon sx={{ fontSize: 16, mr: 0.5 }}/> Unlimited Miles
                    </ToggleButton>
                    <ToggleButton value="LIMITED" sx={{ textTransform: "none" }}>
                      {vehicle.milesPerDay} mi/day · ${vehicle.extraMileRate}/extra mi
                    </ToggleButton>
                  </ToggleButtonGroup>
                </Box>
              )}

              {/* Rideshare */}
              {vehicle.rideshareEligible && (
                <Paper variant="outlined" sx={{ p: 1.5, borderRadius: 2 }}>
                  <FormControlLabel
                    control={<Switch checked={rideshare} onChange={e => setRideshare(e.target.checked)} color="primary"/>}
                    label={
                      <Stack direction="row" alignItems="center" spacing={1}>
                        <LocalTaxiIcon sx={{ color: "primary.main" }}/>
                        <Box>
                          <Typography variant="body2" fontWeight={600}>Rideshare Use (Uber/Lyft/DoorDash)</Typography>
                          <Typography variant="caption" color="text.secondary">Includes unlimited miles</Typography>
                        </Box>
                      </Stack>
                    }
                  />
                </Paper>
              )}

              {/* Pickup Location */}
              <Paper variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
                <Typography variant="subtitle2" fontWeight={700} mb={1.5}>📍 Pickup Location</Typography>
                <TextField select fullWidth size="small" value={pickupLocation}
                  onChange={e => setPickupLocation(e.target.value)}
                  SelectProps={{ native: true }}>
                  <option value="Prosper, TX (Home Location)">Prosper, TX (Home Location)</option>
                  <option value="DFW Airport">DFW Airport</option>
                  <option value="Dallas Love Field (DAL)">Dallas Love Field (DAL)</option>
                  <option value="Downtown Dallas">Downtown Dallas</option>
                  <option value="Frisco, TX">Frisco, TX</option>
                  <option value="McKinney, TX">McKinney, TX</option>
                  <option value="Plano, TX">Plano, TX</option>
                  <option value="Allen, TX">Allen, TX</option>
                  <option value="The Colony, TX">The Colony, TX</option>
                </TextField>
                {pickupLocation === "Prosper, TX (Home Location)" ? (
                  <Alert severity="success" icon={false} sx={{ mt: 1.5, py: 0.5, borderRadius: 1.5, fontSize: "0.82rem" }}>
                    ✅ <strong>No extra charge</strong> — free pickup & dropoff at our Prosper, TX location.
                  </Alert>
                ) : (
                  <Alert severity="info" icon={false} sx={{ mt: 1.5, py: 0.5, borderRadius: 1.5, fontSize: "0.82rem" }}>
                    🚗 <strong>Delivery available</strong> — our team will deliver to your selected location.
                    {vehicle?.deliveryFee
                      ? <> Delivery fee: <strong>${vehicle.deliveryFee.toFixed(2)}</strong>.</>
                      : <> Fee will be confirmed at <strong>+1 (469) 215-5413</strong> after booking.</>
                    }
                  </Alert>
                )}
              </Paper>

              {/* Special requests */}
              <TextField multiline rows={2} fullWidth label="Special requests (optional)"
                value={specialReqs} onChange={e => setSpecialReqs(e.target.value)}
                placeholder="Any special requirements, notes for pickup, etc."/>

              {/* Promo code */}
              <Stack direction="row" spacing={1}>
                <TextField size="small" fullWidth label="Promo code (optional)"
                  value={promoCode} onChange={e => setPromoCode(e.target.value.toUpperCase())}/>
                <Button variant="outlined" sx={{ textTransform: "none", whiteSpace: "nowrap" }}
                  onClick={async () => {
                    if (!promoCode || !estimate) return;
                    try {
                      const r = await api.post("/api/promo-codes/validate", { code: promoCode, grandTotal: estimate.grandTotal });
                      setPromoResult(r.data);
                    } catch { setPromoResult(null); }
                  }}>
                  Apply
                </Button>
              </Stack>
              {promoResult && <Alert severity="success" sx={{ py: 0.5 }}>Promo applied: {promoResult.description}</Alert>}



              {/* Book button */}
              <Button fullWidth variant="contained" size="large" onClick={handleBook}
                disabled={loading || !start || !end}
                sx={{ py: 1.5, fontWeight: 700, borderRadius: 2, fontSize: "1rem" }}>
                {loading ? <CircularProgress size={24} color="inherit"/> :
                  estimate ? `Continue · Total $${estimate.grandTotal.toFixed(2)}` : "Select dates to book"}
              </Button>

              <Typography variant="caption" color="text.secondary" textAlign="center">
                🔒 Secure booking · Refundable deposit · No hidden fees
              </Typography>

            </Stack>
          </Box>
        </Stack>
      </Box>
    </LocalizationProvider>
  );
};

export default BookingPage;
