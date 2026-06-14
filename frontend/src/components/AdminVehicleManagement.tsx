import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Skeleton,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Dialog, DialogTitle, DialogContent, DialogActions, Alert,
  IconButton, Tooltip, Avatar, Divider
} from "@mui/material";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import EditIcon from "@mui/icons-material/Edit";
import DeleteIcon from "@mui/icons-material/Delete";
import BlockIcon from "@mui/icons-material/Block";
import AttachMoneyIcon from "@mui/icons-material/AttachMoney";
import AddIcon from "@mui/icons-material/Add";
import dayjs, { Dayjs } from "dayjs";
import {
  FormControl, InputLabel, Select, MenuItem, TextField,
  FormControlLabel, Switch, CircularProgress
} from "@mui/material";
import api from "../api/client";
import AdminVehicleEditor from "./AdminVehicleEditor";

type Vehicle = {
  id: string; make: string; model: string; year: number;
  status: string; dailyRate: number; weeklyRate?: number;
  monthlyRate?: number; location: string; imageUrl?: string;
  mileageType?: string; rideshareEligible?: boolean;
};

type BlockedDate = { id: string; startDate: string; endDate: string; reason: string; };
type PriceOverride = { id: string; newDailyRate: number; permanent: boolean; startDate?: string; endDate?: string; note: string; };

const BLOCK_REASONS = ["MAINTENANCE", "RESERVED", "UNAVAILABLE", "OTHER"];

const AdminVehicleManagement: React.FC = () => {
  const [vehicles, setVehicles]             = useState<Vehicle[]>([]);
  const [selected, setSelected]             = useState<Vehicle | null>(null);
  const [blockedDates, setBlockedDates]     = useState<BlockedDate[]>([]);
  const [priceOverrides, setPriceOverrides] = useState<PriceOverride[]>([]);
  const [loading, setLoading]               = useState(false);
  const [listLoading, setListLoading]       = useState(true);
  const [successMsg, setSuccessMsg]         = useState<string | null>(null);
  const [error, setError]                   = useState<string | null>(null);

  // Edit modal
  const [editOpen, setEditOpen]             = useState(false);
  const [editVehicle, setEditVehicle]       = useState<any>(null);

  // Delete confirm
  const [deleteId, setDeleteId]             = useState<string | null>(null);
  const [deleting, setDeleting]             = useState(false);

  // Block dialog
  const [blockOpen, setBlockOpen]           = useState(false);
  const [blockStart, setBlockStart]         = useState<Dayjs | null>(null);
  const [blockEnd, setBlockEnd]             = useState<Dayjs | null>(null);
  const [blockReason, setBlockReason]       = useState("MAINTENANCE");
  const [blockSaving, setBlockSaving]       = useState(false);
  const [blockError, setBlockError]         = useState<string | null>(null);

  // Price dialog
  const [priceOpen, setPriceOpen]           = useState(false);
  const [newRate, setNewRate]               = useState<number | "">("");
  const [newWeeklyRate, setNewWeeklyRate]   = useState<number | "">("");
  const [newMonthlyRate, setNewMonthlyRate] = useState<number | "">("");
  const [permanent, setPermanent]           = useState(false);
  const [priceStart, setPriceStart]         = useState<Dayjs | null>(null);
  const [priceEnd, setPriceEnd]             = useState<Dayjs | null>(null);
  const [priceNote, setPriceNote]           = useState("");
  const [priceSaving, setPriceSaving]       = useState(false);
  const [priceError, setPriceError]         = useState<string | null>(null);

  useEffect(() => {
    fetchVehicles();
  }, []);

  const fetchVehicles = async () => {
    setListLoading(true);
    try {
      const res = await api.get("/api/vehicles");
      const data = res.data;
      setVehicles(Array.isArray(data) ? data : (data.content ?? []));
    } finally { setListLoading(false); }
  };

  const selectVehicle = async (v: Vehicle) => {
    setSelected(v);
    setSuccessMsg(null);
    setError(null);
    setLoading(true);
    try {
      const [blockedRes, priceRes] = await Promise.all([
        api.get(`/api/vehicles/${v.id}/blocked-dates`),
        api.get(`/api/vehicles/${v.id}/price-overrides`),
      ]);
      setBlockedDates(Array.isArray(blockedRes.data) ? blockedRes.data : []);
      setPriceOverrides(Array.isArray(priceRes.data) ? priceRes.data : []);
    } finally { setLoading(false); }
  };

  const openEdit = async (v: Vehicle) => {
    // Fetch full vehicle data for the editor
    const res = await api.get(`/api/vehicles/${v.id}`);
    setEditVehicle(res.data);
    setEditOpen(true);
  };

  const handleDelete = async (id: string) => {
    setDeleting(true);
    try {
      await api.delete(`/api/vehicles/${id}`);
      setSuccessMsg("Vehicle deleted.");
      setDeleteId(null);
      setSelected(null);
      fetchVehicles();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to delete vehicle.");
    } finally { setDeleting(false); }
  };

  const saveBlock = async () => {
    if (!selected || !blockStart || !blockEnd) { setBlockError("Start and end dates required."); return; }
    setBlockSaving(true); setBlockError(null);
    try {
      const res = await api.post(`/api/vehicles/${selected.id}/blocked-dates`, {
        startDate: blockStart.toISOString(), endDate: blockEnd.toISOString(), reason: blockReason,
      });
      setBlockedDates(prev => [...prev, res.data]);
      setBlockOpen(false); setBlockStart(null); setBlockEnd(null);
      setSuccessMsg("Dates blocked.");
    } catch (err: any) {
      setBlockError(err?.response?.data?.error || "Failed to block dates.");
    } finally { setBlockSaving(false); }
  };

  const removeBlock = async (blockId: string) => {
    if (!selected) return;
    await api.delete(`/api/vehicles/${selected.id}/blocked-dates/${blockId}`);
    setBlockedDates(prev => prev.filter(b => b.id !== blockId));
    setSuccessMsg("Block removed.");
  };

  const savePrice = async () => {
    if (!selected || (!newRate && !newWeeklyRate && !newMonthlyRate)) { setPriceError("At least one rate required."); return; }
    if (!permanent && (!priceStart || !priceEnd)) { setPriceError("Dates required for temporary override."); return; }
    setPriceSaving(true); setPriceError(null);
    try {
      const payload: any = { permanent, note: priceNote };
      if (newRate) payload.newDailyRate = Number(newRate);
      if (newWeeklyRate) payload.newWeeklyRate = Number(newWeeklyRate);
      if (newMonthlyRate) payload.newMonthlyRate = Number(newMonthlyRate);
      if (!permanent) { payload.startDate = priceStart!.toISOString(); payload.endDate = priceEnd!.toISOString(); }
      const res = await api.post(`/api/vehicles/${selected.id}/price-overrides`, payload);
      setPriceOverrides(prev => [...prev, res.data]);
      if (permanent) setSelected({ ...selected,
        ...(newRate ? { dailyRate: Number(newRate) } : {}),
        ...(newWeeklyRate ? { weeklyRate: Number(newWeeklyRate) } : {}),
        ...(newMonthlyRate ? { monthlyRate: Number(newMonthlyRate) } : {}) });
      setPriceOpen(false); setNewRate(""); setNewWeeklyRate(""); setNewMonthlyRate(""); setPermanent(false);
      setPriceStart(null); setPriceEnd(null); setPriceNote("");
      setSuccessMsg("Price override saved.");
    } catch (err: any) {
      setPriceError(err?.response?.data?.error || "Failed to save override.");
    } finally { setPriceSaving(false); }
  };

  const removeOverride = async (overrideId: string) => {
    if (!selected) return;
    await api.delete(`/api/vehicles/${selected.id}/price-overrides/${overrideId}`);
    setPriceOverrides(prev => prev.filter(p => p.id !== overrideId));
    setSuccessMsg("Override removed.");
  };

  return (
    <LocalizationProvider dateAdapter={AdapterDayjs}>
      <Box>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
          <Typography variant="h6" fontWeight={700}>Vehicle Management</Typography>
        </Stack>

        {successMsg && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMsg(null)}>{successMsg}</Alert>}
        {error      && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

        {/* Vehicle list table */}
        <Paper sx={{ borderRadius: 3, overflow: "hidden", mb: 3 }}>
          {listLoading ? (
            <Box p={3}><Skeleton height={40} /><Skeleton height={40} /><Skeleton height={40} /></Box>
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead sx={{ backgroundColor: "grey.50" }}>
                  <TableRow>
                    <TableCell><strong>Photo</strong></TableCell>
                    <TableCell><strong>Vehicle</strong></TableCell>
                    <TableCell><strong>Status</strong></TableCell>
                    <TableCell><strong>Rate</strong></TableCell>
                    <TableCell><strong>Location</strong></TableCell>
                    <TableCell align="right"><strong>Actions</strong></TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {vehicles.map(v => (
                    <TableRow key={v.id} hover selected={selected?.id === v.id}
                      onClick={() => selectVehicle(v)} sx={{ cursor: "pointer" }}>
                      <TableCell>
                        <Avatar
                          variant="rounded"
                          src={v.imageUrl}
                          sx={{ width: 56, height: 42, borderRadius: 1 }}
                        >
                          {v.make[0]}
                        </Avatar>
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2" fontWeight={600}>{v.make} {v.model}</Typography>
                        <Typography variant="caption" color="text.secondary">{v.year}</Typography>
                      </TableCell>
                      <TableCell>
                        <Chip label={v.status} size="small"
                          color={v.status === "AVAILABLE" ? "success" : "default"}
                          sx={{ fontSize: "0.7rem" }} />
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2" fontWeight={600} color="primary.main">
                          ${Number(v.dailyRate).toFixed(0)}/day
                        </Typography>
                        {v.weeklyRate && (
                          <Typography variant="caption" color="text.secondary">
                            ${Number(v.weeklyRate).toFixed(0)}/wk
                          </Typography>
                        )}
                      </TableCell>
                      <TableCell>
                        <Typography variant="caption" color="text.secondary">{v.location}</Typography>
                      </TableCell>
                      <TableCell align="right" onClick={e => e.stopPropagation()}>
                        <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                          <Tooltip title="Edit vehicle">
                            <IconButton size="small" color="primary" onClick={() => openEdit(v)}>
                              <EditIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                          <Tooltip title="Delete vehicle">
                            <IconButton size="small" color="error" onClick={() => setDeleteId(v.id)}>
                              <DeleteIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        </Stack>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Paper>

        {/* Selected vehicle detail */}
        {selected && (
          <Paper sx={{ p: 3, borderRadius: 3 }}>
            <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
              <Box>
                <Typography variant="h6" fontWeight={700}>
                  {selected.make} {selected.model} ({selected.year})
                </Typography>
                <Typography variant="body2" color="text.secondary">
                  Base rate: ${Number(selected.dailyRate).toFixed(0)}/day · {selected.location}
                </Typography>
              </Box>
              <Stack direction="row" spacing={1}>
                <Button variant="outlined" color="primary" startIcon={<EditIcon />}
                  onClick={() => openEdit(selected)} sx={{ textTransform: "none" }}>
                  Edit Vehicle
                </Button>
                <Button variant="outlined" color="error" startIcon={<BlockIcon />}
                  onClick={() => setBlockOpen(true)} sx={{ textTransform: "none" }}>
                  Block Dates
                </Button>
                <Button variant="outlined" color="primary" startIcon={<AttachMoneyIcon />}
                  onClick={() => setPriceOpen(true)} sx={{ textTransform: "none" }}>
                  Price Override
                </Button>
              </Stack>
            </Stack>

            <Divider sx={{ mb: 2 }} />

            {loading ? (
              <Box display="flex" justifyContent="center" p={3}><CircularProgress /></Box>
            ) : (
              <Stack spacing={3}>
                {/* Blocked Dates */}
                <Box>
                  <Typography variant="subtitle2" fontWeight={600} mb={1}>
                    Blocked Date Ranges ({blockedDates.length})
                  </Typography>
                  {blockedDates.length === 0 ? (
                    <Typography variant="body2" color="text.secondary">No blocked dates.</Typography>
                  ) : (
                    <TableContainer>
                      <Table size="small">
                        <TableHead>
                          <TableRow>
                            <TableCell>Start</TableCell>
                            <TableCell>End</TableCell>
                            <TableCell>Reason</TableCell>
                            <TableCell align="right">Action</TableCell>
                          </TableRow>
                        </TableHead>
                        <TableBody>
                          {blockedDates.map(b => (
                            <TableRow key={b.id}>
                              <TableCell>{new Date(b.startDate).toLocaleDateString()}</TableCell>
                              <TableCell>{new Date(b.endDate).toLocaleDateString()}</TableCell>
                              <TableCell><Chip label={b.reason} size="small" color="error" variant="outlined" /></TableCell>
                              <TableCell align="right">
                                <IconButton size="small" color="error" onClick={() => removeBlock(b.id)}>
                                  <DeleteIcon fontSize="small" />
                                </IconButton>
                              </TableCell>
                            </TableRow>
                          ))}
                        </TableBody>
                      </Table>
                    </TableContainer>
                  )}
                </Box>

                {/* Price Overrides */}
                <Box>
                  <Typography variant="subtitle2" fontWeight={600} mb={1}>
                    Price Overrides ({priceOverrides.length})
                  </Typography>
                  {priceOverrides.length === 0 ? (
                    <Typography variant="body2" color="text.secondary">No price overrides.</Typography>
                  ) : (
                    <TableContainer>
                      <Table size="small">
                        <TableHead>
                          <TableRow>
                            <TableCell>Rate</TableCell>
                            <TableCell>Type</TableCell>
                            <TableCell>Period</TableCell>
                            <TableCell>Note</TableCell>
                            <TableCell align="right">Action</TableCell>
                          </TableRow>
                        </TableHead>
                        <TableBody>
                          {priceOverrides.map(p => (
                            <TableRow key={p.id}>
                              <TableCell>
                                <Typography fontWeight={700} color="primary.main">${p.newDailyRate}/day</Typography>
                              </TableCell>
                              <TableCell>
                                <Chip label={p.permanent ? "Permanent" : "Temporary"} size="small"
                                  color={p.permanent ? "primary" : "warning"} />
                              </TableCell>
                              <TableCell>
                                {p.permanent ? "—" : `${new Date(p.startDate!).toLocaleDateString()} → ${new Date(p.endDate!).toLocaleDateString()}`}
                              </TableCell>
                              <TableCell>{p.note || "—"}</TableCell>
                              <TableCell align="right">
                                <IconButton size="small" color="error" onClick={() => removeOverride(p.id)}>
                                  <DeleteIcon fontSize="small" />
                                </IconButton>
                              </TableCell>
                            </TableRow>
                          ))}
                        </TableBody>
                      </Table>
                    </TableContainer>
                  )}
                </Box>
              </Stack>
            )}
          </Paper>
        )}

        {/* Edit Vehicle Dialog */}
        <Dialog open={editOpen} onClose={() => setEditOpen(false)} maxWidth="lg" fullWidth>
          <DialogTitle>
            <Stack direction="row" justifyContent="space-between" alignItems="center">
              <Typography fontWeight={700}>
                Edit Vehicle — {editVehicle?.make} {editVehicle?.model} ({editVehicle?.year})
              </Typography>
              <IconButton onClick={() => setEditOpen(false)}><DeleteIcon /></IconButton>
            </Stack>
          </DialogTitle>
          <DialogContent sx={{ p: 0 }}>
            {editVehicle && (
              <AdminVehicleEditor
                vehicle={editVehicle}
                mode="edit"
                onSaved={() => {
                  setEditOpen(false);
                  fetchVehicles();
                  setSuccessMsg("Vehicle updated successfully.");
                }}
              />
            )}
          </DialogContent>
        </Dialog>

        {/* Delete confirm */}
        <Dialog open={!!deleteId} onClose={() => setDeleteId(null)} maxWidth="xs" fullWidth>
          <DialogTitle>Delete Vehicle</DialogTitle>
          <DialogContent>
            <Alert severity="warning" sx={{ mb: 1 }}>
              This will permanently delete the vehicle and all its data. This cannot be undone.
            </Alert>
            <Typography variant="body2">Are you sure you want to delete this vehicle?</Typography>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setDeleteId(null)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" color="error" onClick={() => deleteId && handleDelete(deleteId)}
              disabled={deleting} sx={{ textTransform: "none" }}>
              {deleting ? <CircularProgress size={20} color="inherit" /> : "Delete Vehicle"}
            </Button>
          </DialogActions>
        </Dialog>

        {/* Block Dates Dialog */}
        <Dialog open={blockOpen} onClose={() => setBlockOpen(false)} maxWidth="xs" fullWidth>
          <DialogTitle>Block Date Range</DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <FormControl fullWidth>
                <InputLabel>Reason</InputLabel>
                <Select value={blockReason} label="Reason" onChange={e => setBlockReason(e.target.value)}>
                  {BLOCK_REASONS.map(r => <MenuItem key={r} value={r}>{r}</MenuItem>)}
                </Select>
              </FormControl>
              <DatePicker label="Start Date" value={blockStart} onChange={setBlockStart}
                slotProps={{ textField: { fullWidth: true } }} />
              <DatePicker label="End Date" value={blockEnd} onChange={setBlockEnd}
                minDate={blockStart ?? undefined} slotProps={{ textField: { fullWidth: true } }} />
              {blockError && <Alert severity="error">{blockError}</Alert>}
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setBlockOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" color="error" onClick={saveBlock} disabled={blockSaving}
              sx={{ textTransform: "none" }}>
              {blockSaving ? <CircularProgress size={20} color="inherit" /> : "Block Dates"}
            </Button>
          </DialogActions>
        </Dialog>

        {/* Price Override Dialog */}
        <Dialog open={priceOpen} onClose={() => setPriceOpen(false)} maxWidth="xs" fullWidth>
          <DialogTitle>Set Price Override</DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <TextField label="New Daily Rate ($)" type="number" value={newRate}
                onChange={e => setNewRate(e.target.value ? Number(e.target.value) : "")} fullWidth />
              <TextField label="New Weekly Rate ($)" type="number" value={newWeeklyRate}
                onChange={e => setNewWeeklyRate(e.target.value ? Number(e.target.value) : "")} fullWidth
                helperText="Optional — leave blank to keep current" />
              <TextField label="New Monthly Rate ($)" type="number" value={newMonthlyRate}
                onChange={e => setNewMonthlyRate(e.target.value ? Number(e.target.value) : "")} fullWidth
                helperText="Optional — leave blank to keep current" />
              <FormControlLabel control={<Switch checked={permanent} onChange={e => setPermanent(e.target.checked)} />}
                label="Permanent price change" />
              {!permanent && (
                <>
                  <DatePicker label="Start Date" value={priceStart} onChange={setPriceStart}
                    slotProps={{ textField: { fullWidth: true } }} />
                  <DatePicker label="End Date" value={priceEnd} onChange={setPriceEnd}
                    minDate={priceStart ?? undefined} slotProps={{ textField: { fullWidth: true } }} />
                </>
              )}
              <TextField label="Note (optional)" value={priceNote}
                onChange={e => setPriceNote(e.target.value)} fullWidth />
              {priceError && <Alert severity="error">{priceError}</Alert>}
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setPriceOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" onClick={savePrice} disabled={priceSaving}
              sx={{ textTransform: "none" }}>
              {priceSaving ? <CircularProgress size={20} color="inherit" /> : "Save Override"}
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </LocalizationProvider>
  );
};

export default AdminVehicleManagement;