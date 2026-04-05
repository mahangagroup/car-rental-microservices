import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField, Chip,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Dialog, DialogTitle, DialogContent, DialogActions, Alert,
  FormControlLabel, Switch, Select, MenuItem, FormControl, InputLabel,
  Divider, IconButton, Tooltip, CircularProgress
} from "@mui/material";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import BlockIcon from "@mui/icons-material/Block";
import AttachMoneyIcon from "@mui/icons-material/AttachMoney";
import DeleteIcon from "@mui/icons-material/Delete";
import AddIcon from "@mui/icons-material/Add";
import dayjs, { Dayjs } from "dayjs";
import api from "../api/client";

type Vehicle = {
  id: string;
  make: string;
  model: string;
  year: number;
  status: string;
  dailyRate: number;
  location: string;
};

type BlockedDate = {
  id: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  reason: string;
  createdAt: string;
};

type PriceOverride = {
  id: string;
  vehicleId: string;
  newDailyRate: number;
  permanent: boolean;
  startDate?: string;
  endDate?: string;
  note: string;
  createdAt: string;
};

const BLOCK_REASONS = ["MAINTENANCE", "RESERVED", "UNAVAILABLE", "OTHER"];

const AdminVehicleManagement: React.FC = () => {
  const [vehicles, setVehicles]               = useState<Vehicle[]>([]);
  const [selected, setSelected]               = useState<Vehicle | null>(null);
  const [blockedDates, setBlockedDates]       = useState<BlockedDate[]>([]);
  const [priceOverrides, setPriceOverrides]   = useState<PriceOverride[]>([]);
  const [loading, setLoading]                 = useState(false);

  // Block dialog
  const [blockOpen, setBlockOpen]             = useState(false);
  const [blockStart, setBlockStart]           = useState<Dayjs | null>(null);
  const [blockEnd, setBlockEnd]               = useState<Dayjs | null>(null);
  const [blockReason, setBlockReason]         = useState("MAINTENANCE");
  const [blockError, setBlockError]           = useState<string | null>(null);
  const [blockSaving, setBlockSaving]         = useState(false);

  // Price dialog
  const [priceOpen, setPriceOpen]             = useState(false);
  const [newRate, setNewRate]                 = useState<number | "">("");
  const [permanent, setPermanent]             = useState(false);
  const [priceStart, setPriceStart]           = useState<Dayjs | null>(null);
  const [priceEnd, setPriceEnd]               = useState<Dayjs | null>(null);
  const [priceNote, setPriceNote]             = useState("");
  const [priceError, setPriceError]           = useState<string | null>(null);
  const [priceSaving, setPriceSaving]         = useState(false);

  const [successMsg, setSuccessMsg]           = useState<string | null>(null);

  useEffect(() => {
    api.get("/api/vehicles").then(res => {
      const data = res.data;
      setVehicles(Array.isArray(data) ? data : (data.content ?? data.vehicles ?? []));
    });
  }, []);

  const selectVehicle = async (v: Vehicle) => {
    setSelected(v);
    setSuccessMsg(null);
    setLoading(true);
    try {
      const [blockedRes, priceRes] = await Promise.all([
        api.get(`/api/vehicles/${v.id}/blocked-dates`),
        api.get(`/api/vehicles/${v.id}/price-overrides`),
      ]);
      setBlockedDates(Array.isArray(blockedRes.data) ? blockedRes.data : []);
      setPriceOverrides(Array.isArray(priceRes.data) ? priceRes.data : []);
    } finally {
      setLoading(false);
    }
  };

  // --- Block dates ---
  const saveBlock = async () => {
    if (!selected || !blockStart || !blockEnd) {
      setBlockError("Start and end dates are required.");
      return;
    }
    setBlockSaving(true);
    setBlockError(null);
    try {
      const res = await api.post(`/api/vehicles/${selected.id}/blocked-dates`, {
        startDate: blockStart.toISOString(),
        endDate:   blockEnd.toISOString(),
        reason:    blockReason,
      });
      setBlockedDates(prev => [...prev, res.data]);
      setBlockOpen(false);
      setBlockStart(null);
      setBlockEnd(null);
      setBlockReason("MAINTENANCE");
      setSuccessMsg("Dates blocked successfully.");
    } catch (err: any) {
      setBlockError(err?.response?.data?.error || "Failed to block dates.");
    } finally {
      setBlockSaving(false);
    }
  };

  const removeBlock = async (blockId: string) => {
    if (!selected) return;
    await api.delete(`/api/vehicles/${selected.id}/blocked-dates/${blockId}`);
    setBlockedDates(prev => prev.filter(b => b.id !== blockId));
    setSuccessMsg("Block removed.");
  };

  // --- Price overrides ---
  const savePrice = async () => {
    if (!selected || !newRate) {
      setPriceError("Daily rate is required.");
      return;
    }
    if (!permanent && (!priceStart || !priceEnd)) {
      setPriceError("Start and end dates are required for temporary overrides.");
      return;
    }
    setPriceSaving(true);
    setPriceError(null);
    try {
      const payload: any = {
        newDailyRate: Number(newRate),
        permanent,
        note: priceNote,
      };
      if (!permanent) {
        payload.startDate = priceStart!.toISOString();
        payload.endDate   = priceEnd!.toISOString();
      }
      const res = await api.post(`/api/vehicles/${selected.id}/price-overrides`, payload);
      setPriceOverrides(prev => [...prev, res.data]);
      if (permanent) {
        setSelected({ ...selected, dailyRate: Number(newRate) });
      }
      setPriceOpen(false);
      setNewRate("");
      setPermanent(false);
      setPriceStart(null);
      setPriceEnd(null);
      setPriceNote("");
      setSuccessMsg("Price override saved.");
    } catch (err: any) {
      setPriceError(err?.response?.data?.error || "Failed to save price override.");
    } finally {
      setPriceSaving(false);
    }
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
        <Typography variant="h6" fontWeight={700} mb={2}>Vehicle Management</Typography>

        <Stack direction={{ xs: "column", md: "row" }} spacing={3}>
          {/* Vehicle list */}
          <Paper sx={{ p: 2, width: { xs: "100%", md: 280 }, flexShrink: 0, borderRadius: 3 }}>
            <Typography variant="subtitle2" color="text.secondary" mb={1}>Select Vehicle</Typography>
            <Stack spacing={1}>
              {vehicles.map(v => (
                <Box
                  key={v.id}
                  onClick={() => selectVehicle(v)}
                  sx={{
                    p: 1.5,
                    borderRadius: 2,
                    cursor: "pointer",
                    border: "1px solid",
                    borderColor: selected?.id === v.id ? "primary.main" : "divider",
                    backgroundColor: selected?.id === v.id ? "primary.50" : "transparent",
                    "&:hover": { backgroundColor: "grey.50" },
                  }}
                >
                  <Typography variant="body2" fontWeight={600}>{v.make} {v.model}</Typography>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="caption" color="text.secondary">{v.year}</Typography>
                    <Chip
                      label={v.status}
                      size="small"
                      color={v.status === "AVAILABLE" ? "success" : "default"}
                      sx={{ fontSize: "0.65rem", height: 18 }}
                    />
                  </Stack>
                  <Typography variant="caption" color="primary.main" fontWeight={600}>
                    ${v.dailyRate}/day
                  </Typography>
                </Box>
              ))}
            </Stack>
          </Paper>

          {/* Detail panel */}
          {selected ? (
            <Box flex={1}>
              {successMsg && (
                <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMsg(null)}>
                  {successMsg}
                </Alert>
              )}

              <Paper sx={{ p: 3, mb: 3, borderRadius: 3 }}>
                <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
                  <Box>
                    <Typography variant="h6" fontWeight={700}>
                      {selected.make} {selected.model} ({selected.year})
                    </Typography>
                    <Typography variant="body2" color="text.secondary">
                      Base rate: ${selected.dailyRate}/day · {selected.location}
                    </Typography>
                  </Box>
                  <Stack direction="row" spacing={1}>
                    <Button
                      variant="outlined"
                      color="error"
                      startIcon={<BlockIcon />}
                      onClick={() => setBlockOpen(true)}
                      sx={{ textTransform: "none" }}
                    >
                      Block Dates
                    </Button>
                    <Button
                      variant="outlined"
                      color="primary"
                      startIcon={<AttachMoneyIcon />}
                      onClick={() => setPriceOpen(true)}
                      sx={{ textTransform: "none" }}
                    >
                      Price Override
                    </Button>
                  </Stack>
                </Stack>

                <Divider sx={{ mb: 2 }} />

                {loading ? (
                  <Box display="flex" justifyContent="center" p={3}>
                    <CircularProgress />
                  </Box>
                ) : (
                  <Stack spacing={3}>
                    {/* Blocked Dates Table */}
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
                                  <TableCell>
                                    <Chip label={b.reason} size="small" color="error" variant="outlined" />
                                  </TableCell>
                                  <TableCell align="right">
                                    <Tooltip title="Remove block">
                                      <IconButton size="small" color="error" onClick={() => removeBlock(b.id)}>
                                        <DeleteIcon fontSize="small" />
                                      </IconButton>
                                    </Tooltip>
                                  </TableCell>
                                </TableRow>
                              ))}
                            </TableBody>
                          </Table>
                        </TableContainer>
                      )}
                    </Box>

                    {/* Price Overrides Table */}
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
                                    <Typography fontWeight={700} color="primary.main">
                                      ${p.newDailyRate}/day
                                    </Typography>
                                  </TableCell>
                                  <TableCell>
                                    <Chip
                                      label={p.permanent ? "Permanent" : "Temporary"}
                                      size="small"
                                      color={p.permanent ? "primary" : "warning"}
                                    />
                                  </TableCell>
                                  <TableCell>
                                    {p.permanent ? "—" : `${new Date(p.startDate!).toLocaleDateString()} → ${new Date(p.endDate!).toLocaleDateString()}`}
                                  </TableCell>
                                  <TableCell>{p.note || "—"}</TableCell>
                                  <TableCell align="right">
                                    <Tooltip title="Remove override">
                                      <IconButton size="small" color="error" onClick={() => removeOverride(p.id)}>
                                        <DeleteIcon fontSize="small" />
                                      </IconButton>
                                    </Tooltip>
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
            </Box>
          ) : (
            <Box flex={1} display="flex" alignItems="center" justifyContent="center">
              <Typography variant="body2" color="text.secondary">
                Select a vehicle to manage blocked dates and pricing.
              </Typography>
            </Box>
          )}
        </Stack>

        {/* Block Dates Dialog */}
        <Dialog open={blockOpen} onClose={() => setBlockOpen(false)} maxWidth="xs" fullWidth>
          <DialogTitle>Block Date Range</DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <FormControl fullWidth>
                <InputLabel>Reason</InputLabel>
                <Select value={blockReason} label="Reason" onChange={e => setBlockReason(e.target.value)}>
                  {BLOCK_REASONS.map(r => (
                    <MenuItem key={r} value={r}>{r}</MenuItem>
                  ))}
                </Select>
              </FormControl>
              <DatePicker
                label="Start Date"
                value={blockStart}
                onChange={setBlockStart}
                slotProps={{ textField: { fullWidth: true } }}
              />
              <DatePicker
                label="End Date"
                value={blockEnd}
                onChange={setBlockEnd}
                minDate={blockStart ?? undefined}
                slotProps={{ textField: { fullWidth: true } }}
              />
              {blockError && <Alert severity="error">{blockError}</Alert>}
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setBlockOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button
              variant="contained"
              color="error"
              onClick={saveBlock}
              disabled={blockSaving}
              sx={{ textTransform: "none" }}
            >
              {blockSaving ? <CircularProgress size={20} color="inherit" /> : "Block Dates"}
            </Button>
          </DialogActions>
        </Dialog>

        {/* Price Override Dialog */}
        <Dialog open={priceOpen} onClose={() => setPriceOpen(false)} maxWidth="xs" fullWidth>
          <DialogTitle>Set Price Override</DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <TextField
                label="New Daily Rate ($)"
                type="number"
                value={newRate}
                onChange={e => setNewRate(e.target.value ? Number(e.target.value) : "")}
                fullWidth
              />
              <FormControlLabel
                control={<Switch checked={permanent} onChange={e => setPermanent(e.target.checked)} />}
                label="Permanent price change"
              />
              {!permanent && (
                <>
                  <DatePicker
                    label="Start Date"
                    value={priceStart}
                    onChange={setPriceStart}
                    slotProps={{ textField: { fullWidth: true } }}
                  />
                  <DatePicker
                    label="End Date"
                    value={priceEnd}
                    onChange={setPriceEnd}
                    minDate={priceStart ?? undefined}
                    slotProps={{ textField: { fullWidth: true } }}
                  />
                </>
              )}
              <TextField
                label="Note (optional)"
                value={priceNote}
                onChange={e => setPriceNote(e.target.value)}
                fullWidth
              />
              {priceError && <Alert severity="error">{priceError}</Alert>}
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setPriceOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button
              variant="contained"
              onClick={savePrice}
              disabled={priceSaving}
              sx={{ textTransform: "none" }}
            >
              {priceSaving ? <CircularProgress size={20} color="inherit" /> : "Save Override"}
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </LocalizationProvider>
  );
};

export default AdminVehicleManagement;