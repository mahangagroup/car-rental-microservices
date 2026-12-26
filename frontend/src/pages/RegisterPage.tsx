import React, { useState } from "react";
import {
  Box, Button, TextField, Typography, Paper, Stack, Divider,
  Alert, Chip, CircularProgress, FormControlLabel, Checkbox,
  InputAdornment, IconButton
} from "@mui/material";
import Visibility from "@mui/icons-material/Visibility";
import VisibilityOff from "@mui/icons-material/VisibilityOff";
import { useAuth } from "../auth/AuthContext";
import { Link as RouterLink, useNavigate, useLocation } from "react-router-dom";
import api from "../api/client";

type RiskResult = {
  riskScore: number;
  riskBucket: string;
  depositAmount: number;
  bookingRestricted: boolean;
  notes: string;
};

const riskColor = (bucket: string): "success" | "warning" | "error" => {
  if (bucket === "LOW") return "success";
  if (bucket === "MEDIUM" || bucket === "HIGH") return "warning";
  return "error";
};

// Calculate age from date of birth string
const calcAge = (dob: string): number => {
  const birth = new Date(dob);
  const today = new Date();
  let age = today.getFullYear() - birth.getFullYear();
  const m = today.getMonth() - birth.getMonth();
  if (m < 0 || (m === 0 && today.getDate() < birth.getDate())) age--;
  return age;
};

// Max date: must be at least 18 years old
const maxDob = (): string => {
  const d = new Date();
  d.setFullYear(d.getFullYear() - 18);
  return d.toISOString().split("T")[0];
};

// Min date: no older than 100 years
const minDob = (): string => {
  const d = new Date();
  d.setFullYear(d.getFullYear() - 100);
  return d.toISOString().split("T")[0];
};

const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const isHostRef = new URLSearchParams(location.search).get("ref") === "host";
  const redirectTo = new URLSearchParams(location.search).get("redirect") || "";
  const { setTokens } = useAuth();
  const [showPw, setShowPw] = useState(false);
  const fmtPhone = (v: string) => {
    const d = v.replace(/\D/g, "").replace(/^1(?=\d{10})/, "").slice(0, 10);
    if (d.length <= 3) return d;
    if (d.length <= 6) return `(${d.slice(0, 3)}) ${d.slice(3)}`;
    return `(${d.slice(0, 3)}) ${d.slice(3, 6)}-${d.slice(6)}`;
  };

  // Basic fields
  const [email, setEmail]       = useState("");
  const [password, setPassword] = useState("");
  const [name, setName]         = useState("");
  const [phone, setPhone]       = useState("");
  const [smsConsent, setSmsConsent] = useState(false);
  const [dob, setDob]           = useState("");
  const [licenseNumber, setLicenseNumber] = useState("");
  const [licenseState, setLicenseState]   = useState("TX");

  // Privacy consent
  const [privacyConsent, setPrivacyConsent] = useState(false);

  const [loading, setLoading]       = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [riskResult, setRiskResult] = useState<RiskResult | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    if (!isHostRef && !dob) {
      setError("Date of birth is required.");
      return;
    }
    if (!isHostRef && !licenseNumber.trim()) {
      setError("Driver's license number is required.");
      return;
    }
    if (!isHostRef && !licenseState.trim()) {
      setError("License issuing state is required.");
      return;
    }
    if (!isHostRef && !privacyConsent) {
      setError("You must consent to the background check and privacy policy to register.");
      return;
    }

    const age = isHostRef ? 18 : calcAge(dob);
    if (!isHostRef && age < 18) {
      setError("You must be at least 18 years old to register.");
      return;
    }

    setError(null);
    setRiskResult(null);
    setLoading(true);

    try {
      const res = await api.post("/api/auth/register", {
        email,
        password,
        name,
        phone,
        smsConsent,
        dateOfBirth:        dob,
        age,
        licenseNumber,
        driverLicenseState: licenseState,
        hasDrivingRecord:   true,
        hasDUI:             false,
        hasMinorOffenses:   false,
        hasCriminalHistory: false,
        privacyConsent:     true,
      });

      // Sign the new user straight in so they never hit a second login screen
      if (isHostRef || !res.data?.bookingRestricted) {
        try {
          const lr = await api.post("/api/auth/login", { email, password });
          try { localStorage.setItem("mcr_prefill", JSON.stringify({ name, email, phone })); } catch { /* ignore */ }
          setTokens(lr.data.accessToken, lr.data.refreshToken);
          navigate(isHostRef ? "/become-a-host" : (redirectTo || "/dashboard"));
          return;
        } catch { /* fall back to the normal result screen */ }
      }
      setRiskResult(res.data);
      setTimeout(() => navigate(isHostRef ? "/become-a-host" : "/login"), 5000);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Registration failed. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  // ── Risk result screen ──
  if (riskResult) {
    if (isHostRef) {
      return (
        <Paper sx={{ p: 4, maxWidth: 480, mx: "auto", mt: 8, borderRadius: 3, textAlign: "center" }}>
          <Typography fontSize="2.5rem">🎉</Typography>
          <Typography variant="h5" fontWeight={700} mb={1}>Account Created!</Typography>
          <Typography color="text.secondary" mb={3}>
            Your MCR account is ready. Now let's set up your host profile and submit your vehicle.
          </Typography>
          <Typography variant="body2" color="text.secondary" mb={2}>
            A verification email has been sent to your inbox. You can complete your host application now.
          </Typography>
          <Button fullWidth variant="contained" onClick={() => navigate("/become-a-host")}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, mb: 1 }}>
            Continue to Host Application →
          </Button>
          <Button fullWidth variant="outlined" onClick={() => navigate("/login")}
            sx={{ textTransform: "none", borderRadius: 2 }}>
            Go to Login
          </Button>
        </Paper>
      );
    }
    return (
      <Paper sx={{ p: 4, maxWidth: 480, mx: "auto", mt: 8, borderRadius: 3 }}>
        <Typography variant="h5" fontWeight={700} mb={2}>Registration Complete</Typography>
        <Stack spacing={2}>
          <Alert severity={riskResult.bookingRestricted ? "error" : riskColor(riskResult.riskBucket)}>
            {riskResult.notes}
          </Alert>

          <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2 }}>
            <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1}>
              <Typography variant="body2" color="text.secondary">Risk Level</Typography>
              <Chip
                label={riskResult.riskBucket}
                color={riskColor(riskResult.riskBucket)}
                size="small"
                sx={{ fontWeight: 700 }}
              />
            </Stack>
            <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1}>
              <Typography variant="body2" color="text.secondary">Risk Score</Typography>
              <Typography variant="body2" fontWeight={600}>{riskResult.riskScore} / 6</Typography>
            </Stack>
            {!riskResult.bookingRestricted && (
              <Stack direction="row" justifyContent="space-between" alignItems="center">
                <Typography variant="body2" color="text.secondary">Required Deposit</Typography>
                <Typography variant="body2" fontWeight={700} color="primary.main">
                  ${riskResult.depositAmount.toFixed(2)}
                </Typography>
              </Stack>
            )}
            {riskResult.bookingRestricted && (
              <Alert severity="error" sx={{ mt: 1 }}>
                Your account has been flagged for admin review. You will be notified once approved.
              </Alert>
            )}
          </Box>

          <Typography variant="body2" color="text.secondary" textAlign="center">
            A verification email has been sent. Redirecting to login in 5 seconds...
          </Typography>
          <Button variant="outlined" onClick={() => navigate("/login")} sx={{ textTransform: "none" }}>
            Go to Login
          </Button>
        </Stack>
      </Paper>
    );
  }

  // ── Registration form ──
  return (
    <Paper sx={{ p: 4, maxWidth: 480, mx: "auto", mt: 4, borderRadius: 3 }}>
      <Typography variant="h5" fontWeight={700} mb={0.5}>
        {isHostRef ? "Create Your Host Account" : "Create Account"}
      </Typography>
      <Typography variant="body2" color="text.secondary" mb={3}>
        {isHostRef
          ? "Set up your account to start listing your vehicle on MCR and earning income."
          : "Join MCR Car Rental — premium vehicles for every journey."}
      </Typography>

      <Box component="form" onSubmit={handleSubmit}>
        <Stack spacing={2}>

          {/* Account details */}
          <Typography variant="subtitle2" color="text.secondary">Account Details</Typography>
          <TextField
            label="Full Name"
            autoComplete="name"
            value={name}
            onChange={e => setName(e.target.value)}
            fullWidth
          />
          <TextField
            label="Email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={e => setEmail(e.target.value)}
            fullWidth
            required
          />
          <TextField
            label="Password"
            type={showPw ? "text" : "password"}
            autoComplete="new-password"
            value={password}
            onChange={e => setPassword(e.target.value)}
            fullWidth
            required
            InputProps={{
              endAdornment: (
                <InputAdornment position="end">
                  <IconButton aria-label="Show password" edge="end" onClick={() => setShowPw(v => !v)}>
                    {showPw ? <VisibilityOff /> : <Visibility />}
                  </IconButton>
                </InputAdornment>
              ),
            }}
          />
          <TextField
            label="Phone"
            type="tel"
            autoComplete="tel"
            inputProps={{ inputMode: "tel" }}
            placeholder="(555) 123-4567"
            value={phone}
            onChange={e => setPhone(fmtPhone(e.target.value))}
            fullWidth
          />

          {!isHostRef && <>
          <Divider />

          {/* Driver info */}
          <Typography variant="subtitle2" color="text.secondary">Driver Information</Typography>
          <TextField
            label="Date of Birth"
            type="date"
            value={dob}
            onChange={e => setDob(e.target.value)}
            fullWidth
            required
            inputProps={{ max: maxDob(), min: minDob() }}
            InputLabelProps={{ shrink: true }}
            helperText="Must be at least 18 years old"
          />
          <TextField
            label="Driver's License Number"
            value={licenseNumber}
            onChange={e => setLicenseNumber(e.target.value)}
            fullWidth
            required
            helperText="Required for background check"
          />
          <TextField
            select
            label="License Issuing State *"
            value={licenseState}
            onChange={e => setLicenseState(e.target.value)}
            fullWidth
            required
            error={!licenseState}
            helperText={!licenseState ? "License issuing state is required" : "State that issued your driver's license"}
            SelectProps={{ native: true }}
          >
            {["AL","AK","AZ","AR","CA","CO","CT","DE","FL","GA","HI","ID","IL","IN","IA",
              "KS","KY","LA","ME","MD","MA","MI","MN","MS","MO","MT","NE","NV","NH","NJ",
              "NM","NY","NC","ND","OH","OK","OR","PA","RI","SC","SD","TN","TX","UT","VT",
              "VA","WA","WV","WI","WY","DC"].map(s => (
              <option key={s} value={s}>{s}</option>
            ))}
          </TextField>

          <Divider />

          {/* Privacy consent */}
          <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, border: "1px solid", borderColor: "divider" }}>
            <Typography variant="subtitle2" fontWeight={600} mb={1}>
              Background Check & Privacy Consent
            </Typography>
            <Typography variant="caption" color="text.secondary" display="block" mb={1.5} sx={{ lineHeight: 1.6 }}>
              To determine your rental eligibility and security deposit, MCR Car Rental will
              conduct a background check that may include a review of your <strong>driving history</strong>,
              <strong> criminal records</strong>, and other relevant public records. This check is conducted
              by an authorized third-party screening service in accordance with the Fair Credit
              Reporting Act (FCRA).
            </Typography>
            <FormControlLabel
              control={
                <Checkbox
                  checked={privacyConsent}
                  onChange={e => setPrivacyConsent(e.target.checked)}
                  color="primary"
                />
              }
              label={
                <Typography variant="body2">
                  I authorize MCR Car Rental to conduct a background check on my behalf and
                  I have read and agree to the{" "}
                  <RouterLink to="/privacy-policy" target="_blank" style={{ color: "#1976d2" }}>
                    Privacy Policy
                  </RouterLink>{" "}
                  and{" "}
                  <RouterLink to="/terms" target="_blank" style={{ color: "#1976d2" }}>
                    Terms & Conditions
                  </RouterLink>.
                </Typography>
              }
            />
          </Box>

          {/* SMS Consent — Twilio compliant */}
          <Box sx={{ p: 2, backgroundColor: "#f0f7ff", borderRadius: 2,
            border: "1px solid", borderColor: "#bbdefb" }}>
            <Typography variant="body2" fontWeight={700} mb={1}>
              📱 MCR Car Rental — SMS Notifications (Optional)
            </Typography>
            <FormControlLabel
              control={
                <Checkbox
                  checked={smsConsent}
                  onChange={e => setSmsConsent(e.target.checked)}
                  color="primary"
                />
              }
              label={
                <Typography variant="body2">
                  I agree to receive SMS text messages from MCR Car Rental for booking
                  confirmations, trip reminders, and account notifications.
                </Typography>
              }
            />
            <Box sx={{ mt: 1.5, pl: 4 }}>
              <Typography variant="caption" color="text.secondary" display="block">
                Message frequency varies. Msg &amp; Data rates may apply.
              </Typography>
              <Typography variant="caption" color="text.secondary" display="block">
                Reply <strong>STOP</strong> to cancel. Reply <strong>HELP</strong> for help.
              </Typography>
              <Typography variant="caption" color="text.secondary" display="block">
                For support: <a href="mailto:support@drivemcr.com" style={{ color: "#1976d2" }}>support@drivemcr.com</a>
              </Typography>
              <Typography variant="caption" color="text.secondary" display="block" mt={0.5}>
                By opting in, you agree to our{" "}
                <RouterLink to="/privacy-policy" target="_blank" style={{ color: "#1976d2" }}>Privacy Policy</RouterLink>
                {" "}and{" "}
                <RouterLink to="/terms" target="_blank" style={{ color: "#1976d2" }}>Terms &amp; Conditions</RouterLink>.
              </Typography>
            </Box>
          </Box>
          </>}

          {error && <Alert severity="error">{error}</Alert>}

          <Button
            type="submit"
            variant="contained"
            size="large"
            disabled={loading || (!isHostRef && !privacyConsent)}
            sx={{ fontWeight: 600, textTransform: "none", borderRadius: 2 }}
          >
            {loading ? <CircularProgress size={24} color="inherit" /> : "Create Account"}
          </Button>

          <Button
            variant="text"
            onClick={() => navigate("/login")}
            sx={{ textTransform: "none" }}
          >
            Already have an account? Sign in
          </Button>

        </Stack>
      </Box>
    </Paper>
  );
};

export default RegisterPage;