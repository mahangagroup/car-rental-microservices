import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Alert,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Dialog, DialogTitle, DialogContent, DialogActions,
  TextField, FormControl, InputLabel, Select, MenuItem,
  IconButton, Tooltip, CircularProgress, Divider, Switch,
  FormControlLabel
} from "@mui/material";
import AddIcon         from "@mui/icons-material/Add";
import DeleteIcon      from "@mui/icons-material/Delete";
import BlockIcon       from "@mui/icons-material/Block";
import LocalOfferIcon  from "@mui/icons-material/LocalOffer";
import ContentCopyIcon from "@mui/icons-material/ContentCopy";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import { DatePicker }  from "@mui/x-date-pickers/DatePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import dayjs, { Dayjs } from "dayjs";
import api from "../api/client";

type PromoCode = {
  id: string;
  code: string;
  description?: string;
  discountType: string;   // PERCENT | FIXED | FIXED_TOTAL
  discountValue: number;
  fixedTotal: number;
  active: boolean;
  maxUses: number;
  usedCount: number;
  expiresAt?: string;
  createdAt: string;
  notes?: string;
};

const DISCOUNT_TYPES = [
  { value: "PERCENT",     label: "Percentage off (e.g. 10%)" },
  { value: "FIXED",       label: "Fixed amount off (e.g. $20 off)" },
  { value: "FIXED_TOTAL", label: "Fixed total price (e.g. total = $303.50)" },
];

const AdminPromoCodes: React.FC = () => {
  const [codes, setCodes]           = useState<PromoCode[]>([]);
  const [loading, setLoading]       = useState(true);
  const [error, setError]           = useState<string | null>(null);
  const [success, setSuccess]       = useState<string | null>(null);
  const [copied, setCopied]         = useState<string | null>(null);

  // Create dialog
  const [createOpen, setCreateOpen] = useState(false);
  const [saving, setSaving]         = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  // Form state
  const [code, setCode]               = useState("");
  const [description, setDescription] = useState("");
  const [discountType, setDiscountType] = useState("PERCENT");
  const [discountValue, setDiscountValue] = useState<number | "">("");
  const [fixedTotal, setFixedTotal]   = useState<number | "">("");
  const [maxUses, setMaxUses]         = useState<number | "">(1);
  const [hasExpiry, setHasExpiry]     = useState(false);
  const [expiresAt, setExpiresAt]     = useState<Dayjs | null>(null);
  const [notes, setNotes]             = useState("");

  // Delete confirm
  const [deleteId, setDeleteId]       = useState<string | null>(null);
  const [deleting, setDeleting]       = useState(false);

  useEffect(() => { fetchCodes(); }, []);

  const fetchCodes = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/promo-codes");
      setCodes(Array.isArray(res.data) ? res.data : []);
    } catch {
      setError("Failed to load promo codes.");
    } finally {
      setLoading(false);
    }
  };

  const resetForm = () => {
    setCode(""); setDescription(""); setDiscountType("PERCENT");
    setDiscountValue(""); setFixedTotal(""); setMaxUses(1);
    setHasExpiry(false); setExpiresAt(null); setNotes("");
    setCreateError(null);
  };

  const openCreate = () => { resetForm(); setCreateOpen(true); };

  const handleCreate = async () => {
    if (!code.trim()) { setCreateError("Code is required."); return; }
    if (discountType !== "FIXED_TOTAL" && !discountValue) {
      setCreateError("Discount value is required."); return;
    }
    if (discountType === "FIXED_TOTAL" && !fixedTotal) {
      setCreateError("Fixed total amount is required."); return;
    }
    setSaving(true); setCreateError(null);
    try {
      const payload: any = {
        code:          code.toUpperCase().trim(),
        description,
        discountType,
        discountValue: discountType !== "FIXED_TOTAL" ? Number(discountValue) : 0,
        fixedTotal:    discountType === "FIXED_TOTAL"  ? Number(fixedTotal)    : 0,
        maxUses:       Number(maxUses) || 0,
        notes,
      };
      if (hasExpiry && expiresAt) {
        payload.expiresAt = expiresAt.endOf("day").toISOString();
      }
      await api.post("/api/promo-codes", payload);
      setSuccess(`Promo code "${code.toUpperCase()}" created!`);
      setCreateOpen(false);
      fetchCodes();
    } catch (e: any) {
      setCreateError(e?.response?.data?.error || "Failed to create promo code.");
    } finally {
      setSaving(false);
    }
  };

  const handleDeactivate = async (id: string, code: string) => {
    try {
      await api.patch(`/api/promo-codes/${id}/deactivate`);
      setSuccess(`Promo code "${code}" deactivated.`);
      fetchCodes();
    } catch {
      setError("Failed to deactivate promo code.");
    }
  };

  const handleDelete = async () => {
    if (!deleteId) return;
    setDeleting(true);
    try {
      await api.delete(`/api/promo-codes/${deleteId}`);
      setSuccess("Promo code deleted.");
      setDeleteId(null);
      fetchCodes();
    } catch {
      setError("Failed to delete promo code.");
    } finally {
      setDeleting(false);
    }
  };

  const copyCode = (c: string) => {
    navigator.clipboard.writeText(c);
    setCopied(c);
    setTimeout(() => setCopied(null), 2000);
  };

  const discountLabel = (p: PromoCode) => {
    if (p.fixedTotal > 0) return `Fixed: $${p.fixedTotal.toFixed(2)}`;
    if (p.discountType === "PERCENT") return `${p.discountValue}% off`;
    return `$${p.discountValue.toFixed(2)} off`;
  };

  const isExpired = (p: PromoCode) =>
    p.expiresAt ? new Date(p.expiresAt) < new Date() : false;

  const statusChip = (p: PromoCode) => {
    if (!p.active)             return <Chip label="Inactive"  size="small" color="default" />;
    if (isExpired(p))          return <Chip label="Expired"   size="small" color="error" />;
    if (p.maxUses > 0 && p.usedCount >= p.maxUses)
                               return <Chip label="Used up"   size="small" color="warning" />;
    return                            <Chip label="Active"    size="small" color="success" />;
  };

  // Stats
  const totalActive  = codes.filter(c => c.active && !isExpired(c) && (c.maxUses === 0 || c.usedCount < c.maxUses)).length;
  const totalUsed    = codes.reduce((sum, c) => sum + c.usedCount, 0);

  return (
    <LocalizationProvider dateAdapter={AdapterDayjs}>
      <Box>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
          <Box>
            <Typography variant="h6" fontWeight={700}>Promo Codes</Typography>
            <Typography variant="body2" color="text.secondary">
              Create and manage discount codes for customers
            </Typography>
          </Box>
          <Button variant="contained" startIcon={<AddIcon />} onClick={openCreate}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            Create Code
          </Button>
        </Stack>

        {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}
        {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

        {/* Stats */}
        <Stack direction="row" spacing={2} mb={3} flexWrap="wrap">
          {[
            { label: "Total Codes",    value: codes.length,  color: "primary.main" },
            { label: "Active",         value: totalActive,   color: "success.main" },
            { label: "Total Redeemed", value: totalUsed,     color: "warning.main" },
          ].map(s => (
            <Paper key={s.label} sx={{ px: 2.5, py: 1.5, borderRadius: 2, minWidth: 120 }}>
              <Typography variant="h5" fontWeight={700} color={s.color}>{s.value}</Typography>
              <Typography variant="caption" color="text.secondary">{s.label}</Typography>
            </Paper>
          ))}
        </Stack>

        {/* Codes table */}
        <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
          {loading ? (
            <Box p={4} display="flex" justifyContent="center"><CircularProgress /></Box>
          ) : codes.length === 0 ? (
            <Box p={4} textAlign="center">
              <LocalOfferIcon sx={{ fontSize: 48, color: "text.disabled", mb: 1 }} />
              <Typography color="text.secondary">No promo codes yet. Create one to get started.</Typography>
            </Box>
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead sx={{ backgroundColor: "grey.50" }}>
                  <TableRow>
                    <TableCell><strong>Code</strong></TableCell>
                    <TableCell><strong>Description</strong></TableCell>
                    <TableCell><strong>Discount</strong></TableCell>
                    <TableCell><strong>Uses</strong></TableCell>
                    <TableCell><strong>Expires</strong></TableCell>
                    <TableCell><strong>Status</strong></TableCell>
                    <TableCell align="right"><strong>Actions</strong></TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {codes.map(p => (
                    <TableRow key={p.id} hover>
                      <TableCell>
                        <Stack direction="row" alignItems="center" spacing={0.5}>
                          <Typography variant="body2" fontWeight={700}
                            sx={{ fontFamily: "monospace", fontSize: "0.85rem" }}>
                            {p.code}
                          </Typography>
                          <Tooltip title={copied === p.code ? "Copied!" : "Copy code"}>
                            <IconButton size="small" onClick={() => copyCode(p.code)}>
                              {copied === p.code
                                ? <CheckCircleIcon sx={{ fontSize: 14, color: "success.main" }} />
                                : <ContentCopyIcon sx={{ fontSize: 14 }} />}
                            </IconButton>
                          </Tooltip>
                        </Stack>
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2" color="text.secondary">
                          {p.description || "—"}
                        </Typography>
                        {p.notes && (
                          <Typography variant="caption" color="text.disabled">{p.notes}</Typography>
                        )}
                      </TableCell>
                      <TableCell>
                        <Chip label={discountLabel(p)} size="small"
                          color="primary" variant="outlined"
                          sx={{ fontWeight: 700, fontSize: "0.75rem" }} />
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2">
                          {p.usedCount} / {p.maxUses === 0 ? "∞" : p.maxUses}
                        </Typography>
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2" color={isExpired(p) ? "error.main" : "text.secondary"}>
                          {p.expiresAt ? dayjs(p.expiresAt).format("MMM D, YYYY") : "Never"}
                        </Typography>
                      </TableCell>
                      <TableCell>{statusChip(p)}</TableCell>
                      <TableCell align="right">
                        <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                          {p.active && !isExpired(p) && (
                            <Tooltip title="Deactivate">
                              <IconButton size="small" color="warning"
                                onClick={() => handleDeactivate(p.id, p.code)}>
                                <BlockIcon fontSize="small" />
                              </IconButton>
                            </Tooltip>
                          )}
                          <Tooltip title="Delete">
                            <IconButton size="small" color="error"
                              onClick={() => setDeleteId(p.id)}>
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

        {/* Create Dialog */}
        <Dialog open={createOpen} onClose={() => setCreateOpen(false)} maxWidth="sm" fullWidth>
          <DialogTitle fontWeight={700}>
            <Stack direction="row" alignItems="center" spacing={1}>
              <LocalOfferIcon color="primary" />
              <Typography fontWeight={700}>Create Promo Code</Typography>
            </Stack>
          </DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <TextField
                label="Promo Code *"
                value={code}
                onChange={e => setCode(e.target.value.toUpperCase().replace(/\s/g, ""))}
                fullWidth
                placeholder="e.g. MCR20, SUMMER25"
                inputProps={{ style: { fontFamily: "monospace", fontWeight: 700, fontSize: "1.1rem" } }}
                helperText="Letters and numbers only, no spaces"
              />

              <TextField
                label="Description (shown to customer)"
                value={description}
                onChange={e => setDescription(e.target.value)}
                fullWidth
                placeholder="e.g. 20% off your first rental"
              />

              <FormControl fullWidth>
                <InputLabel>Discount Type *</InputLabel>
                <Select value={discountType} label="Discount Type *"
                  onChange={e => { setDiscountType(e.target.value); setDiscountValue(""); setFixedTotal(""); }}>
                  {DISCOUNT_TYPES.map(t => (
                    <MenuItem key={t.value} value={t.value}>{t.label}</MenuItem>
                  ))}
                </Select>
              </FormControl>

              {discountType === "PERCENT" && (
                <TextField
                  label="Discount Percentage *"
                  type="number"
                  value={discountValue}
                  onChange={e => setDiscountValue(e.target.value ? Number(e.target.value) : "")}
                  fullWidth
                  InputProps={{ endAdornment: <Typography color="text.secondary">%</Typography> }}
                  inputProps={{ min: 1, max: 100 }}
                  helperText="e.g. 10 = 10% off the total"
                />
              )}

              {discountType === "FIXED" && (
                <TextField
                  label="Amount Off ($) *"
                  type="number"
                  value={discountValue}
                  onChange={e => setDiscountValue(e.target.value ? Number(e.target.value) : "")}
                  fullWidth
                  InputProps={{ startAdornment: <Typography color="text.secondary" sx={{ mr: 0.5 }}>$</Typography> }}
                  helperText="e.g. 20 = $20 off the total"
                />
              )}

              {discountType === "FIXED_TOTAL" && (
                <TextField
                  label="Fixed Total Price ($) *"
                  type="number"
                  value={fixedTotal}
                  onChange={e => setFixedTotal(e.target.value ? Number(e.target.value) : "")}
                  fullWidth
                  InputProps={{ startAdornment: <Typography color="text.secondary" sx={{ mr: 0.5 }}>$</Typography> }}
                  helperText="Customer pays exactly this amount regardless of calculated price"
                />
              )}

              <TextField
                label="Max Uses (0 = unlimited)"
                type="number"
                value={maxUses}
                onChange={e => setMaxUses(e.target.value ? Number(e.target.value) : "")}
                fullWidth
                inputProps={{ min: 0 }}
                helperText="Set to 1 for single-use codes"
              />

              <FormControlLabel
                control={<Switch checked={hasExpiry} onChange={e => setHasExpiry(e.target.checked)} />}
                label="Set expiry date"
              />

              {hasExpiry && (
                <DatePicker
                  label="Expires On"
                  value={expiresAt}
                  onChange={setExpiresAt}
                  minDate={dayjs()}
                  slotProps={{ textField: { fullWidth: true } }}
                />
              )}

              <TextField
                label="Internal Notes (admin only)"
                value={notes}
                onChange={e => setNotes(e.target.value)}
                fullWidth
                multiline
                rows={2}
                placeholder="e.g. Created for John Smith, May 2026 booking"
              />

              {createError && <Alert severity="error">{createError}</Alert>}
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={() => setCreateOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" onClick={handleCreate} disabled={saving}
              sx={{ textTransform: "none", fontWeight: 600 }}>
              {saving ? <CircularProgress size={20} color="inherit" /> : "Create Code"}
            </Button>
          </DialogActions>
        </Dialog>

        {/* Delete Confirm */}
        <Dialog open={!!deleteId} onClose={() => setDeleteId(null)} maxWidth="xs" fullWidth>
          <DialogTitle>Delete Promo Code</DialogTitle>
          <DialogContent>
            <Alert severity="warning">
              This will permanently delete the promo code. This cannot be undone.
            </Alert>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setDeleteId(null)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" color="error" onClick={handleDelete} disabled={deleting}
              sx={{ textTransform: "none" }}>
              {deleting ? <CircularProgress size={20} color="inherit" /> : "Delete"}
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </LocalizationProvider>
  );
};

export default AdminPromoCodes;
