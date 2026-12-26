import React, { useState } from "react";
import {
  Box, Typography, TextField, Button, Stack, Alert, Paper,
  Divider, Chip, Stepper, Step, StepLabel, Select, MenuItem,
  FormControl, InputLabel, FormHelperText, LinearProgress
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import WarningIcon     from "@mui/icons-material/Warning";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useNavigate } from "react-router-dom";

const CURRENT_YEAR = new Date().getFullYear();
const MIN_YEAR     = CURRENT_YEAR - 12; // no older than 12 years

const TITLE_TYPES  = ["Clean", "Rebuilt", "Salvage", "Lemon Law Buyback", "Other"];
const VEHICLE_CATS = ["Sedan", "SUV", "Truck", "Van/Minivan", "Luxury", "Electric", "Hybrid", "Convertible"];

const steps = ["Business Info", "Vehicle Details", "Insurance & Docs", "Review & Submit"];

const HostApplyPage: React.FC = () => {
  const { userId, email: authEmail } = useAuth() as any;
  const navigate   = useNavigate();
  const [step, setStep] = useState(0);
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);
  const [error, setError]     = useState<string|null>(null);

  // Step 1 — Business
  let pf: any = {};
  try { pf = JSON.parse(localStorage.getItem("mcr_prefill") || "{}"); } catch { /* ignore */ }
  const [biz, setBiz] = useState({
    businessName: pf.name || "", contactName: pf.name || "",
    email: pf.email || authEmail || "", phone: pf.phone || "",
    address: "", city: "", state: "",
  });

  // Step 2 — Vehicle
  const [veh, setVeh] = useState({
    vin: "", make: "", model: "", year: "", mileage: "",
    titleType: "Clean", category: "Sedan", color: "",
  });

  // Step 3 — Insurance/Docs
  const [ins, setIns] = useState({
    insuranceCompany: "", policyNumber: "", coverageType: "",
    hasCommercialInsurance: "", ownershipType: "Owned",
  });

  const setB = (k: string, v: string) => setBiz(f => ({ ...f, [k]: v }));
  const setV = (k: string, v: string) => setVeh(f => ({ ...f, [k]: v }));
  const setI = (k: string, v: string) => setIns(f => ({ ...f, [k]: v }));

  // Vehicle eligibility checks
  const yearNum      = parseInt(veh.year);
  const mileageNum   = parseInt(veh.mileage);
  const yearOk       = veh.year ? yearNum >= MIN_YEAR : null;
  const titleOk      = veh.titleType === "Clean";
  const mileageOk    = veh.mileage ? mileageNum <= 130000 : null;
  const eligibility  = veh.year && veh.titleType && veh.mileage
    ? (yearOk && titleOk && mileageOk ? "ELIGIBLE" : "INELIGIBLE") : null;

  const validateStep = () => {
    if (step === 0) {
      if (!biz.businessName || !biz.contactName || !biz.email || !biz.phone || !biz.city || !biz.state)
        return "Please fill in all required business fields.";
    }
    if (step === 1) {
      if (!veh.vin || !veh.make || !veh.model || !veh.year || !veh.mileage || !veh.category)
        return "Please fill in all required vehicle fields.";
      if (!yearOk) return `Vehicle must be ${MIN_YEAR} or newer. Vehicles older than 12 years are not eligible.`;
      if (!titleOk) return "Only vehicles with a Clean title are eligible. Salvage and rebuilt titles are not accepted.";
      if (!mileageOk) return "Vehicle must have fewer than 130,000 miles to be eligible.";
    }
    if (step === 2) {
      if (!ins.insuranceCompany || !ins.policyNumber || !ins.coverageType)
        return "Please provide your insurance information.";
      if (ins.hasCommercialInsurance !== "yes")
        return "You must have commercial or rideshare-compatible auto insurance to list your vehicle.";
    }
    return null;
  };

  const next = () => {
    const err = validateStep();
    if (err) { setError(err); return; }
    setError(null);
    setStep(s => s + 1);
  };

  const handleSubmit = async () => {
    if (!userId) { navigate("/register?ref=host"); return; }
    setLoading(true); setError(null);
    try {
      let src: string | undefined;
      try { src = localStorage.getItem("mcr_src") || undefined; } catch { /* ignore */ }
      await api.post("/api/auth/hosts/apply", { ...biz, vehicle: veh, insurance: ins, src });
      try { localStorage.removeItem("mcr_prefill"); } catch { /* ignore */ }
      setSuccess(true);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to submit application.");
    } finally { setLoading(false); }
  };

  if (success) return (
    <Box maxWidth={600} mx="auto" px={2} py={8} textAlign="center">
      <Typography fontSize="3rem">🎉</Typography>
      <Typography variant="h5" fontWeight={700} mb={1}>Application Received!</Typography>
      <Typography color="text.secondary" mb={3}>
        We'll review your application and vehicle details within 24–48 hours.
        We'll contact you at <strong>{biz.email}</strong>.
      </Typography>
      <Chip label="Background check will be conducted" color="warning" sx={{ mb: 2 }}/>
      <br/>
      <Button variant="contained" onClick={() => navigate("/dashboard")}
        sx={{ textTransform: "none", borderRadius: 2, mt: 2 }}>
        Go to Dashboard
      </Button>
    </Box>
  );

  return (
    <Box maxWidth={720} mx="auto" px={2} py={4}>
      <Typography variant="h4" fontWeight={800} mb={0.5}>Become an MCR Host</Typography>
      <Typography color="text.secondary" mb={3}>
        List your vehicle and earn passive income. We handle bookings, payments, and customer service.
      </Typography>

      <Stack direction="row" spacing={1} mb={3} flexWrap="wrap" useFlexGap>
        {["Keep 85% of revenue", "Background-checked renters", "Secure weekly payouts",
          "MCR handles support", "Clean title required", "2013+ vehicles only"].map(b => (
          <Chip key={b} label={b} size="small" variant="outlined"
            color={b.includes("required") || b.includes("only") ? "warning" : "success"}
            sx={{ fontWeight: 600 }}/>
        ))}
      </Stack>

      <Stepper activeStep={step} sx={{ mb: 3 }}>
        {steps.map(s => <Step key={s}><StepLabel>{s}</StepLabel></Step>)}
      </Stepper>

      {error && <Alert severity="error" onClose={() => setError(null)} sx={{ mb: 2 }}>{error}</Alert>}

      {/* Step 0 — Business Info */}
      {step === 0 && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
          <Typography variant="subtitle1" fontWeight={700} mb={2}>Business Information</Typography>
          <Stack spacing={2}>
            <TextField fullWidth required label="Business Name (or Your Full Name)"
              value={biz.businessName} onChange={e => setB("businessName", e.target.value)}
              placeholder="e.g. Andrews Car Rentals"/>
            <TextField fullWidth required label="Your Full Name"
              value={biz.contactName} onChange={e => setB("contactName", e.target.value)}/>
            <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
              <TextField fullWidth required label="Email" type="email"
                value={biz.email} onChange={e => setB("email", e.target.value)}/>
              <TextField fullWidth required label="Phone"
                value={biz.phone} onChange={e => setB("phone", e.target.value)}/>
            </Stack>
            <TextField fullWidth label="Street Address"
              value={biz.address} onChange={e => setB("address", e.target.value)}/>
            <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
              <TextField fullWidth required label="City"
                value={biz.city} onChange={e => setB("city", e.target.value)}/>
              <TextField required label="State" inputProps={{ maxLength: 2 }}
                value={biz.state} onChange={e => setB("state", e.target.value.toUpperCase())}
                sx={{ width: 100 }} placeholder="TX"/>
            </Stack>
          </Stack>
        </Paper>
      )}

      {/* Step 1 — Vehicle Details */}
      {step === 1 && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
          <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Vehicle Details</Typography>
          <Typography variant="caption" color="text.secondary" display="block" mb={2}>
            Only vehicles {MIN_YEAR} or newer with a clean title and under 130,000 miles are eligible.
          </Typography>

          {/* Eligibility indicator */}
          {eligibility && (
            <Alert severity={eligibility === "ELIGIBLE" ? "success" : "error"} sx={{ mb: 2 }}
              icon={eligibility === "ELIGIBLE" ? <CheckCircleIcon/> : <WarningIcon/>}>
              {eligibility === "ELIGIBLE"
                ? "✅ Your vehicle appears eligible for the MCR platform."
                : "❌ Your vehicle does not meet MCR eligibility requirements."}
            </Alert>
          )}

          <Stack spacing={2}>
            <TextField fullWidth required label="VIN (Vehicle Identification Number)"
              value={veh.vin} onChange={e => setV("vin", e.target.value.toUpperCase())}
              inputProps={{ maxLength: 17 }}
              helperText="17-character VIN found on dashboard or door jamb"/>
            <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
              <TextField fullWidth required label="Make" placeholder="e.g. Toyota"
                value={veh.make} onChange={e => setV("make", e.target.value)}/>
              <TextField fullWidth required label="Model" placeholder="e.g. Camry"
                value={veh.model} onChange={e => setV("model", e.target.value)}/>
            </Stack>
            <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
              <TextField required label="Year" type="number"
                value={veh.year} onChange={e => setV("year", e.target.value)}
                inputProps={{ min: MIN_YEAR, max: CURRENT_YEAR + 1 }}
                error={veh.year ? !yearOk : false}
                helperText={veh.year && !yearOk ? `Must be ${MIN_YEAR} or newer` : `${MIN_YEAR}–${CURRENT_YEAR + 1}`}
                sx={{ width: 120 }}/>
              <TextField required label="Mileage" type="number"
                value={veh.mileage} onChange={e => setV("mileage", e.target.value)}
                error={veh.mileage ? !mileageOk : false}
                helperText={veh.mileage && !mileageOk ? "Must be under 130,000 miles" : "Current odometer reading"}
                sx={{ width: 180 }}/>
              <TextField fullWidth label="Color"
                value={veh.color} onChange={e => setV("color", e.target.value)}/>
            </Stack>
            <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
              <FormControl fullWidth required error={veh.titleType !== "Clean"}>
                <InputLabel>Title Type</InputLabel>
                <Select value={veh.titleType} label="Title Type"
                  onChange={e => setV("titleType", e.target.value)}>
                  {TITLE_TYPES.map(t => <MenuItem key={t} value={t}>{t}</MenuItem>)}
                </Select>
                {veh.titleType !== "Clean" && (
                  <FormHelperText error>Only Clean titles accepted — Salvage/Rebuilt not eligible</FormHelperText>
                )}
              </FormControl>
              <FormControl fullWidth required>
                <InputLabel>Vehicle Category</InputLabel>
                <Select value={veh.category} label="Vehicle Category"
                  onChange={e => setV("category", e.target.value)}>
                  {VEHICLE_CATS.map(c => <MenuItem key={c} value={c}>{c}</MenuItem>)}
                </Select>
              </FormControl>
            </Stack>
          </Stack>
        </Paper>
      )}

      {/* Step 2 — Insurance & Ownership */}
      {step === 2 && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
          <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Insurance & Ownership</Typography>
          <Typography variant="caption" color="text.secondary" display="block" mb={2}>
            You must have commercial or rideshare-compatible auto insurance to list your vehicle.
          </Typography>
          <Stack spacing={2}>
            <FormControl fullWidth required>
              <InputLabel>Do you have commercial or rideshare insurance?</InputLabel>
              <Select value={ins.hasCommercialInsurance}
                label="Do you have commercial or rideshare insurance?"
                onChange={e => setI("hasCommercialInsurance", e.target.value)}>
                <MenuItem value="yes">Yes — I have commercial/rideshare-compatible insurance</MenuItem>
                <MenuItem value="no">No — I only have personal auto insurance</MenuItem>
                <MenuItem value="unsure">I'm not sure</MenuItem>
              </Select>
              {ins.hasCommercialInsurance === "no" && (
                <FormHelperText error>Personal auto insurance is not sufficient. You must obtain commercial coverage before listing.</FormHelperText>
              )}
              {ins.hasCommercialInsurance === "unsure" && (
                <FormHelperText>Contact your insurer to confirm. Most personal policies exclude rental/commercial use.</FormHelperText>
              )}
            </FormControl>
            <TextField fullWidth required label="Insurance Company"
              value={ins.insuranceCompany} onChange={e => setI("insuranceCompany", e.target.value)}
              placeholder="e.g. Progressive, State Farm"/>
            <TextField fullWidth required label="Policy Number"
              value={ins.policyNumber} onChange={e => setI("policyNumber", e.target.value)}/>
            <TextField fullWidth required label="Coverage Type"
              value={ins.coverageType} onChange={e => setI("coverageType", e.target.value)}
              placeholder="e.g. Commercial Auto, Rideshare Endorsement"/>
            <FormControl fullWidth required>
              <InputLabel>Vehicle Ownership</InputLabel>
              <Select value={ins.ownershipType} label="Vehicle Ownership"
                onChange={e => setI("ownershipType", e.target.value)}>
                <MenuItem value="Owned">Owned outright (no lien)</MenuItem>
                <MenuItem value="Financed">Financed — lender permission obtained</MenuItem>
                <MenuItem value="Leased">Leased — lessor permission obtained</MenuItem>
              </Select>
              {ins.ownershipType !== "Owned" && (
                <FormHelperText>You must obtain written permission from your lender/lessor before listing a financed or leased vehicle.</FormHelperText>
              )}
            </FormControl>
          </Stack>
        </Paper>
      )}

      {/* Step 3 — Review */}
      {step === 3 && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
          <Typography variant="subtitle1" fontWeight={700} mb={2}>Review Your Application</Typography>
          <Stack spacing={1.5}>
            <Box>
              <Typography variant="caption" color="text.secondary">BUSINESS</Typography>
              <Typography>{biz.businessName} · {biz.contactName}</Typography>
              <Typography variant="body2" color="text.secondary">{biz.email} · {biz.phone}</Typography>
              <Typography variant="body2" color="text.secondary">{biz.city}, {biz.state}</Typography>
            </Box>
            <Divider/>
            <Box>
              <Typography variant="caption" color="text.secondary">VEHICLE</Typography>
              <Typography>{veh.year} {veh.make} {veh.model} · {veh.color}</Typography>
              <Typography variant="body2" color="text.secondary">VIN: {veh.vin}</Typography>
              <Typography variant="body2" color="text.secondary">
                {parseInt(veh.mileage).toLocaleString()} miles · {veh.titleType} Title · {veh.category}
              </Typography>
              <Chip label="✅ Eligible" color="success" size="small" sx={{ mt: 0.5 }}/>
            </Box>
            <Divider/>
            <Box>
              <Typography variant="caption" color="text.secondary">INSURANCE</Typography>
              <Typography>{ins.insuranceCompany} · Policy #{ins.policyNumber}</Typography>
              <Typography variant="body2" color="text.secondary">{ins.coverageType} · {ins.ownershipType}</Typography>
            </Box>
            <Divider/>
            <Alert severity="info" sx={{ mt: 1 }}>
              By submitting, you authorize MCR Car Rental to conduct a background check
              including criminal history and driving record review. MCR takes a <strong>15% host services fee</strong> per booking.
            </Alert>
          </Stack>
        </Paper>
      )}

      {/* Navigation */}
      <Stack direction="row" justifyContent="space-between" mt={3}>
        {step > 0 ? (
          <Button variant="outlined" onClick={() => { setError(null); setStep(s => s - 1); }}
            sx={{ textTransform: "none", borderRadius: 2 }}>
            ← Back
          </Button>
        ) : <Box/>}
        {step < steps.length - 1 ? (
          <Button variant="contained" onClick={next}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, px: 4 }}>
            Continue →
          </Button>
        ) : (
          <Button variant="contained" color="success" disabled={loading}
            onClick={handleSubmit}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, px: 4 }}>
            {loading ? "Submitting..." : "Submit Application →"}
          </Button>
        )}
      </Stack>
    </Box>
  );
};

export default HostApplyPage;
