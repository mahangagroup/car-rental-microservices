import React, { useState } from "react";
import {
  Box, Button, TextField, Paper, Typography, Stack,
  IconButton, Avatar, Switch, FormControlLabel,
  ToggleButton, ToggleButtonGroup, Divider, Alert, CircularProgress
} from "@mui/material";
import Grid from "@mui/material/Grid";
import { PhotoCamera, Delete } from "@mui/icons-material";
import SpeedIcon from "@mui/icons-material/Speed";
import LocalTaxiIcon from "@mui/icons-material/LocalTaxi";
import api from "../api/client";

type Props = { onCreated?: () => void; };

const AdminVehicleForm: React.FC<Props> = ({ onCreated }) => {
  const [make, setMake]         = useState("");
  const [model, setModel]       = useState("");
  const [year, setYear]         = useState<number | "">("");
  const [plate, setPlate]       = useState("");
  const [location, setLocation] = useState("");

  // Pricing
  const [dailyRate, setDailyRate]     = useState<number | "">("");
  const [weeklyRate, setWeeklyRate]   = useState<number | "">("");
  const [monthlyRate, setMonthlyRate] = useState<number | "">("");

  // Mileage
  const [mileageType, setMileageType]     = useState("UNLIMITED");
  const [milesPerDay, setMilesPerDay]     = useState<number | "">("");
  const [extraMileRate, setExtraMileRate] = useState<number | "">("");

  // Rideshare
  const [rideshareEligible, setRideshareEligible]           = useState(false);
  const [rideshareUnlimitedMiles, setRideshareUnlimitedMiles] = useState(true);

  // Images
  const [files, setFiles]       = useState<File[]>([]);
  const [previews, setPreviews] = useState<string[]>([]);

  const [loading, setLoading]   = useState(false);
  const [error, setError]       = useState<string | null>(null);
  const [success, setSuccess]   = useState<string | null>(null);

  const onFilesChange = (fList: FileList | null) => {
    if (!fList) return;
    const arr = Array.from(fList).slice(0, 6);
    setFiles(arr);
    setPreviews(arr.map(f => URL.createObjectURL(f)));
  };

  const removeFile = (i: number) => {
    const nf = [...files]; nf.splice(i, 1); setFiles(nf);
    const np = [...previews]; np.splice(i, 1); setPreviews(np);
  };

  const reset = () => {
    setMake(""); setModel(""); setYear(""); setPlate(""); setLocation("");
    setDailyRate(""); setWeeklyRate(""); setMonthlyRate("");
    setMileageType("UNLIMITED"); setMilesPerDay(""); setExtraMileRate("");
    setRideshareEligible(false); setRideshareUnlimitedMiles(true);
    setFiles([]); setPreviews([]); setError(null); setSuccess(null);
  };

  const handleSubmit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!make || !model || !year || !dailyRate) {
      setError("Make, model, year and daily rate are required."); return;
    }
    setLoading(true); setError(null); setSuccess(null);
    try {
      const payload = {
        make, model, year: Number(year), plate, location,
        dailyRate:   Number(dailyRate),
        weeklyRate:  weeklyRate  ? Number(weeklyRate)  : null,
        monthlyRate: monthlyRate ? Number(monthlyRate) : null,
        mileageType,
        milesPerDay:   mileageType === "LIMITED" && milesPerDay   ? Number(milesPerDay)   : null,
        extraMileRate: mileageType === "LIMITED" && extraMileRate ? Number(extraMileRate) : null,
        rideshareEligible,
        rideshareUnlimitedMiles: rideshareEligible ? rideshareUnlimitedMiles : false,
      };

      const fd = new FormData();
      fd.append("data", new Blob([JSON.stringify(payload)], { type: "application/json" }));
      files.forEach(f => fd.append("images", f));

      await api.post("/api/vehicles", fd);
      setSuccess("Vehicle created successfully.");
      reset();
      onCreated?.();
    } catch (err: any) {
      setError(err?.response?.data?.error || err?.message || "Upload failed");
    } finally {
      setLoading(false);
    }
  };

  return (
    <Paper sx={{ p: 3, maxWidth: 860, borderRadius: 3 }}>
      <Typography variant="h6" mb={2} fontWeight={700}>Add Vehicle</Typography>
      <Box component="form" onSubmit={handleSubmit}>
        <Stack spacing={3}>

          {/* Basic Info */}
          <Box>
            <Typography variant="subtitle2" color="text.secondary" mb={1}>Basic Information</Typography>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField label="Make" value={make} onChange={e => setMake(e.target.value)} fullWidth required />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField label="Model" value={model} onChange={e => setModel(e.target.value)} fullWidth required />
              </Grid>
              <Grid size={{ xs: 6, sm: 3 }}>
                <TextField label="Year" type="number" value={year} onChange={e => setYear(e.target.value ? Number(e.target.value) : "")} fullWidth required />
              </Grid>
              <Grid size={{ xs: 6, sm: 3 }}>
                <TextField label="Plate" value={plate} onChange={e => setPlate(e.target.value)} fullWidth />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField label="Location" value={location} onChange={e => setLocation(e.target.value)} fullWidth />
              </Grid>
            </Grid>
          </Box>

          <Divider />

          {/* Pricing Tiers */}
          <Box>
            <Typography variant="subtitle2" color="text.secondary" mb={1}>Pricing Tiers</Typography>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 4 }}>
                <TextField label="Daily Rate ($)" type="number" value={dailyRate} onChange={e => setDailyRate(e.target.value ? Number(e.target.value) : "")} fullWidth required />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <TextField label="Weekly Rate ($) — optional" type="number" value={weeklyRate} onChange={e => setWeeklyRate(e.target.value ? Number(e.target.value) : "")} fullWidth />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <TextField label="Monthly Rate ($) — optional" type="number" value={monthlyRate} onChange={e => setMonthlyRate(e.target.value ? Number(e.target.value) : "")} fullWidth />
              </Grid>
            </Grid>
          </Box>

          <Divider />

          {/* Mileage */}
          <Box>
            <Stack direction="row" alignItems="center" spacing={1} mb={1}>
              <SpeedIcon fontSize="small" color="action" />
              <Typography variant="subtitle2" color="text.secondary">Mileage Policy</Typography>
            </Stack>
            <ToggleButtonGroup
              value={mileageType}
              exclusive
              onChange={(_, v) => { if (v) setMileageType(v); }}
              size="small"
              sx={{ mb: 2 }}
            >
              <ToggleButton value="UNLIMITED">Unlimited Miles</ToggleButton>
              <ToggleButton value="LIMITED">Limited Miles Per Day</ToggleButton>
            </ToggleButtonGroup>

            {mileageType === "LIMITED" && (
              <Grid container spacing={2}>
                <Grid size={{ xs: 6 }}>
                  <TextField label="Miles Per Day" type="number" value={milesPerDay} onChange={e => setMilesPerDay(e.target.value ? Number(e.target.value) : "")} fullWidth />
                </Grid>
                <Grid size={{ xs: 6 }}>
                  <TextField label="Extra Mile Rate ($/mi)" type="number" value={extraMileRate} onChange={e => setExtraMileRate(e.target.value ? Number(e.target.value) : "")} fullWidth />
                </Grid>
              </Grid>
            )}
          </Box>

          <Divider />

          {/* Rideshare */}
          <Box>
            <Stack direction="row" alignItems="center" spacing={1} mb={1}>
              <LocalTaxiIcon fontSize="small" color="action" />
              <Typography variant="subtitle2" color="text.secondary">Rideshare Eligibility</Typography>
            </Stack>
            <FormControlLabel
              control={<Switch checked={rideshareEligible} onChange={e => setRideshareEligible(e.target.checked)} />}
              label="Eligible for Uber / Lyft / DoorDash"
            />
            {rideshareEligible && (
              <FormControlLabel
                control={<Switch checked={rideshareUnlimitedMiles} onChange={e => setRideshareUnlimitedMiles(e.target.checked)} />}
                label="Rideshare bookings get unlimited miles"
                sx={{ display: "block", ml: 2 }}
              />
            )}
          </Box>

          <Divider />

          {/* Photos */}
          <Box>
            <Typography variant="subtitle2" color="text.secondary" mb={1}>Photos (up to 6)</Typography>
            <Stack direction="row" spacing={1} alignItems="center">
              <label htmlFor="vehicle-images-input">
                <input id="vehicle-images-input" type="file" accept="image/*" multiple
                  style={{ display: "none" }} onChange={e => onFilesChange(e.target.files)} />
                <Button component="span" startIcon={<PhotoCamera />} variant="outlined" sx={{ textTransform: "none" }}>
                  Select Images
                </Button>
              </label>
              <Typography variant="caption" color="text.secondary">{files.length} selected</Typography>
            </Stack>
            <Stack direction="row" spacing={1} mt={1} flexWrap="wrap">
              {previews.map((src, i) => (
                <Box key={i} sx={{ position: "relative", width: 96, height: 96 }}>
                  <Avatar variant="rounded" src={src} sx={{ width: 96, height: 96 }} />
                  <IconButton size="small" onClick={() => removeFile(i)}
                    sx={{ position: "absolute", top: 0, right: 0, backgroundColor: "rgba(0,0,0,0.5)", color: "white", "&:hover": { backgroundColor: "rgba(0,0,0,0.7)" } }}>
                    <Delete fontSize="small" />
                  </IconButton>
                </Box>
              ))}
            </Stack>
          </Box>

          {error   && <Alert severity="error">{error}</Alert>}
          {success && <Alert severity="success">{success}</Alert>}

          <Stack direction="row" spacing={2}>
            <Button type="submit" variant="contained" disabled={loading} sx={{ textTransform: "none", fontWeight: 600 }}>
              {loading ? <CircularProgress size={22} color="inherit" /> : "Create Vehicle"}
            </Button>
            <Button variant="outlined" onClick={reset} disabled={loading} sx={{ textTransform: "none" }}>Reset</Button>
          </Stack>
        </Stack>
      </Box>
    </Paper>
  );
};

export default AdminVehicleForm;