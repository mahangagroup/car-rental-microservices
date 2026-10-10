import React, { useState } from "react";
import {
  Dialog, DialogTitle, DialogContent, DialogActions,
  Button, Stack, Typography, Alert, TextField,
  Divider, Box, Chip, CircularProgress
} from "@mui/material";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import ExtensionIcon from "@mui/icons-material/Extension";
import dayjs, { Dayjs } from "dayjs";
import api from "../api/client";

type Booking = {
  id: string;
  userId: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  status: string;
  rentalDays: number;
  dailyRate: number;
  totalPrice: number;
  taxAmount: number;
  grandTotal: number;
  extensions?: any[];
};

type Props = {
  booking: Booking | null;
  open: boolean;
  onClose: () => void;
  onUpdated: () => void;
};

const TAX_RATE = 8.25;

const AdminBookingExtend: React.FC<Props> = ({ booking, open, onClose, onUpdated }) => {
  const [newEndDate, setNewEndDate] = useState<Dayjs | null>(null);
  const [newEndTime, setNewEndTime] = useState<string>("");
  const [note, setNote]             = useState("");
  const [saving, setSaving]         = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [preview, setPreview]       = useState<{ days: number; cost: number; tax: number; total: number } | null>(null);

  // Pre-fill return time from booking's dropoff time
  React.useEffect(() => {
    if (booking?.endDate) {
      const t = booking.endDate ? dayjs(booking.endDate).format("HH:mm") : "18:00";
      setNewEndTime(t);
    }
  }, [booking]);

  const handleDateChange = (date: Dayjs | null) => {
    setNewEndDate(date);
    setError(null);
    if (!date || !booking) { setPreview(null); return; }
    const currentEnd = dayjs(booking.endDate).startOf("day");
    const newDate = date.startOf("day");
    if (!newDate.isAfter(currentEnd)) { setPreview(null); return; }
    const additionalDays = newDate.diff(currentEnd, "day");
    // Use customWeeklyRate if set, otherwise fall back to dailyRate
    const effectiveCost = (booking as any).customWeeklyRate > 0
      ? (booking as any).customWeeklyRate * (additionalDays / 7)
      : additionalDays * booking.dailyRate;
    const effectiveTax = (booking as any).customWeeklyRate > 0 ? 0 : effectiveCost * (TAX_RATE / 100);
    const cost  = Math.round(effectiveCost * 100) / 100;
    const tax   = Math.round(effectiveTax * 100) / 100;
    const total = Math.round((cost + tax) * 100) / 100;
    setPreview({ days: additionalDays, cost, tax, total });
  };

  const [showConfirm, setShowConfirm] = useState(false);

  const handleExtend = async () => {
    if (!booking || !newEndDate) return;
    setSaving(true); setError(null);
    try {
      // Combine date + time into ISO string
      const [hours, mins] = newEndTime.split(":").map(Number);
      const combinedEnd = newEndDate.hour(hours || 18).minute(mins || 0).second(0);
      await api.post(`/api/bookings/${booking.id}/extend`, {
        newEndDate: combinedEnd.toISOString(),
        note,
        sendSms: true,
      });
      setShowConfirm(false);
      onUpdated();
      onClose();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to extend booking.");
    } finally {
      setSaving(false);
    }
  };

  const handleClose = () => {
    setNewEndDate(null); setNewEndTime(""); setNote(""); setPreview(null); setError(null);
    onClose();
  };

  if (!booking) return null;

  const confirmDialog = showConfirm && preview ? (
    <Dialog open={showConfirm} onClose={() => setShowConfirm(false)} maxWidth="xs" fullWidth>
      <DialogTitle fontWeight={700}>Confirm Extension</DialogTitle>
      <DialogContent>
        <Stack spacing={1.5} mt={1}>
          <Box sx={{ background: "#f5f5f5", borderRadius: 2, p: 2 }}>
            <Typography variant="body2" color="text.secondary">Customer</Typography>
            <Typography fontWeight={600}>{booking.userId?.slice(-8).toUpperCase()}</Typography>
          </Box>
          <Box sx={{ background: "#f5f5f5", borderRadius: 2, p: 2 }}>
            <Typography variant="body2" color="text.secondary">New Return Date</Typography>
            <Typography fontWeight={600} color="primary.main">{newEndDate?.format("MMM D, YYYY")} at {newEndTime || "18:00"}</Typography>
          </Box>
          <Box sx={{ background: "#f5f5f5", borderRadius: 2, p: 2 }}>
            <Typography variant="body2" color="text.secondary">Extension Cost</Typography>
            <Typography fontWeight={700} fontSize={18} color="success.main">${preview.total.toFixed(2)}</Typography>
          </Box>
          <Alert severity="info" sx={{ py: 0.5 }}>
            Customer will receive an email + SMS with invoice link
          </Alert>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={() => setShowConfirm(false)} sx={{ textTransform: "none" }}>Cancel</Button>
        <Button variant="contained" onClick={handleExtend} disabled={saving}
          sx={{ textTransform: "none", fontWeight: 700 }}>
          {saving ? "Sending..." : "Confirm & Send Invoice"}
        </Button>
      </DialogActions>
    </Dialog>
  ) : null;

  return (
    <LocalizationProvider dateAdapter={AdapterDayjs}>
      <Dialog open={open} onClose={handleClose} maxWidth="xs" fullWidth>
        <DialogTitle>
          <Stack direction="row" alignItems="center" spacing={1}>
            <ExtensionIcon color="primary" />
            <Typography fontWeight={700}>Extend Trip</Typography>
          </Stack>
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            {/* Current booking info */}
            <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2 }}>
              <Typography variant="caption" color="text.secondary">Booking</Typography>
              <Typography variant="body2" fontWeight={600}>
                #{booking.id.slice(-8).toUpperCase()}
              </Typography>
              <Typography variant="caption" color="text.secondary" display="block">
                {dayjs(booking.startDate).format("MMM D")} → {dayjs(booking.endDate).format("MMM D, YYYY")}
                · {booking.rentalDays} days
              </Typography>
              <Stack direction="row" spacing={1} mt={0.5}>
                <Chip label={booking.status} size="small" color="success" sx={{ fontWeight: 600 }} />
                <Typography variant="caption" color="primary.main" fontWeight={700}>
                  {(booking as any).customWeeklyRate > 0 ? `$${(booking as any).customWeeklyRate.toFixed(2)}/week (custom)` : `$${booking.dailyRate}/day`}
                </Typography>
              </Stack>
            </Box>

            {/* Quick extend buttons */}
            <Box>
              <Typography variant="caption" color="text.secondary" fontWeight={600} mb={1} display="block">
                Quick Extend
              </Typography>
              <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                {[1, 2, 3, 7, 14].map(days => (
                  <Button key={days} size="small"
                    variant={days === 7 ? "contained" : "outlined"}
                    color={days === 7 ? "success" : "primary"}
                    onClick={() => handleDateChange(dayjs(booking.endDate).add(days, "day"))}
                    sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.75rem",
                      fontWeight: days === 7 ? 700 : 400 }}>
                    {days === 7 ? "⭐ +1 Week (Best Value)" : days === 14 ? "+2 Weeks" : `+${days} day${days > 1 ? "s" : ""}`}
                  </Button>
                ))}
              </Stack>
            </Box>

            <Stack direction="row" spacing={2}>
              <DatePicker
                label="New End Date"
                value={newEndDate}
                onChange={handleDateChange}
                minDate={dayjs(booking.endDate).add(1, "day")}
                slotProps={{ textField: { fullWidth: true } }}
                sx={{ flex: 1 }}
              />
              <TextField
                label="Return Time"
                type="time"
                value={newEndTime}
                onChange={e => setNewEndTime(e.target.value)}
                InputLabelProps={{ shrink: true }}
                inputProps={{ step: 900 }}
                sx={{ width: 130 }}
                helperText="CST"
              />
            </Stack>

            {/* Extension cost preview */}
            {preview && (
              <Box sx={{ p: 2, backgroundColor: "primary.50", borderRadius: 2, border: "1px solid", borderColor: "primary.100" }}>
                <Typography variant="subtitle2" fontWeight={600} mb={1}>Extension Cost Preview</Typography>
                <Stack spacing={0.5}>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Additional Days</Typography>
                    <Typography variant="body2" fontWeight={600}>{preview.days} day{preview.days !== 1 ? "s" : ""}</Typography>
                  </Stack>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Trip Cost</Typography>
                    <Typography variant="body2">${preview.cost.toFixed(2)}</Typography>
                  </Stack>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Tax ({TAX_RATE}%)</Typography>
                    <Typography variant="body2">${preview.tax.toFixed(2)}</Typography>
                  </Stack>
                  <Divider />
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" fontWeight={700}>Extension Total</Typography>
                    <Typography variant="body2" fontWeight={700} color="primary.main">
                      ${preview.total.toFixed(2)}
                    </Typography>
                  </Stack>
                  <Alert severity="info" sx={{ py: 0.25, mt: 0.5 }}>
                    No additional deposit required for extensions.
                  </Alert>
                  {preview.days < 7 && booking.weeklyRate && (
                    <Alert severity="success" sx={{ py: 0.25, mt: 0.5 }}>
                      💡 Extend for a full week for ${(booking.weeklyRate).toFixed(2)} total
                      — save ${((preview.days < 7 ? (7 - preview.days) * booking.dailyRate * 0.15 : 0)).toFixed(2)} vs daily rate!
                    </Alert>
                  )}
                </Stack>
              </Box>
            )}

            <TextField
              label="Note (optional)"
              value={note}
              onChange={e => setNote(e.target.value)}
              fullWidth
              multiline
              rows={2}
              placeholder="e.g. Customer requested 3 extra days"
            />

            {error && <Alert severity="error">{error}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={handleClose} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button
            variant="contained"
            onClick={() => { if (!preview) return; setShowConfirm(true); }}
            disabled={saving || !newEndDate || !preview}
            sx={{ textTransform: "none", fontWeight: 600 }}
          >
            {saving ? <CircularProgress size={20} color="inherit" /> : "Extend Trip"}
          </Button>
        </DialogActions>
      </Dialog>
    {confirmDialog}
    </LocalizationProvider>
  );
};

export default AdminBookingExtend;