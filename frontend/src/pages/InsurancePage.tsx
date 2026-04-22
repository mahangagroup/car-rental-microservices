import React, { useEffect, useState, useRef } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Divider,
  Alert, CircularProgress, ToggleButton, ToggleButtonGroup,
  Card, CardContent, CardActionArea, Radio, Tooltip
} from "@mui/material";
import CheckCircleIcon      from "@mui/icons-material/CheckCircle";
import UploadFileIcon       from "@mui/icons-material/UploadFile";
import ShieldIcon           from "@mui/icons-material/Shield";
import WarningAmberIcon     from "@mui/icons-material/WarningAmber";
import StarIcon             from "@mui/icons-material/Star";
import api from "../api/client";
import { useNavigate } from "react-router-dom";

type InsurancePlan = {
  planId:        string;
  provider:      string;
  planName:      string;
  description:   string;
  dailyRate:     number;
  totalCost:     number;
  coverageLimit: string;
  deductible:    string;
  recommended:   boolean;
};

type Props = {
  bookingId:  string;
  rentalDays: number;
  grandTotal: number;
  onComplete: (updatedTotal: number, checkInStatus: string) => void;
};

const providerColor = (provider: string) =>
  provider === "BONZAH" ? "#1565C0" : "#2E7D32";

const providerLabel = (provider: string) =>
  provider === "BONZAH" ? "Bonzah" : "Sure by Rental Cover";

const InsurancePage: React.FC<Props> = ({ bookingId, rentalDays, grandTotal, onComplete }) => {
  const navigate = useNavigate();

  const [plans, setPlans]             = useState<InsurancePlan[]>([]);
  const [loading, setLoading]         = useState(true);
  const [saving, setSaving]           = useState(false);
  const [error, setError]             = useState<string | null>(null);

  // Selection state
  const [mode, setMode]               = useState<"PROVIDER" | "OWN" | "DECLINED">("PROVIDER");
  const [provider, setProvider]       = useState<"BONZAH" | "SURE">("BONZAH");
  const [selectedPlan, setSelectedPlan] = useState<InsurancePlan | null>(null);

  // Own insurance upload
  const [uploadedFile, setUploadedFile]   = useState<File | null>(null);
  const [uploadedUrl, setUploadedUrl]     = useState<string>("");
  const [uploading, setUploading]         = useState(false);
  const fileInputRef                      = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const fetchPlans = async () => {
      try {
        const res = await api.get(`/api/bookings/insurance/plans?days=${rentalDays}`);
        setPlans(res.data);
        // Pre-select the recommended plan from Bonzah
        const rec = res.data.find((p: InsurancePlan) => p.provider === "BONZAH" && p.recommended);
        if (rec) setSelectedPlan(rec);
      } catch {
        setError("Failed to load insurance plans. You can still continue.");
      } finally {
        setLoading(false);
      }
    };
    fetchPlans();
  }, [rentalDays]);

  const filteredPlans = plans.filter(p => p.provider === provider);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadedFile(file);
    setUploading(true);
    try {
      // Upload file to your storage endpoint
      const formData = new FormData();
      formData.append("file", file);
      const res = await api.post("/api/uploads/insurance", formData, {
        headers: { "Content-Type": "multipart/form-data" },
      });
      setUploadedUrl(res.data.url);
    } catch {
      setError("Failed to upload file. Please try again.");
      setUploadedFile(null);
    } finally {
      setUploading(false);
    }
  };

  const handleSubmit = async () => {
    setError(null);
    setSaving(true);
    try {
      let payload: Record<string, any> = { type: mode };

      if (mode === "PROVIDER") {
        if (!selectedPlan) { setError("Please select a plan."); setSaving(false); return; }
        payload.planId   = selectedPlan.planId;
        payload.provider = selectedPlan.provider;
      }

      if (mode === "OWN") {
        if (!uploadedUrl) { setError("Please upload your insurance document."); setSaving(false); return; }
        payload.uploadedPolicyUrl = uploadedUrl;
      }

      const res = await api.put(`/api/bookings/${bookingId}/insurance`, payload);
      onComplete(res.data.grandTotal, res.data.checkInStatus);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to save insurance selection.");
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <Box display="flex" justifyContent="center" alignItems="center" minHeight={300}>
        <CircularProgress />
      </Box>
    );
  }

  return (
    <Box sx={{ maxWidth: 720, mx: "auto" }}>
      {/* Header */}
      <Stack direction="row" alignItems="center" spacing={1.5} mb={1}>
        <ShieldIcon color="primary" fontSize="large" />
        <Box>
          <Typography variant="h5" fontWeight={700}>Trip Protection</Typography>
          <Typography variant="body2" color="text.secondary">
            Select coverage for your {rentalDays}-day rental or provide your own insurance.
          </Typography>
        </Box>
      </Stack>

      <Divider sx={{ my: 2 }} />

      {error && <Alert severity="warning" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      {/* Mode toggle */}
      <ToggleButtonGroup
        value={mode}
        exclusive
        onChange={(_, val) => { if (val) { setMode(val); setError(null); }}}
        sx={{ mb: 3, width: "100%" }}
      >
        <ToggleButton value="PROVIDER" sx={{ flex: 1, textTransform: "none", fontWeight: 600 }}>
          <ShieldIcon sx={{ mr: 1, fontSize: 18 }} /> Get Coverage
        </ToggleButton>
        <ToggleButton value="OWN" sx={{ flex: 1, textTransform: "none", fontWeight: 600 }}>
          <UploadFileIcon sx={{ mr: 1, fontSize: 18 }} /> I Have Insurance
        </ToggleButton>
        <ToggleButton value="DECLINED" sx={{ flex: 1, textTransform: "none", fontWeight: 600 }}>
          <WarningAmberIcon sx={{ mr: 1, fontSize: 18 }} /> Decline
        </ToggleButton>
      </ToggleButtonGroup>

      {/* ── PROVIDER: plan selection ── */}
      {mode === "PROVIDER" && (
        <>
          {/* Provider tabs */}
          <Stack direction="row" spacing={2} mb={2}>
            {(["BONZAH", "SURE"] as const).map(p => (
              <Button
                key={p}
                variant={provider === p ? "contained" : "outlined"}
                onClick={() => {
                  setProvider(p);
                  const rec = plans.find(pl => pl.provider === p && pl.recommended);
                  setSelectedPlan(rec ?? null);
                }}
                sx={{
                  textTransform: "none", fontWeight: 600,
                  borderColor: providerColor(p),
                  backgroundColor: provider === p ? providerColor(p) : "transparent",
                  color: provider === p ? "white" : providerColor(p),
                  "&:hover": { backgroundColor: providerColor(p), color: "white" }
                }}
              >
                {providerLabel(p)}
              </Button>
            ))}
          </Stack>

          {/* Plan cards */}
          <Stack spacing={2} mb={3}>
            {filteredPlans.map(plan => {
              const selected = selectedPlan?.planId === plan.planId;
              return (
                <Card
                  key={plan.planId}
                  variant="outlined"
                  sx={{
                    borderColor: selected ? providerColor(plan.provider) : "divider",
                    borderWidth: selected ? 2 : 1,
                    borderRadius: 2,
                    transition: "border-color 0.15s",
                  }}
                >
                  <CardActionArea onClick={() => setSelectedPlan(plan)} sx={{ p: 0 }}>
                    <CardContent>
                      <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                        <Stack direction="row" spacing={1} alignItems="center">
                          <Radio checked={selected} size="small" sx={{ p: 0 }}
                            style={{ color: providerColor(plan.provider) }} />
                          <Box>
                            <Stack direction="row" spacing={1} alignItems="center">
                              <Typography fontWeight={700}>{plan.planName}</Typography>
                              {plan.recommended && (
                                <Chip
                                  icon={<StarIcon sx={{ fontSize: "12px !important" }} />}
                                  label="Recommended"
                                  size="small"
                                  sx={{
                                    fontSize: "0.65rem", fontWeight: 700, height: 20,
                                    backgroundColor: providerColor(plan.provider),
                                    color: "white"
                                  }}
                                />
                              )}
                            </Stack>
                            <Typography variant="body2" color="text.secondary" mt={0.5}>
                              {plan.description}
                            </Typography>
                          </Box>
                        </Stack>
                        <Box textAlign="right" sx={{ minWidth: 90 }}>
                          <Typography fontWeight={700} color={providerColor(plan.provider)}>
                            ${plan.dailyRate.toFixed(2)}/day
                          </Typography>
                          <Typography variant="caption" color="text.secondary">
                            ${plan.totalCost.toFixed(2)} total
                          </Typography>
                        </Box>
                      </Stack>

                      {/* Coverage details */}
                      <Stack direction="row" spacing={3} mt={1.5} ml={3.5}>
                        <Box>
                          <Typography variant="caption" color="text.secondary">Coverage limit</Typography>
                          <Typography variant="body2" fontWeight={600}>{plan.coverageLimit}</Typography>
                        </Box>
                        <Box>
                          <Typography variant="caption" color="text.secondary">Deductible</Typography>
                          <Typography variant="body2" fontWeight={600}>{plan.deductible}</Typography>
                        </Box>
                      </Stack>
                    </CardContent>
                  </CardActionArea>
                </Card>
              );
            })}
          </Stack>

          {/* Cost summary */}
          {selectedPlan && (
            <Paper variant="outlined" sx={{ p: 2, borderRadius: 2, mb: 2, backgroundColor: "grey.50" }}>
              <Stack direction="row" justifyContent="space-between" mb={0.5}>
                <Typography variant="body2" color="text.secondary">Rental subtotal</Typography>
                <Typography variant="body2">${grandTotal.toFixed(2)}</Typography>
              </Stack>
              <Stack direction="row" justifyContent="space-between" mb={0.5}>
                <Typography variant="body2" color="text.secondary">
                  {selectedPlan.planName} ({rentalDays} days)
                </Typography>
                <Typography variant="body2" color={providerColor(selectedPlan.provider)} fontWeight={600}>
                  +${selectedPlan.totalCost.toFixed(2)}
                </Typography>
              </Stack>
              <Divider sx={{ my: 1 }} />
              <Stack direction="row" justifyContent="space-between">
                <Typography fontWeight={700}>New total</Typography>
                <Typography fontWeight={700}>
                  ${(grandTotal + selectedPlan.totalCost).toFixed(2)}
                </Typography>
              </Stack>
            </Paper>
          )}
        </>
      )}

      {/* ── OWN insurance upload ── */}
      {mode === "OWN" && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2, mb: 3, textAlign: "center" }}>
          <UploadFileIcon sx={{ fontSize: 48, color: "text.secondary", mb: 1 }} />
          <Typography fontWeight={600} mb={0.5}>Upload Your Insurance Document</Typography>
          <Typography variant="body2" color="text.secondary" mb={2}>
            Upload a PDF or image of your current insurance policy. Staff will verify it before check-in.
          </Typography>
          <input
            type="file"
            accept=".pdf,image/*"
            ref={fileInputRef}
            style={{ display: "none" }}
            onChange={handleFileChange}
          />
          <Button
            variant="outlined"
            onClick={() => fileInputRef.current?.click()}
            disabled={uploading}
            sx={{ textTransform: "none", mb: 1 }}
          >
            {uploading ? <CircularProgress size={20} sx={{ mr: 1 }} /> : null}
            {uploading ? "Uploading..." : "Choose File"}
          </Button>
          {uploadedFile && !uploading && (
            <Stack direction="row" justifyContent="center" alignItems="center" spacing={1} mt={1}>
              <CheckCircleIcon color="success" fontSize="small" />
              <Typography variant="body2" color="success.main" fontWeight={600}>
                {uploadedFile.name} uploaded
              </Typography>
            </Stack>
          )}
          <Alert severity="info" sx={{ mt: 2, textAlign: "left" }}>
            Your booking will proceed. Insurance will be marked as <strong>pending staff verification</strong> until check-in.
          </Alert>
        </Paper>
      )}

      {/* ── DECLINED ── */}
      {mode === "DECLINED" && (
        <Paper variant="outlined" sx={{ p: 3, borderRadius: 2, mb: 3, borderColor: "warning.main" }}>
          <Stack direction="row" spacing={1.5} alignItems="flex-start">
            <WarningAmberIcon color="warning" sx={{ mt: 0.25 }} />
            <Box>
              <Typography fontWeight={700} color="warning.dark" mb={0.5}>
                Declining Coverage
              </Typography>
              <Typography variant="body2" color="text.secondary" mb={1}>
                You are choosing to decline trip protection. You will be responsible for any damage,
                theft, or liability during your rental period.
              </Typography>
              <Alert severity="warning" sx={{ mb: 1 }}>
                Your booking will proceed, but your check-in will be flagged as <strong>insurance pending</strong>.
                You must provide proof of insurance before vehicle pickup.
              </Alert>
              <Typography variant="body2" color="text.secondary">
                You can update your insurance selection at any time before check-in.
              </Typography>
            </Box>
          </Stack>
        </Paper>
      )}

      {/* Action buttons */}
      <Stack direction="row" spacing={2} justifyContent="flex-end">
        <Button
          variant="outlined"
          onClick={() => navigate(-1)}
          sx={{ textTransform: "none" }}
        >
          Back
        </Button>
        <Button
          variant="contained"
          onClick={handleSubmit}
          disabled={saving || (mode === "OWN" && !uploadedUrl)}
          sx={{ fontWeight: 600, textTransform: "none", px: 4 }}
        >
          {saving
            ? <CircularProgress size={22} color="inherit" />
            : mode === "DECLINED"
              ? "Continue Without Coverage"
              : "Confirm & Continue"}
        </Button>
      </Stack>
    </Box>
  );
};

export default InsurancePage;