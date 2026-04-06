import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField,
  IconButton, Alert, CircularProgress, Chip, Dialog,
  DialogTitle, DialogContent, DialogActions, FormControlLabel,
  Switch, Divider, Table, TableBody, TableCell, TableHead,
  TableRow, TableContainer, Tooltip
} from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import EditIcon from "@mui/icons-material/Edit";
import DeleteIcon from "@mui/icons-material/Delete";
import HomeIcon from "@mui/icons-material/Home";
import LocalShippingIcon from "@mui/icons-material/LocalShipping";
import LocationOnIcon from "@mui/icons-material/LocationOn";
import api from "../api/client";

type PickupLocation = {
  id: string; name: string; address: string;
  latitude: number; longitude: number;
  isHomeBase: boolean; isDelivery: boolean;
  deliveryRadius: number; pickupFee: number;
  active: boolean; notes?: string;
};

const emptyLocation: Omit<PickupLocation, "id"> = {
  name: "", address: "", latitude: 0, longitude: 0,
  isHomeBase: false, isDelivery: false, deliveryRadius: 0,
  pickupFee: 0, active: true, notes: "",
};

const AdminPickupLocations: React.FC = () => {
  const [locations, setLocations]   = useState<PickupLocation[]>([]);
  const [loading, setLoading]       = useState(true);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing]       = useState<PickupLocation | null>(null);
  const [form, setForm]             = useState(emptyLocation);
  const [saving, setSaving]         = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [success, setSuccess]       = useState<string | null>(null);
  const [globalFee, setGlobalFee]   = useState<number | "">("");
  const [feeLoading, setFeeLoading] = useState(false);
  const [deleteId, setDeleteId]     = useState<string | null>(null);

  useEffect(() => { fetchLocations(); }, []);

  const fetchLocations = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/vehicles/pickup-locations/all");
      setLocations(Array.isArray(res.data) ? res.data : []);
    } finally { setLoading(false); }
  };

  const openCreate = () => {
    setEditing(null);
    setForm(emptyLocation);
    setError(null);
    setDialogOpen(true);
  };

  const openEdit = (loc: PickupLocation) => {
    setEditing(loc);
    setForm({ ...loc });
    setError(null);
    setDialogOpen(true);
  };

  const handleSave = async () => {
    if (!form.name || !form.address) {
      setError("Name and address are required."); return;
    }
    setSaving(true); setError(null);
    try {
      if (editing) {
        await api.put(`/api/vehicles/pickup-locations/${editing.id}`, form);
        setSuccess("Location updated.");
      } else {
        await api.post("/api/vehicles/pickup-locations", form);
        setSuccess("Location added.");
      }
      setDialogOpen(false);
      fetchLocations();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to save location.");
    } finally { setSaving(false); }
  };

  const handleDelete = async (id: string) => {
    try {
      await api.delete(`/api/vehicles/pickup-locations/${id}`);
      setSuccess("Location deleted.");
      setDeleteId(null);
      fetchLocations();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Cannot delete this location.");
    }
  };

  const applyGlobalFee = async () => {
    if (globalFee === "") return;
    setFeeLoading(true);
    try {
      await api.patch("/api/vehicles/pickup-locations/fee/all", { fee: globalFee });
      setSuccess(`Fee of $${globalFee} applied to all non-home-base locations.`);
      fetchLocations();
    } catch { setError("Failed to update fees."); }
    finally { setFeeLoading(false); }
  };

  const geocodeAddress = async () => {
    if (!form.address) return;
    try {
      const res = await fetch(
        `https://nominatim.openstreetmap.org/search?format=json&q=${encodeURIComponent(form.address)}`
      );
      const data = await res.json();
      if (data.length > 0) {
        setForm(f => ({ ...f, latitude: parseFloat(data[0].lat), longitude: parseFloat(data[0].lon) }));
      }
    } catch { /* silently fail */ }
  };

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h6" fontWeight={700}>Pickup Locations</Typography>
          <Typography variant="body2" color="text.secondary">
            Manage where customers can pick up vehicles. Home base (Prosper) is always free.
          </Typography>
        </Box>
        <Button variant="contained" startIcon={<AddIcon />} onClick={openCreate}
          sx={{ textTransform: "none", fontWeight: 600 }}>
          Add Location
        </Button>
      </Stack>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Global fee */}
      <Paper variant="outlined" sx={{ p: 2, mb: 3, borderRadius: 2, backgroundColor: "warning.50", borderColor: "warning.300" }}>
        <Typography variant="subtitle2" fontWeight={700} mb={0.5}>
          Set Fee for All Non-Home-Base Locations
        </Typography>
        <Typography variant="caption" color="text.secondary" display="block" mb={1.5}>
          This updates every pickup location except 900 S Preston Rd, Prosper (home base).
        </Typography>
        <Stack direction="row" spacing={2} alignItems="center">
          <TextField label="Fee ($)" type="number" size="small" value={globalFee}
            onChange={e => setGlobalFee(e.target.value ? Number(e.target.value) : "")}
            sx={{ width: 120 }} inputProps={{ min: 0, step: 5 }} />
          <Button variant="contained" color="warning" onClick={applyGlobalFee}
            disabled={feeLoading || globalFee === ""} sx={{ textTransform: "none" }}>
            {feeLoading ? <CircularProgress size={18} color="inherit" /> : "Apply to All"}
          </Button>
        </Stack>
      </Paper>

      {/* Map embed */}
      <Paper sx={{ borderRadius: 2, overflow: "hidden", mb: 3, height: 300 }}>
        <iframe
          title="Pickup Locations Map"
          width="100%"
          height="300"
          style={{ border: 0 }}
          src={`https://www.openstreetmap.org/export/embed.html?bbox=-97.2,32.7,-96.7,33.4&layer=mapnik&marker=33.2368,-96.8034`}
        />
      </Paper>

      {/* Locations table */}
      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Name</strong></TableCell>
                  <TableCell><strong>Address</strong></TableCell>
                  <TableCell><strong>Type</strong></TableCell>
                  <TableCell><strong>Fee</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {locations.map(loc => (
                  <TableRow key={loc.id} hover>
                    <TableCell>
                      <Stack direction="row" alignItems="center" spacing={0.5}>
                        {loc.isHomeBase && <HomeIcon sx={{ fontSize: 16, color: "success.main" }} />}
                        {loc.isDelivery && <LocalShippingIcon sx={{ fontSize: 16, color: "info.main" }} />}
                        {!loc.isHomeBase && !loc.isDelivery && <LocationOnIcon sx={{ fontSize: 16, color: "text.secondary" }} />}
                        <Typography variant="body2" fontWeight={600}>{loc.name}</Typography>
                      </Stack>
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption" color="text.secondary">{loc.address}</Typography>
                    </TableCell>
                    <TableCell>
                      {loc.isHomeBase && <Chip label="Home Base" size="small" color="success" sx={{ fontSize: "0.65rem" }} />}
                      {loc.isDelivery && <Chip label={`Delivery ≤${loc.deliveryRadius}mi`} size="small" color="info" sx={{ fontSize: "0.65rem" }} />}
                      {!loc.isHomeBase && !loc.isDelivery && <Chip label="Pickup" size="small" variant="outlined" sx={{ fontSize: "0.65rem" }} />}
                    </TableCell>
                    <TableCell>
                      {loc.isHomeBase
                        ? <Chip label="Free" size="small" color="success" sx={{ fontSize: "0.65rem" }} />
                        : <Typography variant="body2" fontWeight={600} color="primary.main">${loc.pickupFee.toFixed(2)}</Typography>
                      }
                    </TableCell>
                    <TableCell>
                      <Chip label={loc.active ? "Active" : "Inactive"} size="small"
                        color={loc.active ? "success" : "default"} sx={{ fontSize: "0.65rem" }} />
                    </TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                        <Tooltip title="Edit">
                          <IconButton size="small" onClick={() => openEdit(loc)}><EditIcon fontSize="small" /></IconButton>
                        </Tooltip>
                        {!loc.isHomeBase && (
                          <Tooltip title="Delete">
                            <IconButton size="small" color="error" onClick={() => setDeleteId(loc.id)}>
                              <DeleteIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        )}
                      </Stack>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      {/* Add/Edit Dialog */}
      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>{editing ? "Edit Location" : "Add Pickup Location"}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <TextField label="Location Name" value={form.name}
              onChange={e => setForm(f => ({ ...f, name: e.target.value }))} fullWidth required />
            <Stack direction="row" spacing={1}>
              <TextField label="Address" value={form.address}
                onChange={e => setForm(f => ({ ...f, address: e.target.value }))} fullWidth required />
              <Button variant="outlined" size="small" onClick={geocodeAddress}
                sx={{ textTransform: "none", whiteSpace: "nowrap", minWidth: 100 }}>
                Get Coords
              </Button>
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField label="Latitude" type="number" value={form.latitude}
                onChange={e => setForm(f => ({ ...f, latitude: Number(e.target.value) }))} fullWidth />
              <TextField label="Longitude" type="number" value={form.longitude}
                onChange={e => setForm(f => ({ ...f, longitude: Number(e.target.value) }))} fullWidth />
            </Stack>

            {!form.isHomeBase && (
              <TextField label="Pickup Fee ($)" type="number" value={form.pickupFee}
                onChange={e => setForm(f => ({ ...f, pickupFee: Number(e.target.value) }))}
                fullWidth helperText="Fee charged to customer for this pickup location" />
            )}

            <FormControlLabel
              control={<Switch checked={form.isDelivery} onChange={e => setForm(f => ({ ...f, isDelivery: e.target.checked }))} />}
              label="Delivery location (bring car to customer)" />
            {form.isDelivery && (
              <TextField label="Delivery Radius (miles)" type="number" value={form.deliveryRadius}
                onChange={e => setForm(f => ({ ...f, deliveryRadius: Number(e.target.value) }))} fullWidth />
            )}

            <FormControlLabel
              control={<Switch checked={form.active} onChange={e => setForm(f => ({ ...f, active: e.target.checked }))} />}
              label="Active (visible to customers)" />

            <TextField label="Notes (optional)" value={form.notes || ""}
              onChange={e => setForm(f => ({ ...f, notes: e.target.value }))}
              fullWidth multiline rows={2} />

            {error && <Alert severity="error">{error}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDialogOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={handleSave} disabled={saving} sx={{ textTransform: "none", fontWeight: 600 }}>
            {saving ? <CircularProgress size={20} color="inherit" /> : editing ? "Save Changes" : "Add Location"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Delete confirm */}
      <Dialog open={!!deleteId} onClose={() => setDeleteId(null)} maxWidth="xs" fullWidth>
        <DialogTitle>Delete Location</DialogTitle>
        <DialogContent>
          <Typography variant="body2">Are you sure you want to delete this pickup location? This cannot be undone.</Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDeleteId(null)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="error" onClick={() => deleteId && handleDelete(deleteId)}
            sx={{ textTransform: "none" }}>Delete</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminPickupLocations;