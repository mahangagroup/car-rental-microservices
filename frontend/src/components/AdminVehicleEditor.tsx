import React, { useEffect, useState } from "react";
import {
  Box, Tabs, Tab, Typography, Paper, Stack, TextField, Button,
  FormControlLabel, Switch, Checkbox, Select, MenuItem, FormControl,
  InputLabel, Grid, Avatar, IconButton, Alert, CircularProgress,
  Divider, Chip, Dialog, DialogTitle, DialogContent, DialogActions,
  ToggleButton, ToggleButtonGroup
} from "@mui/material";
import PhotoCamera from "@mui/icons-material/PhotoCamera";
import Delete from "@mui/icons-material/Delete";
import StarIcon from "@mui/icons-material/Star";
import AddIcon from "@mui/icons-material/Add";
import api from "../api/client";

// ── Types ────────────────────────────────────────────────────────────────────
type VehicleFeatures = {
  adaptiveCruiseControl: boolean; allWheelDrive: boolean; backupCamera: boolean;
  blindSpotWarning: boolean; brakeAssist: boolean; laneDepartureWarning: boolean;
  laneKeepingAssist: boolean; androidAuto: boolean; appleCarPlay: boolean;
  bluetooth: boolean; usbCharger: boolean; usbInput: boolean;
  gps: boolean; keylessEntry: boolean; tollPass: boolean;
  heatedSeats: boolean; sunroof: boolean; customFeatures: string[];
};

type VehicleForm = {
  make: string; model: string; year: number | ""; plate: string;
  status: string; location: string; description: string;
  transmission: string; fuelType: string; mpg: number | ""; seats: number | "";
  minAge: number | ""; dailyRate: number | ""; weeklyRate: number | "";
  monthlyRate: number | ""; mileageType: string; milesPerDay: number | "";
  extraMileRate: number | ""; rideshareEligible: boolean;
  rideshareUnlimitedMiles: boolean; features: VehicleFeatures;
  noSmoking: boolean; petFriendly: boolean; noOffRoading: boolean;
  customRules: string[]; pickupLocationIds: string[];
  deliveryAvailable: boolean; deliveryRadiusMiles: number | ""; deliveryFee: number | "";
};

type PickupLocation = {
  id: string; name: string; address: string; latitude: number;
  longitude: number; isHomeBase: boolean; isDelivery: boolean;
  pickupFee: number; active: boolean; notes?: string;
};

const defaultFeatures: VehicleFeatures = {
  adaptiveCruiseControl: false, allWheelDrive: false, backupCamera: false,
  blindSpotWarning: false, brakeAssist: false, laneDepartureWarning: false,
  laneKeepingAssist: false, androidAuto: false, appleCarPlay: false,
  bluetooth: false, usbCharger: false, usbInput: false,
  gps: false, keylessEntry: false, tollPass: false,
  heatedSeats: false, sunroof: false, customFeatures: [],
};

const defaultForm: VehicleForm = {
  make: "", model: "", year: "", plate: "", status: "AVAILABLE",
  location: "Prosper, TX", description: "", transmission: "AUTOMATIC",
  fuelType: "REGULAR", mpg: "", seats: 5, minAge: 21,
  dailyRate: "", weeklyRate: "", monthlyRate: "",
  mileageType: "UNLIMITED", milesPerDay: "", extraMileRate: "",
  rideshareEligible: false, rideshareUnlimitedMiles: true,
  features: { ...defaultFeatures },
  noSmoking: true, petFriendly: false, noOffRoading: true,
  customRules: [], pickupLocationIds: [], deliveryAvailable: false,
  deliveryRadiusMiles: 15,
};

type Props = { vehicle?: any; onSaved?: () => void; mode?: "create" | "edit" };

// ── Feature checkbox groups ───────────────────────────────────────────────────
const FEATURE_GROUPS = [
  {
    label: "Safety", color: "error" as const,
    items: [
      { key: "adaptiveCruiseControl", label: "Adaptive Cruise Control" },
      { key: "allWheelDrive",         label: "All-Wheel Drive" },
      { key: "backupCamera",          label: "Backup Camera" },
      { key: "blindSpotWarning",      label: "Blind Spot Warning" },
      { key: "brakeAssist",           label: "Brake Assist" },
      { key: "laneDepartureWarning",  label: "Lane Departure Warning" },
      { key: "laneKeepingAssist",     label: "Lane Keeping Assist" },
    ],
  },
  {
    label: "Device Connectivity", color: "primary" as const,
    items: [
      { key: "androidAuto",  label: "Android Auto" },
      { key: "appleCarPlay", label: "Apple CarPlay" },
      { key: "bluetooth",    label: "Bluetooth" },
      { key: "usbCharger",   label: "USB Charger" },
      { key: "usbInput",     label: "USB Input" },
    ],
  },
  {
    label: "Convenience", color: "success" as const,
    items: [
      { key: "gps",          label: "GPS" },
      { key: "keylessEntry", label: "Keyless Entry" },
      { key: "tollPass",     label: "Toll Pass" },
      { key: "heatedSeats",  label: "Heated Seats" },
      { key: "sunroof",      label: "Sunroof" },
    ],
  },
];

// ── Main Component ────────────────────────────────────────────────────────────
const AdminVehicleEditor: React.FC<Props> = ({ vehicle, onSaved, mode = "create" }) => {
  const [tab, setTab]                     = useState(0);
  const [maintLogs,    setMaintLogs]    = useState<any[]>([]);
  const [maintLoading, setMaintLoading] = useState(false);
  const [maintOpen,    setMaintOpen]    = useState(false);
  const [maintForm,    setMaintForm]    = useState({
    serviceType: "OIL_CHANGE", description: "", mileageAtService: "",
    nextServiceMileage: "", cost: "", serviceProvider: "", notes: "",
    serviceDate: new Date().toISOString().substring(0,10),
    nextServiceDate: ""
  });
  const [form, setForm]                   = useState<VehicleForm>(defaultForm);
  const [mainFile, setMainFile]           = useState<File | null>(null);
  const [mainPreview, setMainPreview]     = useState<string>("");
  const [extraFiles, setExtraFiles]       = useState<File[]>([]);
  const [extraPreviews, setExtraPreviews] = useState<string[]>([]);
  const [locations, setLocations]         = useState<PickupLocation[]>([]);
  const [saving, setSaving]               = useState(false);
  const [error, setError]                 = useState<string | null>(null);
  const [success, setSuccess]             = useState<string | null>(null);
  const [newRule, setNewRule]             = useState("");
  const [newFeature, setNewFeature]       = useState("");
  const [globalFee, setGlobalFee]         = useState<number | "">("");
  const [feeUpdating, setFeeUpdating]     = useState(false);

  useEffect(() => {
    api.get("/api/vehicles/pickup-locations").then(res => {
      setLocations(Array.isArray(res.data) ? res.data : []);
    });
  }, []);

  useEffect(() => {
    if (vehicle) {
      setForm({
        ...defaultForm,
        ...vehicle,
        features: { ...defaultFeatures, ...(vehicle.features || {}) },
        dailyRate:  vehicle.dailyRate  ?? "",
        weeklyRate: vehicle.weeklyRate ?? "",
        monthlyRate: vehicle.monthlyRate ?? "",
        mpg:        vehicle.mpg   ?? "",
        seats:      vehicle.seats ?? 5,
        minAge:     vehicle.minAge ?? 21,
        year:       vehicle.year  ?? "",
        milesPerDay:     vehicle.milesPerDay     ?? "",
        extraMileRate:   vehicle.extraMileRate   ?? "",
        deliveryRadiusMiles: vehicle.deliveryRadiusMiles ?? 15,
        deliveryFee: vehicle.deliveryFee ?? "",
        customRules:     vehicle.customRules     ?? [],
        pickupLocationIds: vehicle.pickupLocationIds ?? [],
      });
      if (vehicle.imageUrl) setMainPreview(vehicle.imageUrl);
      if (vehicle.photoUrls) setExtraPreviews(vehicle.photoUrls);
    }
  }, [vehicle]);

  const setField = (key: keyof VehicleForm, val: any) =>
    setForm(f => ({ ...f, [key]: val }));

  const setFeature = (key: keyof VehicleFeatures, val: any) =>
    setForm(f => ({ ...f, features: { ...f.features, [key]: val } }));

  const onMainPhoto = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    if (!f) return;
    setMainFile(f);
    setMainPreview(URL.createObjectURL(f));
  };

  const onExtraPhotos = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(e.target.files || []).slice(0, 8);
    setExtraFiles(files);
    setExtraPreviews(files.map(f => URL.createObjectURL(f)));
  };

  const removeExtra = (i: number) => {
    const ef = [...extraFiles]; ef.splice(i, 1); setExtraFiles(ef);
    const ep = [...extraPreviews]; ep.splice(i, 1); setExtraPreviews(ep);
  };

  const toggleLocation = (id: string) => {
    const ids = form.pickupLocationIds;
    setField("pickupLocationIds", ids.includes(id) ? ids.filter(x => x !== id) : [...ids, id]);
  };

  const updateGlobalFee = async () => {
    if (!globalFee && globalFee !== 0) return;
    setFeeUpdating(true);
    try {
      await api.patch("/api/vehicles/pickup-locations/fee/all", { fee: globalFee });
      const res = await api.get("/api/vehicles/pickup-locations");
      setLocations(Array.isArray(res.data) ? res.data : []);
      setSuccess("Pickup fee updated for all non-home-base locations.");
    } catch {
      setError("Failed to update fees.");
    } finally { setFeeUpdating(false); }
  };

  const updateSingleFee = async (id: string, fee: number) => {
    try {
      await api.patch(`/api/vehicles/pickup-locations/${id}/fee`, { fee });
      setLocations(prev => prev.map(l => l.id === id ? { ...l, pickupFee: fee } : l));
    } catch { setError("Failed to update fee."); }
  };

  const handleSave = async () => {
    if (!form.make || !form.model || !form.year || !form.dailyRate) {
      setError("Make, model, year and daily rate are required."); return;
    }
    setSaving(true); setError(null); setSuccess(null);
    try {
      const payload = {
        ...form,
        year:        Number(form.year),
        dailyRate:   Number(form.dailyRate),
        weeklyRate:  form.weeklyRate  ? Number(form.weeklyRate)  : null,
        monthlyRate: form.monthlyRate ? Number(form.monthlyRate) : null,
        mpg:         form.mpg         ? Number(form.mpg)         : 0,
        seats:       Number(form.seats),
        minAge:      Number(form.minAge),
        milesPerDay:   form.milesPerDay   ? Number(form.milesPerDay)   : null,
        extraMileRate: form.extraMileRate ? Number(form.extraMileRate) : null,
        deliveryRadiusMiles: Number(form.deliveryRadiusMiles),
        deliveryFee: form.deliveryFee !== "" ? Number(form.deliveryFee) : null,
      };

      const fd = new FormData();
      fd.append("data", new Blob([JSON.stringify(payload)], { type: "application/json" }));
      if (mainFile)   fd.append("mainImage", mainFile);
      extraFiles.forEach(f => fd.append("images", f));

      if (mode === "edit" && vehicle?.id) {
        await api.put(`/api/vehicles/${vehicle.id}`, fd, {
          headers: { "Content-Type": "multipart/form-data" }
        });
        setSuccess("Vehicle updated successfully.");
      } else {
        await api.post("/api/vehicles", fd);
        setSuccess("Vehicle created successfully.");
        setForm(defaultForm);
        setMainFile(null); setMainPreview("");
        setExtraFiles([]); setExtraPreviews([]);
      }
      onSaved?.();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to save vehicle.");
    } finally { setSaving(false); }
  };

  const TABS = ["Basic Info", "Features", "Pricing & Mileage", "Photos", "Pickup Locations", "Maintenance"];

  React.useEffect(() => {
    if (tab === 5 && vehicle?.id) {
      setMaintLoading(true);
      api.get(`/api/vehicles/${vehicle.id}/maintenance`)
        .then(r => setMaintLogs(Array.isArray(r.data) ? r.data : []))
        .catch(() => setMaintLogs([]))
        .finally(() => setMaintLoading(false));
    }
  }, [tab, vehicle?.id]);

  return (
    <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
      {/* Tab header */}
      <Box sx={{ borderBottom: 1, borderColor: "divider", backgroundColor: "grey.50" }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable" scrollButtons="auto">
          {TABS.map(t => <Tab key={t} label={t} sx={{ textTransform: "none", fontWeight: 600 }} />)}
        </Tabs>
      </Box>

      <Box sx={{ p: 3 }}>
        {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
        {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

        {/* ── Tab 0: Basic Info ── */}
        {tab === 0 && (
          <Stack spacing={3}>
            <Typography variant="subtitle1" fontWeight={700}>Vehicle Details</Typography>
            <Grid container spacing={2}>
              <Grid item xs={12} sm={6}>
                <TextField label="Make" value={form.make} onChange={e => setField("make", e.target.value)} fullWidth required />
              </Grid>
              <Grid item xs={12} sm={6}>
                <TextField label="Model" value={form.model} onChange={e => setField("model", e.target.value)} fullWidth required />
              </Grid>
              <Grid item xs={6} sm={3}>
                <TextField label="Year" type="number" value={form.year} onChange={e => setField("year", e.target.value ? Number(e.target.value) : "")} fullWidth required />
              </Grid>
              <Grid item xs={6} sm={3}>
                <TextField label="License Plate" value={form.plate} onChange={e => setField("plate", e.target.value)} fullWidth />
              </Grid>
              <Grid item xs={6} sm={3}>
                <TextField label="Seats" type="number" value={form.seats} onChange={e => setField("seats", Number(e.target.value))} fullWidth />
              </Grid>
              <Grid item xs={6} sm={3}>
                <TextField label="Min. Driver Age" type="number" value={form.minAge} onChange={e => setField("minAge", Number(e.target.value))} fullWidth />
              </Grid>
              <Grid item xs={12} sm={4}>
                <FormControl fullWidth>
                  <InputLabel>Transmission</InputLabel>
                  <Select value={form.transmission} label="Transmission" onChange={e => setField("transmission", e.target.value)}>
                    <MenuItem value="AUTOMATIC">Automatic</MenuItem>
                    <MenuItem value="MANUAL">Manual</MenuItem>
                  </Select>
                </FormControl>
              </Grid>
              <Grid item xs={12} sm={4}>
                <FormControl fullWidth>
                  <InputLabel>Fuel Type</InputLabel>
                  <Select value={form.fuelType} label="Fuel Type" onChange={e => setField("fuelType", e.target.value)}>
                    <MenuItem value="REGULAR">Regular</MenuItem>
                    <MenuItem value="PREMIUM">Premium</MenuItem>
                    <MenuItem value="DIESEL">Diesel</MenuItem>
                    <MenuItem value="ELECTRIC">Electric</MenuItem>
                    <MenuItem value="HYBRID">Hybrid</MenuItem>
                  </Select>
                </FormControl>
              </Grid>
              <Grid item xs={12} sm={4}>
                <TextField label="MPG" type="number" value={form.mpg} onChange={e => setField("mpg", e.target.value ? Number(e.target.value) : "")} fullWidth />
              </Grid>
              <Grid item xs={12} sm={6}>
                <TextField label="Location / Depot" value={form.location} onChange={e => setField("location", e.target.value)} fullWidth />
              </Grid>
              <Grid item xs={12} sm={6}>
                <FormControl fullWidth>
                  <InputLabel>Status</InputLabel>
                  <Select value={form.status} label="Status" onChange={e => setField("status", e.target.value)}>
                    <MenuItem value="AVAILABLE">Available</MenuItem>
                    <MenuItem value="UNAVAILABLE">Unavailable</MenuItem>
                    <MenuItem value="MAINTENANCE">Maintenance</MenuItem>
                  </Select>
                </FormControl>
              </Grid>
              <Grid item xs={12}>
                <TextField
                  label="Description"
                  value={form.description}
                  onChange={e => setField("description", e.target.value)}
                  fullWidth multiline rows={3}
                  placeholder="Describe the vehicle, any special notes, what makes it great..."
                />
              </Grid>
            </Grid>

            <Divider />
            <Typography variant="subtitle1" fontWeight={700}>Rules of the Road</Typography>
            <Stack direction="row" spacing={2} flexWrap="wrap">
              <FormControlLabel control={<Switch checked={form.noSmoking} onChange={e => setField("noSmoking", e.target.checked)} />} label="No Smoking ($150 fine)" />
              <FormControlLabel control={<Switch checked={form.petFriendly} onChange={e => setField("petFriendly", e.target.checked)} />} label="Pet Friendly" />
              <FormControlLabel control={<Switch checked={form.noOffRoading} onChange={e => setField("noOffRoading", e.target.checked)} />} label="No Off-Roading" />
            </Stack>

            <Box>
              <Typography variant="subtitle2" mb={1}>Custom Rules</Typography>
              <Stack direction="row" spacing={1} mb={1}>
                <TextField size="small" placeholder="Add a rule..." value={newRule} onChange={e => setNewRule(e.target.value)}
                  onKeyDown={e => { if (e.key === "Enter" && newRule.trim()) { setField("customRules", [...form.customRules, newRule.trim()]); setNewRule(""); }}} sx={{ flex: 1 }} />
                <Button variant="outlined" size="small" startIcon={<AddIcon />}
                  onClick={() => { if (newRule.trim()) { setField("customRules", [...form.customRules, newRule.trim()]); setNewRule(""); }}}
                  sx={{ textTransform: "none" }}>Add</Button>
              </Stack>
              <Stack direction="row" spacing={1} flexWrap="wrap">
                {form.customRules.map((r, i) => (
                  <Chip key={i} label={r} onDelete={() => setField("customRules", form.customRules.filter((_, j) => j !== i))} size="small" />
                ))}
              </Stack>
            </Box>
          </Stack>
        )}

        {/* ── Tab 1: Features ── */}
        {tab === 1 && (
          <Stack spacing={3}>
            {FEATURE_GROUPS.map(group => (
              <Box key={group.label}>
                <Stack direction="row" alignItems="center" spacing={1} mb={1.5}>
                  <Chip label={group.label} color={group.color} size="small" sx={{ fontWeight: 700 }} />
                </Stack>
                <Grid container>
                  {group.items.map(item => (
                    <Grid item xs={12} sm={6} md={4} key={item.key}>
                      <FormControlLabel
                        control={
                          <Checkbox
                            checked={(form.features as any)[item.key] ?? false}
                            onChange={e => setFeature(item.key as any, e.target.checked)}
                          />
                        }
                        label={item.label}
                      />
                    </Grid>
                  ))}
                </Grid>
              </Box>
            ))}

            <Divider />
            <Box>
              <Typography variant="subtitle2" mb={1}>Custom Features</Typography>
              <Stack direction="row" spacing={1} mb={1}>
                <TextField size="small" placeholder="e.g. 360-degree camera" value={newFeature}
                  onChange={e => setNewFeature(e.target.value)}
                  onKeyDown={e => {
                    if (e.key === "Enter" && newFeature.trim()) {
                      setFeature("customFeatures", [...(form.features.customFeatures || []), newFeature.trim()]);
                      setNewFeature("");
                    }
                  }} sx={{ flex: 1 }} />
                <Button variant="outlined" size="small" startIcon={<AddIcon />}
                  onClick={() => { if (newFeature.trim()) { setFeature("customFeatures", [...(form.features.customFeatures || []), newFeature.trim()]); setNewFeature(""); }}}
                  sx={{ textTransform: "none" }}>Add</Button>
              </Stack>
              <Stack direction="row" spacing={1} flexWrap="wrap">
                {(form.features.customFeatures || []).map((f, i) => (
                  <Chip key={i} label={f} onDelete={() => setFeature("customFeatures", form.features.customFeatures.filter((_, j) => j !== i))} size="small" color="info" />
                ))}
              </Stack>
            </Box>
          </Stack>
        )}

        {/* ── Tab 2: Pricing & Mileage ── */}
        {tab === 2 && (
          <Stack spacing={3}>
            <Typography variant="subtitle1" fontWeight={700}>Pricing Tiers</Typography>
            <Grid container spacing={2}>
              <Grid item xs={12} sm={4}>
                <TextField label="Daily Rate ($) *" type="number" value={form.dailyRate}
                  onChange={e => setField("dailyRate", e.target.value ? Number(e.target.value) : "")} fullWidth required />
              </Grid>
              <Grid item xs={12} sm={4}>
                <TextField label="Weekly Rate ($)" type="number" value={form.weeklyRate}
                  onChange={e => setField("weeklyRate", e.target.value ? Number(e.target.value) : "")} fullWidth
                  helperText="Leave blank to disable weekly pricing" />
              </Grid>
              <Grid item xs={12} sm={4}>
                <TextField label="Monthly Rate ($)" type="number" value={form.monthlyRate}
                  onChange={e => setField("monthlyRate", e.target.value ? Number(e.target.value) : "")} fullWidth
                  helperText="Leave blank to disable monthly pricing" />
              </Grid>
              <Grid item xs={12} sm={4}>
                <TextField label="Delivery Fee ($)" type="number" value={form.deliveryFee}
                  onChange={e => setField("deliveryFee", e.target.value ? Number(e.target.value) : "")} fullWidth
                  helperText="Fee for delivery to non-home locations (e.g. 75)" />
              </Grid>
            </Grid>

            <Divider />
            <Typography variant="subtitle1" fontWeight={700}>Mileage Policy</Typography>
            <ToggleButtonGroup value={form.mileageType} exclusive
              onChange={(_, v) => { if (v) setField("mileageType", v); }} size="small">
              <ToggleButton value="UNLIMITED">Unlimited Miles</ToggleButton>
              <ToggleButton value="LIMITED">Limited Miles Per Day</ToggleButton>
            </ToggleButtonGroup>

            {form.mileageType === "LIMITED" && (
              <Grid container spacing={2}>
                <Grid item xs={6}>
                  <TextField label="Miles Per Day" type="number" value={form.milesPerDay}
                    onChange={e => setField("milesPerDay", e.target.value ? Number(e.target.value) : "")} fullWidth />
                </Grid>
                <Grid item xs={6}>
                  <TextField label="Extra Mile Rate ($/mi)" type="number" value={form.extraMileRate}
                    onChange={e => setField("extraMileRate", e.target.value ? Number(e.target.value) : "")} fullWidth />
                </Grid>
              </Grid>
            )}

            <Divider />
            <Typography variant="subtitle1" fontWeight={700}>Rideshare</Typography>
            <FormControlLabel control={<Switch checked={form.rideshareEligible} onChange={e => setField("rideshareEligible", e.target.checked)} />}
              label="Eligible for Uber / Lyft / DoorDash" />
            {form.rideshareEligible && (
              <FormControlLabel control={<Switch checked={form.rideshareUnlimitedMiles} onChange={e => setField("rideshareUnlimitedMiles", e.target.checked)} />}
                label="Rideshare bookings include unlimited miles" sx={{ ml: 2 }} />
            )}
          </Stack>
        )}

        {/* ── Tab 3: Photos ── */}
        {tab === 3 && (
          <Stack spacing={3}>
            {/* Main photo */}
            <Box>
              <Stack direction="row" alignItems="center" spacing={1} mb={1.5}>
                <StarIcon color="warning" fontSize="small" />
                <Typography variant="subtitle1" fontWeight={700}>Main Photo</Typography>
                <Chip label="Displayed on listing card" size="small" color="warning" variant="outlined" />
              </Stack>
              <Stack direction="row" spacing={2} alignItems="center">
                {mainPreview ? (
                  <Box sx={{ position: "relative" }}>
                    <Avatar variant="rounded" src={mainPreview} sx={{ width: 160, height: 120, borderRadius: 2 }} />
                    <IconButton size="small" onClick={() => { setMainFile(null); setMainPreview(""); }}
                      sx={{ position: "absolute", top: 4, right: 4, backgroundColor: "rgba(0,0,0,0.6)", color: "white", "&:hover": { backgroundColor: "rgba(0,0,0,0.8)" } }}>
                      <Delete fontSize="small" />
                    </IconButton>
                  </Box>
                ) : (
                  <Box sx={{ width: 160, height: 120, border: "2px dashed", borderColor: "divider",
                    borderRadius: 2, display: "flex", alignItems: "center", justifyContent: "center" }}>
                    <Typography variant="caption" color="text.secondary">No main photo</Typography>
                  </Box>
                )}
                <label htmlFor="main-photo-input">
                  <input id="main-photo-input" type="file" accept="image/*" style={{ display: "none" }} onChange={onMainPhoto} />
                  <Button component="span" variant="outlined" startIcon={<PhotoCamera />} sx={{ textTransform: "none" }}>
                    {mainPreview ? "Replace Main Photo" : "Upload Main Photo"}
                  </Button>
                </label>
              </Stack>
            </Box>

            <Divider />

            {/* Extra photos */}
            <Box>
              <Typography variant="subtitle1" fontWeight={700} mb={1.5}>Additional Photos (up to 8)</Typography>
              <label htmlFor="extra-photos-input">
                <input id="extra-photos-input" type="file" accept="image/*" multiple style={{ display: "none" }} onChange={onExtraPhotos} />
                <Button component="span" variant="outlined" startIcon={<PhotoCamera />} sx={{ textTransform: "none", mb: 2 }}>
                  Select Photos ({extraPreviews.length} selected)
                </Button>
              </label>
              <Stack direction="row" spacing={1} flexWrap="wrap">
                {extraPreviews.map((src, i) => (
                  <Box key={i} sx={{ position: "relative", mb: 1 }}>
                    <Avatar variant="rounded" src={src} sx={{ width: 120, height: 90, borderRadius: 2 }} />
                    <IconButton size="small" onClick={() => removeExtra(i)}
                      sx={{ position: "absolute", top: 2, right: 2, backgroundColor: "rgba(0,0,0,0.6)", color: "white", width: 22, height: 22,
                        "&:hover": { backgroundColor: "rgba(0,0,0,0.8)" } }}>
                      <Delete sx={{ fontSize: 14 }} />
                    </IconButton>
                  </Box>
                ))}
              </Stack>
            </Box>
          </Stack>
        )}

        {/* ── Tab 4: Pickup Locations ── */}
        {tab === 4 && (
          <Stack spacing={3}>
            {/* Global fee setting */}
            <Paper variant="outlined" sx={{ p: 2, borderRadius: 2, backgroundColor: "warning.50", borderColor: "warning.200" }}>
              <Typography variant="subtitle2" fontWeight={700} mb={1}>
                Global Pickup Fee Setting
              </Typography>
              <Typography variant="body2" color="text.secondary" mb={1.5}>
                Set a single fee for <strong>all</strong> non-home-base pickup locations at once.
                Home base (900 S Preston Rd, Prosper) is always free.
              </Typography>
              <Stack direction="row" spacing={2} alignItems="center">
                <TextField
                  label="Fee ($)"
                  type="number"
                  size="small"
                  value={globalFee}
                  onChange={e => setGlobalFee(e.target.value ? Number(e.target.value) : "")}
                  sx={{ width: 140 }}
                  inputProps={{ min: 0, step: 5 }}
                />
                <Button variant="contained" color="warning" onClick={updateGlobalFee}
                  disabled={feeUpdating || globalFee === ""}
                  sx={{ textTransform: "none", fontWeight: 600 }}>
                  {feeUpdating ? <CircularProgress size={18} color="inherit" /> : "Apply to All"}
                </Button>
              </Stack>
            </Paper>

            {/* Individual location list */}
            <Typography variant="subtitle1" fontWeight={700}>
              Available Pickup Locations
            </Typography>
            <Typography variant="body2" color="text.secondary">
              Select which locations are available for this vehicle. Set individual fees per location.
            </Typography>

            <Stack spacing={1.5}>
              {locations.map(loc => (
                <Paper key={loc.id} variant="outlined" sx={{
                  p: 2, borderRadius: 2,
                  borderColor: form.pickupLocationIds.includes(loc.id) ? "primary.main" : "divider",
                  backgroundColor: loc.isHomeBase ? "success.50" : form.pickupLocationIds.includes(loc.id) ? "primary.50" : "white",
                }}>
                  <Stack direction={{ xs: "column", sm: "row" }} justifyContent="space-between" alignItems={{ xs: "flex-start", sm: "center" }} spacing={1}>
                    <FormControlLabel
                      control={
                        <Checkbox
                          checked={form.pickupLocationIds.includes(loc.id)}
                          onChange={() => toggleLocation(loc.id)}
                        />
                      }
                      label={
                        <Box>
                          <Stack direction="row" alignItems="center" spacing={1}>
                            <Typography variant="body2" fontWeight={600}>{loc.name}</Typography>
                            {loc.isHomeBase && <Chip label="Home Base · Free" size="small" color="success" sx={{ fontSize: "0.65rem" }} />}
                            {loc.isDelivery && <Chip label={`Delivery ≤${loc.deliveryRadius}mi`} size="small" color="info" sx={{ fontSize: "0.65rem" }} />}
                          </Stack>
                          <Typography variant="caption" color="text.secondary">{loc.address}</Typography>
                        </Box>
                      }
                    />
                    {!loc.isHomeBase && (
                      <Stack direction="row" alignItems="center" spacing={1}>
                        <TextField
                          label="Fee ($)"
                          type="number"
                          size="small"
                          defaultValue={loc.pickupFee}
                          onBlur={e => updateSingleFee(loc.id, Number(e.target.value))}
                          sx={{ width: 100 }}
                          inputProps={{ min: 0, step: 5 }}
                        />
                      </Stack>
                    )}
                  </Stack>
                </Paper>
              ))}
            </Stack>
          </Stack>
        )}

        {/* ── Tab 5: Maintenance Log ── */}
        {tab === 5 && (
          <Stack spacing={2}>
            <Stack direction="row" justifyContent="space-between" alignItems="center">
              <Typography variant="subtitle1" fontWeight={700}>Maintenance Log</Typography>
              <Button variant="contained" size="small" onClick={() => setMaintOpen(true)}
                sx={{ textTransform: "none", fontWeight: 600 }}>
                + Log Service
              </Button>
            </Stack>

            {maintLoading ? <CircularProgress size={24} /> :
             maintLogs.length === 0 ? (
              <Alert severity="info">No maintenance records yet. Log your first service above.</Alert>
            ) : (
              <Stack spacing={1.5}>
                {maintLogs.map((log: any) => {
                  const serviceColors: any = {
                    OIL_CHANGE: "warning", TIRE_ROTATION: "info", BRAKES: "error",
                    INSPECTION: "success", REPAIR: "error", OTHER: "default"
                  };
                  return (
                    <Paper key={log.id} variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
                      <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                        <Box flex={1}>
                          <Stack direction="row" spacing={1} alignItems="center" mb={0.5}>
                            <Chip label={log.serviceType?.replace("_", " ")} size="small"
                              color={serviceColors[log.serviceType] || "default"} />
                            <Typography variant="body2" fontWeight={600}>{log.description}</Typography>
                          </Stack>
                          <Stack direction="row" spacing={2} flexWrap="wrap">
                            <Typography variant="caption" color="text.secondary">
                              📅 {log.serviceDate ? new Date(log.serviceDate).toLocaleDateString() : "N/A"}
                            </Typography>
                            <Typography variant="caption" color="text.secondary">
                              🔢 {log.mileageAtService?.toLocaleString()} mi
                            </Typography>
                            {log.nextServiceMileage > 0 && (
                              <Typography variant="caption" color="text.secondary">
                                ⏭ Next: {log.nextServiceMileage?.toLocaleString()} mi
                              </Typography>
                            )}
                            {log.cost > 0 && (
                              <Typography variant="caption" color="text.secondary">
                                💰 ${log.cost?.toFixed(2)}
                              </Typography>
                            )}
                            {log.serviceProvider && (
                              <Typography variant="caption" color="text.secondary">
                                🔧 {log.serviceProvider}
                              </Typography>
                            )}
                          </Stack>
                          {log.notes && (
                            <Typography variant="caption" color="text.secondary" display="block" mt={0.5}>
                              📝 {log.notes}
                            </Typography>
                          )}
                        </Box>
                        <Button size="small" color="error"
                          onClick={async () => {
                            await api.delete(`/api/vehicles/${vehicle?.id}/maintenance/${log.id}`);
                            setMaintLogs(maintLogs.filter((l: any) => l.id !== log.id));
                          }}
                          sx={{ textTransform: "none", fontSize: "0.75rem", minWidth: 0 }}>
                          Delete
                        </Button>
                      </Stack>
                    </Paper>
                  );
                })}
              </Stack>
            )}

            {/* Log Service Dialog */}
            <Dialog open={maintOpen} onClose={() => setMaintOpen(false)} maxWidth="sm" fullWidth>
              <DialogTitle fontWeight={700}>🔧 Log Maintenance Service</DialogTitle>
              <DialogContent>
                <Stack spacing={2} mt={1}>
                  <FormControl fullWidth size="small">
                    <InputLabel>Service Type</InputLabel>
                    <Select value={maintForm.serviceType} label="Service Type"
                      onChange={e => setMaintForm({...maintForm, serviceType: e.target.value})}>
                      <MenuItem value="OIL_CHANGE">Oil Change</MenuItem>
                      <MenuItem value="TIRE_ROTATION">Tire Rotation</MenuItem>
                      <MenuItem value="BRAKES">Brakes</MenuItem>
                      <MenuItem value="INSPECTION">Inspection</MenuItem>
                      <MenuItem value="REPAIR">Repair</MenuItem>
                      <MenuItem value="DETAIL">Detail/Cleaning</MenuItem>
                      <MenuItem value="OTHER">Other</MenuItem>
                    </Select>
                  </FormControl>
                  <TextField label="Description" fullWidth size="small"
                    value={maintForm.description}
                    onChange={e => setMaintForm({...maintForm, description: e.target.value})}
                    placeholder="e.g. Full synthetic oil change, 5 qts" />
                  <Stack direction="row" spacing={1.5}>
                    <TextField label="Mileage at Service" type="number" size="small" fullWidth
                      value={maintForm.mileageAtService}
                      onChange={e => setMaintForm({...maintForm, mileageAtService: e.target.value})}
                      placeholder="e.g. 45230" />
                    <TextField label="Next Service Mileage" type="number" size="small" fullWidth
                      value={maintForm.nextServiceMileage}
                      onChange={e => setMaintForm({...maintForm, nextServiceMileage: e.target.value})}
                      placeholder="e.g. 50230" />
                  </Stack>
                  <Stack direction="row" spacing={1.5}>
                    <TextField label="Service Date" type="date" size="small" fullWidth
                      value={maintForm.serviceDate}
                      onChange={e => setMaintForm({...maintForm, serviceDate: e.target.value})}
                      InputLabelProps={{ shrink: true }} />
                    <TextField label="Next Service Date" type="date" size="small" fullWidth
                      value={maintForm.nextServiceDate}
                      onChange={e => setMaintForm({...maintForm, nextServiceDate: e.target.value})}
                      InputLabelProps={{ shrink: true }} />
                  </Stack>
                  <Stack direction="row" spacing={1.5}>
                    <TextField label="Cost ($)" type="number" size="small" fullWidth
                      value={maintForm.cost}
                      onChange={e => setMaintForm({...maintForm, cost: e.target.value})} />
                    <TextField label="Service Provider" size="small" fullWidth
                      value={maintForm.serviceProvider}
                      onChange={e => setMaintForm({...maintForm, serviceProvider: e.target.value})}
                      placeholder="Shop name or In-house" />
                  </Stack>
                  <TextField label="Notes" multiline rows={2} fullWidth size="small"
                    value={maintForm.notes}
                    onChange={e => setMaintForm({...maintForm, notes: e.target.value})}
                    placeholder="Any additional notes..." />
                </Stack>
              </DialogContent>
              <DialogActions sx={{ px: 3, pb: 2 }}>
                <Button onClick={() => setMaintOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
                <Button variant="contained" sx={{ textTransform: "none", fontWeight: 700 }}
                  onClick={async () => {
                    try {
                      const payload = {
                        ...maintForm,
                        mileageAtService: parseInt(maintForm.mileageAtService) || 0,
                        nextServiceMileage: parseInt(maintForm.nextServiceMileage) || 0,
                        cost: parseFloat(maintForm.cost) || 0,
                        serviceDate: maintForm.serviceDate ? new Date(maintForm.serviceDate).toISOString() : new Date().toISOString(),
                        nextServiceDate: maintForm.nextServiceDate ? new Date(maintForm.nextServiceDate).toISOString() : undefined,
                      };
                      const res = await api.post(`/api/vehicles/${vehicle?.id}/maintenance`, payload);
                      setMaintLogs([res.data, ...maintLogs]);
                      setMaintOpen(false);
                      setMaintForm({ serviceType: "OIL_CHANGE", description: "", mileageAtService: "",
                        nextServiceMileage: "", cost: "", serviceProvider: "", notes: "",
                        serviceDate: new Date().toISOString().substring(0,10), nextServiceDate: "" });
                    } catch (e) { console.error("Failed to log maintenance", e); }
                  }}>
                  Save Service Record
                </Button>
              </DialogActions>
            </Dialog>
          </Stack>
        )}

        {/* Save button */}
        <Stack direction="row" spacing={2} mt={4}>
          <Button variant="contained" onClick={handleSave} disabled={saving}
            sx={{ textTransform: "none", fontWeight: 600, px: 4 }}>
            {saving ? <CircularProgress size={22} color="inherit" /> : mode === "edit" ? "Save Changes" : "Create Vehicle"}
          </Button>
          {mode === "create" && (
            <Button variant="outlined" onClick={() => { setForm(defaultForm); setMainFile(null); setMainPreview(""); setExtraFiles([]); setExtraPreviews([]); }}
              sx={{ textTransform: "none" }}>
              Reset
            </Button>
          )}
        </Stack>
      </Box>
    </Paper>
  );
};

export default AdminVehicleEditor;