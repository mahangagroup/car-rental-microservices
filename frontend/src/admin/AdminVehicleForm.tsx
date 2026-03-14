import React, { useState } from "react";
import {
  Box, Button, TextField, Paper, Typography, Stack, Grid, IconButton, Avatar
} from "@mui/material";
import { PhotoCamera, Delete } from "@mui/icons-material";
import api from "../api/client";

type Props = {
  onCreated?: () => void;
};

const MAX_FILES = 6;

const AdminVehicleForm: React.FC<Props> = ({ onCreated }) => {
  const [make, setMake] = useState("");
  const [model, setModel] = useState("");
  const [year, setYear] = useState<number | "">("");
  const [plate, setPlate] = useState("");
  const [dailyRate, setDailyRate] = useState<number | "">("");
  const [location, setLocation] = useState("");
  const [files, setFiles] = useState<File[]>([]);
  const [previews, setPreviews] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const onFilesChange = (fList: FileList | null) => {
    if (!fList) return;
    const arr = Array.from(fList).slice(0, MAX_FILES);
    setFiles(arr);
    const urls = arr.map((f) => URL.createObjectURL(f));
    setPreviews(urls);
  };

  const removeFile = (index: number) => {
    const nf = files.slice();
    nf.splice(index, 1);
    setFiles(nf);
    const np = previews.slice();
    np.splice(index, 1);
    setPreviews(np);
  };

  const reset = () => {
    setMake("");
    setModel("");
    setYear("");
    setPlate("");
    setDailyRate("");
    setLocation("");
    setFiles([]);
    setPreviews([]);
    setError(null);
    setSuccess(null);
  };

  const handleSubmit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);
    setSuccess(null);

    if (!make || !model || !year || !dailyRate) {
      setError("Make, model, year and daily rate are required.");
      return;
    }

    setLoading(true);
    try {
      const payload = {
        make,
        model,
        year: Number(year),
        plate,
        dailyRate: Number(dailyRate),
        location
      };

      const fd = new FormData();
      fd.append("data", new Blob([JSON.stringify(payload)], { type: "application/json" }));
      files.forEach((f) => fd.append("images", f));

      // REMOVED the headers option - browser sets Content-Type automatically
      const res = await api.post("/api/vehicles", fd);

      setSuccess("Vehicle created.");
      reset();
      onCreated?.();
    } catch (err: any) {
      setError(err?.response?.data?.error || err?.message || "Upload failed");
    } finally {
      setLoading(false);
    }
  };

  return (
    <Paper sx={{ p: 3, maxWidth: 800 }}>
      <Typography variant="h6" mb={2}>Add vehicle</Typography>
      <Box component="form" onSubmit={handleSubmit}>
        <Stack spacing={2}>
          <Grid container spacing={2}>
            <Grid item xs={12} sm={6}>
              <TextField label="Make" value={make} onChange={e => setMake(e.target.value)} fullWidth required />
            </Grid>
            <Grid item xs={12} sm={6}>
              <TextField label="Model" value={model} onChange={e => setModel(e.target.value)} fullWidth required />
            </Grid>
            <Grid item xs={6} sm={3}>
              <TextField label="Year" type="number" value={year} onChange={e => setYear(e.target.value ? Number(e.target.value) : "")} fullWidth required />
            </Grid>
            <Grid item xs={6} sm={3}>
              <TextField label="Plate" value={plate} onChange={e => setPlate(e.target.value)} fullWidth />
            </Grid>
            <Grid item xs={6} sm={3}>
              <TextField label="Daily Rate" type="number" value={dailyRate} onChange={e => setDailyRate(e.target.value ? Number(e.target.value) : "")} fullWidth required />
            </Grid>
            <Grid item xs={6} sm={3}>
              <TextField label="Location" value={location} onChange={e => setLocation(e.target.value)} fullWidth />
            </Grid>
          </Grid>

          <Box>
            <Typography variant="subtitle2" mb={1}>Photos (up to {MAX_FILES})</Typography>
            <Stack direction="row" spacing={1} alignItems="center">
              <label htmlFor="vehicle-images-input">
                <input
                  id="vehicle-images-input"
                  type="file"
                  accept="image/*"
                  multiple
                  style={{ display: "none" }}
                  onChange={e => onFilesChange(e.target.files)}
                />
                <Button component="span" startIcon={<PhotoCamera />}>Select images</Button>
              </label>
              <Typography variant="caption" color="text.secondary">{files.length} selected</Typography>
            </Stack>

            <Stack direction="row" spacing={1} mt={1} flexWrap="wrap">
              {previews.map((src, i) => (
                <Box key={i} sx={{ position: "relative", width: 96, height: 96 }}>
                  <Avatar variant="rounded" src={src} sx={{ width: 96, height: 96 }} />
                  <IconButton size="small" onClick={() => removeFile(i)} sx={{ position: "absolute", top: 0, right: 0 }}>
                    <Delete fontSize="small" />
                  </IconButton>
                </Box>
              ))}
            </Stack>
          </Box>

          {error && <Typography color="error">{error}</Typography>}
          {success && <Typography color="primary">{success}</Typography>}

          <Stack direction="row" spacing={2}>
            <Button type="submit" variant="contained" disabled={loading} onClick={handleSubmit}>
              {loading ? "Uploading..." : "Create vehicle"}
            </Button>
            <Button variant="outlined" onClick={reset} disabled={loading}>Reset</Button>
          </Stack>
        </Stack>
      </Box>
    </Paper>
  );
};

export default AdminVehicleForm;