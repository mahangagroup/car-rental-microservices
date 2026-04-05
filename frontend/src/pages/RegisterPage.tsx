import React, { useState } from "react";
import {
  Box, Button, TextField, Typography, Paper, Stack, Divider,
  Alert, Chip, CircularProgress, FormControlLabel, Checkbox
} from "@mui/material";
import { Link as RouterLink, useNavigate } from "react-router-dom";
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

const RegisterPage: React.FC = () => {
  const navigate = useNavigate();

  // Basic fields
  const [email, setEmail]       = useState("");
  const [password, setPassword] = useState("");
  const [name, setName]         = useState("");
  const [phone, setPhone]       = useState("");
  const [age, setAge]           = useState<number | "">("");
  const [licenseNumber, setLicenseNumber] = useState("");

  // Privacy consent — replaces individual checkboxes
  const [privacyConsent, setPrivacyConsent] = useState(false);

  const [loading, setLoading]       = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [riskResult, setRiskResult] = useState<RiskResult | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!privacyConsent) {
      setError("You must consent to the background check and privacy policy to register.");
      return;
    }
    setError(null);
    setRiskResult(null);
    setLoading(true);

    try {
      // We send consent=true and let the backend run its own verification
      // Individual history flags are determined by the background check service
      const res = await api.post("/api/auth/register", {
        email,
        password,
        name,
        phone,
        age:              age || 0,
        licenseNumber,
        // Backend will determine actual risk factors via background check
        hasDrivingRecord:   true,
        hasDUI:             false,
        hasMinorOffenses:   false,
        hasCriminalHistory: false,
        privacyConsent:     true,
      });

      setRiskResult(res.data);
      setTimeout(() => navigate("/login"), 5000);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Registration failed. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  // ── Risk result screen ──
  if (riskResult) {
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
      <Typography variant="h5" fontWeight={700} mb={0.5}>Create Account</Typography>
      <Typography variant="body2" color="text.secondary" mb={3}>
        Join MCR Car Rental — premium vehicles for every journey.
      </Typography>

      <Box component="form" onSubmit={handleSubmit}>
        <Stack spacing={2}>
          {/* Account details */}
          <Typography variant="subtitle2" color="text.secondary">Account Details</Typography>
          <TextField
            label="Full Name"
            value={name}
            onChange={e => setName(e.target.value)}
            fullWidth
          />
          <TextField
            label="Email"
            type="email"
            value={email}
            onChange={e => setEmail(e.target.value)}
            fullWidth
            required
          />
          <TextField
            label="Password"
            type="password"
            value={password}
            onChange={e => setPassword(e.target.value)}
            fullWidth
            required
          />
          <TextField
            label="Phone"
            value={phone}
            onChange={e => setPhone(e.target.value)}
            fullWidth
          />

          <Divider />

          {/* Driver info */}
          <Typography variant="subtitle2" color="text.secondary">Driver Information</Typography>
          <Stack direction="row" spacing={2}>
            <TextField
              label="Age"
              type="number"
              value={age}
              onChange={e => setAge(e.target.value ? Number(e.target.value) : "")}
              fullWidth
            />
            <TextField
              label="Driver's License #"
              value={licenseNumber}
              onChange={e => setLicenseNumber(e.target.value)}
              fullWidth
            />
          </Stack>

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

          {error && <Alert severity="error">{error}</Alert>}

          <Button
            type="submit"
            variant="contained"
            size="large"
            disabled={loading || !privacyConsent}
            sx={{ fontWeight: 600, textTransform: "none", borderRadius: 2 }}
          >
            {loading
              ? <CircularProgress size={24} color="inherit" />
              : "Create Account"}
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