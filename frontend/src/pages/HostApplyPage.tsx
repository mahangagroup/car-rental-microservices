import React, { useState } from "react";
import {
  Box, Typography, TextField, Button, Stack, Alert,
  Paper, Divider, Chip
} from "@mui/material";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useNavigate } from "react-router-dom";

const HostApplyPage: React.FC = () => {
  const { userId } = useAuth() as any;
  const navigate = useNavigate();
  const [form, setForm] = useState({
    businessName: "", contactName: "", email: "", phone: "",
    address: "", city: "", state: "",
  });
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);
  const [error, setError]     = useState<string|null>(null);

  const set = (k: string, v: string) => setForm(f => ({ ...f, [k]: v }));

  const handleSubmit = async () => {
    if (!form.businessName || !form.contactName || !form.email || !form.phone || !form.city || !form.state) {
      setError("Please fill in all required fields."); return;
    }
    if (!userId) { navigate("/login"); return; }
    setLoading(true); setError(null);
    try {
      await api.post("/api/auth/hosts/apply", form);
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
        We'll review your application and contact you within 24 hours at <strong>{form.email}</strong>.
      </Typography>
      <Button variant="contained" onClick={() => navigate("/dashboard")}
        sx={{ textTransform: "none", borderRadius: 2 }}>
        Go to Dashboard
      </Button>
    </Box>
  );

  return (
    <Box maxWidth={680} mx="auto" px={2} py={4}>
      <Typography variant="h4" fontWeight={800} mb={0.5}>Become a Host</Typography>
      <Typography color="text.secondary" mb={3}>
        List your vehicle on the MCR platform and earn passive income.
      </Typography>

      {/* Benefits */}
      <Stack direction="row" spacing={1} mb={3} flexWrap="wrap" useFlexGap>
        {["80% of booking revenue", "We handle customer service", "Background-checked renters",
          "Secure payments", "24/7 support"].map(b => (
          <Chip key={b} label={b} color="success" variant="outlined" size="small"
            sx={{ fontWeight: 600 }}/>
        ))}
      </Stack>

      {error && <Alert severity="error" onClose={() => setError(null)} sx={{ mb: 2 }}>{error}</Alert>}

      <Paper variant="outlined" sx={{ p: 3, borderRadius: 2 }}>
        <Typography variant="subtitle1" fontWeight={700} mb={2}>Business Information</Typography>
        <Stack spacing={2}>
          <TextField fullWidth required label="Business Name (or Your Name)"
            value={form.businessName} onChange={e => set("businessName", e.target.value)}
            placeholder="e.g. Andrews Car Rentals"/>
          <TextField fullWidth required label="Your Full Name"
            value={form.contactName} onChange={e => set("contactName", e.target.value)}/>
          <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
            <TextField fullWidth required label="Email" type="email"
              value={form.email} onChange={e => set("email", e.target.value)}/>
            <TextField fullWidth required label="Phone"
              value={form.phone} onChange={e => set("phone", e.target.value)}/>
          </Stack>
        </Stack>

        <Divider sx={{ my: 3 }}/>
        <Typography variant="subtitle1" fontWeight={700} mb={2}>Location</Typography>
        <Stack spacing={2}>
          <TextField fullWidth label="Street Address"
            value={form.address} onChange={e => set("address", e.target.value)}/>
          <Stack direction={{ xs: "column", sm: "row" }} spacing={2}>
            <TextField fullWidth required label="City"
              value={form.city} onChange={e => set("city", e.target.value)}/>
            <TextField required label="State" inputProps={{ maxLength: 2 }}
              value={form.state} onChange={e => set("state", e.target.value.toUpperCase())}
              sx={{ width: 100 }} placeholder="TX"/>
          </Stack>
        </Stack>

        <Divider sx={{ my: 3 }}/>
        <Typography variant="body2" color="text.secondary" mb={2}>
          By applying, you agree to MCR's host terms. MCR takes a <strong>20% commission</strong> on
          each booking. You keep <strong>80%</strong>. Payouts processed weekly via Stripe.
        </Typography>

        <Button fullWidth variant="contained" size="large" disabled={loading}
          onClick={handleSubmit}
          sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.5 }}>
          {loading ? "Submitting..." : "Submit Application →"}
        </Button>
      </Paper>
    </Box>
  );
};

export default HostApplyPage;
