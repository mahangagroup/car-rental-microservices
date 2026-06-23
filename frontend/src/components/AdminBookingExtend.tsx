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
  const [note, setNote]             = useState("");
  const [saving, setSaving]         = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [preview, setPreview]       = useState<{ days: number; cost: number; tax: number; total: number } | null>(null);

  const handleDateChange = (date: Dayjs | null) => {
    setNewEndDate(date);
    setError(null);
    if (!date || !booking) { setPreview(null); return; }
    const currentEnd = dayjs(booking.endDate).startOf("day");
    const newDate = date.startOf("day");
    if (!newDate.isAfter(currentEnd)) { setPreview(null); return; }
    const additionalDays = newDate.diff(currentEnd, "day");
    const cost  = additionalDays * booking.dailyRate;
    const tax   = cost * (TAX_RATE / 100);
    const total = cost + tax;
    setPreview({ days: additionalDays, cost, tax, total });
  };

  const handleExtend = async () => {
    if (!booking || !newEndDate) return;
    setSaving(true); setError(null);
    try {
      await api.post(`/api/bookings/${booking.id}/extend`, {
        newEndDate: newEndDate.toISOString(),
        note,
      });
      onUpdated();
      onClose();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to extend booking.");
    } finally {
      setSaving(false);
    }
  };

  const handleClose = () => {
    setNewEndDate(null); setNote(""); setPreview(null); setError(null);
    onClose();
  };

  if (!booking) return null;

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
                  ${booking.dailyRate}/day
                </Typography>
              </Stack>
            </Box>

            <DatePicker
              label="New End Date"
              value={newEndDate}
              onChange={handleDateChange}
              minDate={dayjs(booking.endDate).add(1, "day")}
              slotProps={{ textField: { fullWidth: true } }}
            />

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
            onClick={handleExtend}
            disabled={saving || !newEndDate || !preview}
            sx={{ textTransform: "none", fontWeight: 600 }}
          >
            {saving ? <CircularProgress size={20} color="inherit" /> : "Extend Trip"}
          </Button>
        </DialogActions>
      </Dialog>
    </LocalizationProvider>
  );
};

export default AdminBookingExtend;