import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Alert, CircularProgress,
  Grid, Chip, Divider, Switch, FormControlLabel, Select, MenuItem,
  FormControl, InputLabel, TextField, Table, TableBody, TableCell,
  TableHead, TableRow, TableContainer, Tooltip
} from "@mui/material";
import InfoOutlinedIcon from "@mui/icons-material/InfoOutlined";
import AccessTimeIcon   from "@mui/icons-material/AccessTime";
import SettingsIcon     from "@mui/icons-material/Settings";
import api              from "../api/client";

type RentalSettings = {
  id: string;
  minLeadTimeHours: number;
  allowedPickupTimes: string[];
  dayCalculationMethod: string;
  dropoffBufferHours: number;
  sameDayBookingAllowed: boolean;
  defaultHostCommission: number;
  whatsappNumber: string;
  supportEmail: string;
  businessHours: string;
  supportAgentName: string;
  updatedBy?: string;
  updatedAt?: string;
};

const ALL_TIMES = [
  "06:00","07:00","08:00","09:00","10:00","11:00","12:00",
  "13:00","14:00","15:00","16:00","17:00","18:00","19:00","20:00","21:00","22:00"
];

const fmt12 = (t: string) => {
  const [h, m] = t.split(":").map(Number);
  const ampm = h >= 12 ? "PM" : "AM";
  const h12  = h % 12 || 12;
  return `${h12}:${m.toString().padStart(2, "0")} ${ampm}`;
};

const AdminRentalSettings: React.FC = () => {
  const [settings, setSettings]   = useState<RentalSettings | null>(null);
  const [draft, setDraft]         = useState<RentalSettings | null>(null);
  const [loading, setLoading]     = useState(true);
  const [saving, setSaving]       = useState(false);
  const [success, setSuccess]     = useState(false);
  const [error, setError]         = useState<string | null>(null);

  useEffect(() => { fetchSettings(); }, []);

  const fetchSettings = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/rental-settings");
      setSettings(res.data);
      setDraft({ ...res.data });
    } catch (e: any) {
      setError("Failed to load settings.");
    } finally { setLoading(false); }
  };

  const save = async () => {
    if (!draft) return;
    setSaving(true); setError(null); setSuccess(false);
    try {
      await api.put("/api/rental-settings", draft);
      setSettings({ ...draft });
      setSuccess(true);
      setTimeout(() => setSuccess(false), 3000);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to save settings.");
    } finally { setSaving(false); }
  };

  const toggleTime = (time: string) => {
    if (!draft) return;
    const times = draft.allowedPickupTimes.includes(time)
      ? draft.allowedPickupTimes.filter(t => t !== time)
      : [...draft.allowedPickupTimes, time].sort();
    setDraft({ ...draft, allowedPickupTimes: times });
  };

  const selectAllTimes  = () => draft && setDraft({ ...draft, allowedPickupTimes: [...ALL_TIMES] });
  const clearAllTimes   = () => draft && setDraft({ ...draft, allowedPickupTimes: [] });
  const businessHours   = () => draft && setDraft({ ...draft,
    allowedPickupTimes: ALL_TIMES.filter(t => t >= "08:00" && t <= "18:00") });

  if (loading) return <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>;

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Stack direction="row" alignItems="center" spacing={1}>
            <SettingsIcon color="primary" />
            <Typography variant="h6" fontWeight={700}>Booking Settings</Typography>
          </Stack>
          <Typography variant="body2" color="text.secondary">
            Configure booking windows, pickup times and day calculation
          </Typography>
        </Box>
        <Stack direction="row" spacing={2}>
          <Button variant="outlined" onClick={fetchSettings} sx={{ textTransform: "none" }}>
            Reset
          </Button>
          <Button variant="contained" onClick={save} disabled={saving}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            {saving ? "Saving..." : "Save Settings"}
          </Button>
        </Stack>
      </Stack>

      {success && <Alert severity="success" sx={{ mb: 2 }}>Settings saved successfully.</Alert>}
      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      {draft && (
        <Grid container spacing={3}>

          {/* Booking Window */}
          <Grid item xs={12} md={6}>
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Stack direction="row" alignItems="center" spacing={1} mb={2}>
                <AccessTimeIcon color="primary" fontSize="small" />
                <Typography variant="subtitle1" fontWeight={700}>Booking Window</Typography>
              </Stack>

              <FormControl fullWidth sx={{ mb: 3 }}>
                <InputLabel>Minimum Lead Time</InputLabel>
                <Select
                  value={draft.minLeadTimeHours}
                  label="Minimum Lead Time"
                  onChange={e => setDraft({ ...draft, minLeadTimeHours: Number(e.target.value) })}>
                  <MenuItem value={0}>No minimum — book anytime</MenuItem>
                  <MenuItem value={1}>1 hour before pickup</MenuItem>
                  <MenuItem value={2}>2 hours before pickup</MenuItem>
                  <MenuItem value={4}>4 hours before pickup</MenuItem>
                  <MenuItem value={6}>6 hours before pickup</MenuItem>
                  <MenuItem value={12}>12 hours before pickup</MenuItem>
                  <MenuItem value={24}>24 hours before pickup</MenuItem>
                  <MenuItem value={48}>48 hours before pickup</MenuItem>
                </Select>
              </FormControl>

              <FormControl fullWidth sx={{ mb: 3 }}>
                <InputLabel>Dropoff Buffer</InputLabel>
                <Select
                  value={draft.dropoffBufferHours}
                  label="Dropoff Buffer"
                  onChange={e => setDraft({ ...draft, dropoffBufferHours: Number(e.target.value) })}>
                  <MenuItem value={0}>No buffer</MenuItem>
                  <MenuItem value={1}>1 hour (cleaning/inspection)</MenuItem>
                  <MenuItem value={2}>2 hours</MenuItem>
                  <MenuItem value={3}>3 hours</MenuItem>
                  <MenuItem value={4}>4 hours</MenuItem>
                </Select>
              </FormControl>

              <FormControl fullWidth sx={{ mb: 3 }}>
                <InputLabel>Day Calculation Method</InputLabel>
                <Select
                  value={draft.dayCalculationMethod}
                  label="Day Calculation Method"
                  onChange={e => setDraft({ ...draft, dayCalculationMethod: e.target.value })}>
                  <MenuItem value="ROLLING">
                    Rolling 24hrs from pickup time
                  </MenuItem>
                  <MenuItem value="CALENDAR">
                    Calendar day (midnight to midnight)
                  </MenuItem>
                </Select>
              </FormControl>

              {/* Host Commission */}
              <Box>
                <Typography variant="body2" fontWeight={600} mb={0.5}>
                  Default Host Commission (%)
                </Typography>
                <Typography variant="caption" color="text.secondary" display="block" mb={1}>
                  MCR takes this % from each booking on host vehicles. Hosts keep the rest.
                  Currently: hosts keep <strong>{100 - (draft.defaultHostCommission || 15)}%</strong>
                </Typography>
                <Stack direction="row" spacing={2} alignItems="center">
                  <TextField type="number" size="small" sx={{ width: 120 }}
                    value={draft.defaultHostCommission ?? 15}
                    onChange={e => setDraft({ ...draft, defaultHostCommission: Number(e.target.value) })}
                    inputProps={{ min: 0, max: 50, step: 0.5 }}/>
                  <Chip label={`Host keeps ${100 - (draft.defaultHostCommission || 15)}%`}
                    color="success" size="small" sx={{ fontWeight: 700 }}/>
                  <Chip label={`MCR takes ${draft.defaultHostCommission || 15}%`}
                    color="primary" size="small" sx={{ fontWeight: 700 }}/>
                </Stack>
              </Box>

              <FormControlLabel
                control={
                  <Switch
                    checked={draft.sameDayBookingAllowed}
                    onChange={e => setDraft({ ...draft, sameDayBookingAllowed: e.target.checked })}
                    color="primary"
                  />
                }
                label={
                  <Box>
                    <Typography variant="body2" fontWeight={600}>Allow Same-Day Bookings</Typography>
                    <Typography variant="caption" color="text.secondary">
                      When off, customers must book at least 1 day in advance
                    </Typography>
                  </Box>
                }
              />
            </Paper>
          </Grid>

          {/* Contact Info */}
          <Grid item xs={12}>
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Stack direction="row" alignItems="center" spacing={1} mb={2}>
                <Typography variant="subtitle1" fontWeight={700}>Contact & Support Info</Typography>
                <Typography variant="caption" color="text.secondary">
                  — shown on the Contact page and used for customer notifications
                </Typography>
              </Stack>
              <Grid container spacing={2}>
                <Grid item xs={12} sm={6}>
                  <TextField fullWidth label="WhatsApp Number" size="small"
                    value={draft.whatsappNumber || ""}
                    onChange={e => setDraft({ ...draft, whatsappNumber: e.target.value })}
                    helperText="Include country code, no spaces (e.g. 19047186455)" />
                </Grid>
                <Grid item xs={12} sm={6}>
                  <TextField fullWidth label="Support Email" size="small"
                    value={draft.supportEmail || ""}
                    onChange={e => setDraft({ ...draft, supportEmail: e.target.value })} />
                </Grid>
                <Grid item xs={12} sm={6}>
                  <TextField fullWidth label="Business Hours" size="small"
                    value={draft.businessHours || ""}
                    onChange={e => setDraft({ ...draft, businessHours: e.target.value })}
                    helperText='e.g. "Mon-Sat: 8am-8pm, Sun: 10am-6pm"' />
                </Grid>
                <Grid item xs={12} sm={6}>
                  <TextField fullWidth label="Support Agent / Team Name" size="small"
                    value={draft.supportAgentName || ""}
                    onChange={e => setDraft({ ...draft, supportAgentName: e.target.value })}
                    helperText="Shown in AI chat and emails (e.g. MCR Support Team)" />
                </Grid>
              </Grid>
            </Paper>
          </Grid>

          {/* Current Settings Summary */}
          <Grid item xs={12} md={6}>
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="subtitle1" fontWeight={700} mb={2}>
                Current Rules Summary
              </Typography>
              <TableContainer>
                <Table size="small">
                  <TableBody>
                    <TableRow>
                      <TableCell sx={{ color: "text.secondary" }}>Lead Time</TableCell>
                      <TableCell fontWeight={700}>
                        {draft.minLeadTimeHours === 0
                          ? "None — book anytime"
                          : `${draft.minLeadTimeHours} hour${draft.minLeadTimeHours > 1 ? "s" : ""} before pickup`}
                      </TableCell>
                    </TableRow>
                    <TableRow>
                      <TableCell sx={{ color: "text.secondary" }}>Buffer Between Trips</TableCell>
                      <TableCell>
                        {draft.dropoffBufferHours === 0
                          ? "None"
                          : `${draft.dropoffBufferHours} hour${draft.dropoffBufferHours > 1 ? "s" : ""}`}
                      </TableCell>
                    </TableRow>
                    <TableRow>
                      <TableCell sx={{ color: "text.secondary" }}>Day Method</TableCell>
                      <TableCell>
                        {draft.dayCalculationMethod === "ROLLING"
                          ? "Rolling 24hrs (e.g. 10am → 10am)"
                          : "Calendar day (midnight → midnight)"}
                      </TableCell>
                    </TableRow>
                    <TableRow>
                      <TableCell sx={{ color: "text.secondary" }}>Same-Day</TableCell>
                      <TableCell>
                        <Chip
                          label={draft.sameDayBookingAllowed ? "Allowed" : "Not Allowed"}
                          color={draft.sameDayBookingAllowed ? "success" : "error"}
                          size="small"
                        />
                      </TableCell>
                    </TableRow>
                    <TableRow>
                      <TableCell sx={{ color: "text.secondary" }}>Pickup Slots</TableCell>
                      <TableCell>{draft.allowedPickupTimes.length} time slots</TableCell>
                    </TableRow>
                    {settings?.updatedAt && (
                      <TableRow>
                        <TableCell sx={{ color: "text.secondary" }}>Last Updated</TableCell>
                        <TableCell sx={{ fontSize: "0.75rem" }}>
                          {new Date(settings.updatedAt).toLocaleString()}
                        </TableCell>
                      </TableRow>
                    )}
                  </TableBody>
                </Table>
              </TableContainer>

              {/* Extension logic explanation */}
              <Box sx={{ mt: 2, p: 2, backgroundColor: "info.50", borderRadius: 2,
                border: "1px solid", borderColor: "info.200" }}>
                <Typography variant="caption" color="info.main" fontWeight={700} display="block" mb={0.5}>
                  Extension Rules
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  A trip extension is blocked if another booking starts within{" "}
                  <strong>{draft.dropoffBufferHours}hr</strong> of the requested new end time.
                  Extensions are always allowed when no future booking conflicts exist.
                </Typography>
              </Box>
            </Paper>
          </Grid>

          {/* Pickup Time Slots */}
          <Grid item xs={12}>
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2} flexWrap="wrap" gap={1}>
                <Box>
                  <Typography variant="subtitle1" fontWeight={700}>Allowed Pickup Times</Typography>
                  <Typography variant="caption" color="text.secondary">
                    Customers can only select these times when booking
                  </Typography>
                </Box>
                <Stack direction="row" spacing={1}>
                  <Button size="small" variant="outlined" onClick={businessHours}
                    sx={{ textTransform: "none", fontSize: "0.75rem" }}>
                    Business Hours (8am–6pm)
                  </Button>
                  <Button size="small" variant="outlined" onClick={selectAllTimes}
                    sx={{ textTransform: "none", fontSize: "0.75rem" }}>
                    Select All
                  </Button>
                  <Button size="small" variant="outlined" color="error" onClick={clearAllTimes}
                    sx={{ textTransform: "none", fontSize: "0.75rem" }}>
                    Clear All
                  </Button>
                </Stack>
              </Stack>

              <Stack direction="row" flexWrap="wrap" gap={1}>
                {ALL_TIMES.map(time => {
                  const selected = draft.allowedPickupTimes.includes(time);
                  return (
                    <Chip
                      key={time}
                      label={fmt12(time)}
                      onClick={() => toggleTime(time)}
                      color={selected ? "primary" : "default"}
                      variant={selected ? "filled" : "outlined"}
                      sx={{
                        cursor: "pointer",
                        fontWeight: selected ? 700 : 400,
                        minWidth: 90,
                        "&:hover": { backgroundColor: selected ? "primary.dark" : "grey.100" }
                      }}
                    />
                  );
                })}
              </Stack>

              {draft.allowedPickupTimes.length === 0 && (
                <Alert severity="warning" sx={{ mt: 2 }}>
                  No pickup times selected — customers won't be able to book!
                </Alert>
              )}

              <Divider sx={{ my: 2 }} />
              <Typography variant="caption" color="text.secondary">
                <strong>{draft.allowedPickupTimes.length}</strong> time slots selected:{" "}
                {draft.allowedPickupTimes.map(fmt12).join(", ")}
              </Typography>
            </Paper>
          </Grid>
        </Grid>
      )}
    </Box>
  );
};

export default AdminRentalSettings;
