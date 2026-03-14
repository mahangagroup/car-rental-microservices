import React, { useState, useEffect } from "react";
import {
  Dialog, DialogTitle, DialogContent, DialogActions,
  Button, TextField, Stack, Typography, Alert
} from "@mui/material";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import dayjs, { Dayjs } from "dayjs";
import api from "../api/client";

type Props = {
  open: boolean;
  onClose: () => void;
  vehicleId: string;
  onBooked?: (bookingId: string) => void;
  dailyRate?: number;
};

const BookingDialog: React.FC<Props> = ({ open, onClose, vehicleId, onBooked, dailyRate }) => {
  const [start, setStart] = useState<Dayjs | null>(dayjs());
  const [end, setEnd] = useState<Dayjs | null>(dayjs().add(1, "day"));
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [estimate, setEstimate] = useState<any>(null);

  useEffect(() => {
    setError(null);
    setEstimate(null);
  }, [open]);

  const computeEstimate = async () => {
    if (!start || !end) return;
    if (!end.isAfter(start)) { 
      setError("End date must be after start date"); 
      return; 
    }
    setLoading(true); 
    setError(null);
    try {
      if (dailyRate) {
        const days = Math.max(1, end.diff(start, "day"));
        const base = dailyRate * days;
        const discount = days >= 30 ? 0.2 : days >= 7 ? 0.1 : 0.0;
        const total = base * (1 - discount);
        setEstimate({ 
          days, 
          basePrice: base, 
          discountPercent: discount * 100, 
          totalPrice: total 
        });
      } else {
        const res = await api.post("/api/bookings/price", { 
          vehicleId, 
          startDate: start.toISOString(), 
          endDate: end.toISOString() 
        });
        setEstimate(res.data);
      }
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to compute estimate");
    } finally { 
      setLoading(false); 
    }
  };

  const createBooking = async () => {
    if (!start || !end) return setError("Select start and end dates");
    setLoading(true); 
    setError(null);
    try {
      const payload = { 
        userId: "placeholder", 
        vehicleId, 
        startDate: start.toISOString(), 
        endDate: end.toISOString() 
      };
      const res = await api.post("/api/bookings", payload);
      onBooked?.(res.data.id || res.data._id || "");
      onClose();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to create booking");
    } finally { 
      setLoading(false); 
    }
  };

  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Book Vehicle</DialogTitle>
      <DialogContent>
        <Stack spacing={2} mt={1}>
          <DatePicker 
            label="Start date" 
            value={start} 
            onChange={(v) => setStart(v)}
          />
          <DatePicker 
            label="End date" 
            value={end} 
            onChange={(v) => setEnd(v)}
          />
          <Button 
            variant="outlined" 
            onClick={computeEstimate} 
            disabled={loading}
          >
            Calculate Price
          </Button>
          
          {estimate && (
            <Stack spacing={1} sx={{ p: 2, bgcolor: 'grey.100', borderRadius: 1 }}>
              <Typography variant="body2">
                <strong>Days:</strong> {estimate.days}
              </Typography>
              <Typography variant="body2">
                <strong>Base price:</strong> ${estimate.basePrice.toFixed(2)}
              </Typography>
              <Typography variant="body2">
                <strong>Discount:</strong> {estimate.discountPercent}%
              </Typography>
              <Typography variant="h6" color="primary">
                <strong>Total:</strong> ${estimate.totalPrice.toFixed(2)}
              </Typography>
            </Stack>
          )}
          
          {error && <Alert severity="error">{error}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button 
          variant="contained" 
          onClick={createBooking} 
          disabled={loading || !estimate}
        >
          Confirm Booking
        </Button>
      </DialogActions>
    </Dialog>
  );
};

export default BookingDialog;
