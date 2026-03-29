import React, { useState } from "react";
import {
  Box, Button, TextField, Typography, Paper, Stack, Divider,
  Alert, Chip, CircularProgress, FormControlLabel, Checkbox, Collapse
} from "@mui/material";
import { useNavigate } from "react-router-dom";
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

  // Background check fields
  const [age, setAge]                         = useState<number | "">("");
  const [licenseNumber, setLicenseNumber]     = useState("");
  const [hasDrivingRecord, setHasDrivingRecord] = useState(true);
  const [hasDUI, setHasDUI]                   = useState(false);
  const [hasMinorOffenses, setHasMinorOffenses] = useState(false);
  const [hasCriminalHistory, setHasCriminalHistory] = useState(false);

  const [loading, setLoading]       = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [riskResult, setRiskResult] = useState<RiskResult | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setRiskResult(null);
    setLoading(true);

    try {
      const res = await api.post("/api/auth/register", {
        email,
        password,
        name,
        phone,
        age: age || 0,
        licenseNumber,
        hasDrivingRecord,
        hasDUI,
        hasMinorOffenses,
        hasCriminalHistory,
      });

      setRiskResult(res.data);

      // Navigate to login after 4 seconds so user can read their risk result
      setTimeout(() => navigate("/login"), 4000);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Registration failed. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  if (riskResult) {
    return (
      <Paper sx={{ p: 4, maxWidth: 480, mx: "auto", mt: 8 }}>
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
            Redirecting to login...
          </Typography>
        </Stack>
      </Paper>
    );
  }

  return (
    <Paper sx={{ p: 4, maxWidth: 480, mx: "auto", mt: 8 }}>
      <Typography variant="h5" fontWeight={700} mb={1}>Create Account</Typography>
      <Typography variant="body2" color="text.secondary" mb={3}>
        A background check will be run during registration to determine your rental deposit.
      </Typography>

      <Box component="form" onSubmit={handleSubmit}>
        <Stack spacing={2}>
          {/* Basic Info */}
          <Typography variant="subtitle2" color="text.secondary">Account Details</Typography>
          <TextField label="Full Name" value={name} onChange={e => setName(e.target.value)} fullWidth />
          <TextField label="Email" type="email" value={email} onChange={e => setEmail(e.target.value)} fullWidth required />
          <TextField label="Password" type="password" value={password} onChange={e => setPassword(e.target.value)} fullWidth required />
          <TextField label="Phone" value={phone} onChange={e => setPhone(e.target.value)} fullWidth />

          <Divider />

          {/* Background Check Fields */}
          <Typography variant="subtitle2" color="text.secondary">Background Check Information</Typography>
          <Typography variant="caption" color="text.secondary">
            This information is used to determine your rental deposit requirements. All data is handled securely.
          </Typography>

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

          <FormControlLabel
            control={<Checkbox checked={hasDrivingRecord} onChange={e => setHasDrivingRecord(e.target.checked)} />}
            label="I have a valid driving record"
          />
          <FormControlLabel
            control={<Checkbox checked={hasMinorOffenses} onChange={e => setHasMinorOffenses(e.target.checked)} />}
            label="I have minor driving offenses on record"
          />
          <FormControlLabel
            control={<Checkbox checked={hasDUI} onChange={e => setHasDUI(e.target.checked)} />}
            label="I have a DUI or serious driving offense on record"
          />
          <FormControlLabel
            control={<Checkbox checked={hasCriminalHistory} onChange={e => setHasCriminalHistory(e.target.checked)} />}
            label="I have a criminal history"
          />

          {error && <Alert severity="error">{error}</Alert>}

          <Button
            type="submit"
            variant="contained"
            size="large"
            disabled={loading}
            sx={{ fontWeight: 600, textTransform: "none", borderRadius: 2 }}
          >
            {loading ? <CircularProgress size={24} color="inherit" /> : "Register & Run Background Check"}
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