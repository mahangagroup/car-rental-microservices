import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, CircularProgress,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Alert, Dialog, DialogTitle, DialogContent, DialogActions, Tooltip, IconButton
} from "@mui/material";
import CheckIcon from "@mui/icons-material/Check";
import CloseIcon from "@mui/icons-material/Close";
import CancelIcon from "@mui/icons-material/Cancel";
import ExtensionIcon from "@mui/icons-material/Extension";
import EditIcon from "@mui/icons-material/Edit";
import api from "../api/client";
import AdminBookingExtend from "./AdminBookingExtend";

type Booking = {
  id: string;
  userId: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  status: string;
  rentalType: string;
  totalPrice: number;
  grandTotal: number;
  taxAmount: number;
  rentalDays: number;
  depositAmount: number;
  dailyRate: number;
  riskBucket: string;
  riskScore: number;
  mileageOption: string;
  rideshareBooking: boolean;
  extensions?: any[];
};

const statusColor = (s: string): "success" | "warning" | "error" | "default" => {
  switch (s) {
    case "CONFIRMED":  return "success";
    case "REQUESTED":  return "warning";
    case "CANCELLED":
    case "REJECTED":   return "error";
    default:           return "default";
  }
};

const riskColor = (b: string): "success" | "warning" | "error" => {
  if (b === "LOW")    return "success";
  if (b === "MEDIUM" || b === "HIGH") return "warning";
  return "error";
};

const AdminBookings: React.FC = () => {
  const [bookings, setBookings]         = useState<Booking[]>([]);
  const [loading, setLoading]           = useState(true);
  const [error, setError]               = useState<string | null>(null);
  const [successMsg, setSuccessMsg]     = useState<string | null>(null);
  const [cancelId, setCancelId]         = useState<string | null>(null);
  const [extendBooking, setExtendBooking] = useState<Booking | null>(null);
  const [actionLoading, setActionLoading] = useState<string | null>(null);

  useEffect(() => { fetchBookings(); }, []);

  const fetchBookings = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/bookings");
      setBookings(Array.isArray(res.data) ? res.data : []);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to load bookings.");
    } finally {
      setLoading(false);
    }
  };

  const approve = async (id: string) => {
    setActionLoading(id + "_approve");
    try {
      await api.post(`/api/bookings/${id}/approve`);
      setSuccessMsg("Booking approved."); fetchBookings();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to approve.");
    } finally { setActionLoading(null); }
  };

  const reject = async (id: string) => {
    setActionLoading(id + "_reject");
    try {
      await api.post(`/api/bookings/${id}/reject`);
      setSuccessMsg("Booking rejected."); fetchBookings();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to reject.");
    } finally { setActionLoading(null); }
  };

  const cancel = async (id: string) => {
    setActionLoading(id + "_cancel");
    try {
      await api.post(`/api/bookings/${id}/cancel`);
      setSuccessMsg("Booking cancelled."); setCancelId(null); fetchBookings();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to cancel.");
    } finally { setActionLoading(null); }
  };

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Typography variant="h6" fontWeight={700}>All Bookings</Typography>
        <Button size="small" onClick={fetchBookings} sx={{ textTransform: "none" }}>Refresh</Button>
      </Stack>

      {error      && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {successMsg && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMsg(null)}>{successMsg}</Alert>}

      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
        ) : bookings.length === 0 ? (
          <Box p={4} textAlign="center">
            <Typography variant="body2" color="text.secondary">No bookings found.</Typography>
          </Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>ID</strong></TableCell>
                  <TableCell><strong>Period</strong></TableCell>
                  <TableCell><strong>Type</strong></TableCell>
                  <TableCell><strong>Total</strong></TableCell>
                  <TableCell><strong>Mileage</strong></TableCell>
                  <TableCell><strong>Risk</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {bookings.map(b => (
                  <TableRow key={b.id} hover>
                    <TableCell>
                      <Typography variant="caption" sx={{ fontFamily: "monospace" }}>
                        #{b.id.slice(-8).toUpperCase()}
                      </Typography>
                      {b.extensions && b.extensions.length > 0 && (
                        <Chip label={`+${b.extensions.length} ext`} size="small" color="info" sx={{ ml: 0.5, fontSize: "0.6rem", height: 16 }} />
                      )}
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption">
                        {new Date(b.startDate).toLocaleDateString()} → {new Date(b.endDate).toLocaleDateString()}
                      </Typography>
                      <Typography variant="caption" color="text.secondary" display="block">
                        {b.rentalDays} days
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Chip label={b.rentalType || "DAILY"} size="small" variant="outlined" sx={{ fontSize: "0.65rem" }} />
                      {b.rideshareBooking && <Chip label="Rideshare" size="small" color="primary" sx={{ ml: 0.5, fontSize: "0.6rem", height: 18 }} />}
                    </TableCell>
                    <TableCell>
                      <Typography fontWeight={600} color="primary.main" variant="body2">
                        ${b.grandTotal?.toFixed(2) ?? b.totalPrice?.toFixed(2)}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        +${b.depositAmount?.toFixed(2)} dep
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Chip
                        label={b.mileageOption === "UNLIMITED" ? "∞ Miles" : `${b.mileageOption}`}
                        size="small"
                        color={b.mileageOption === "UNLIMITED" ? "success" : "default"}
                        sx={{ fontSize: "0.65rem" }}
                      />
                    </TableCell>
                    <TableCell>
                      {b.riskBucket ? (
                        <Chip label={`${b.riskBucket}`} color={riskColor(b.riskBucket)} size="small" sx={{ fontSize: "0.65rem" }} />
                      ) : "—"}
                    </TableCell>
                    <TableCell>
                      <Chip label={b.status} color={statusColor(b.status)} size="small" sx={{ fontWeight: 600 }} />
                    </TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                        {b.status === "REQUESTED" && (
                          <>
                            <Button size="small" variant="contained" color="success"
                              startIcon={actionLoading === b.id + "_approve" ? <CircularProgress size={12} color="inherit" /> : <CheckIcon />}
                              onClick={() => approve(b.id)} disabled={!!actionLoading}
                              sx={{ textTransform: "none", minWidth: 80 }}>
                              Approve
                            </Button>
                            <Button size="small" variant="outlined" color="error"
                              startIcon={actionLoading === b.id + "_reject" ? <CircularProgress size={12} color="inherit" /> : <CloseIcon />}
                              onClick={() => reject(b.id)} disabled={!!actionLoading}
                              sx={{ textTransform: "none", minWidth: 70 }}>
                              Reject
                            </Button>
                          </>
                        )}
                        {b.status === "CONFIRMED" && (
                          <Tooltip title="Extend trip">
                            <IconButton size="small" color="primary" onClick={() => setExtendBooking(b)}>
                              <ExtensionIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        )}
                        {(b.status === "CONFIRMED" || b.status === "REQUESTED") && (
                          <Tooltip title="Cancel booking">
                            <IconButton size="small" color="warning" onClick={() => setCancelId(b.id)}>
                              <CancelIcon fontSize="small" />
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

      {/* Cancel Dialog */}
      <Dialog open={!!cancelId} onClose={() => setCancelId(null)} maxWidth="xs" fullWidth>
        <DialogTitle>Cancel Booking</DialogTitle>
        <DialogContent>
          <Typography variant="body2">
            Cancel booking <strong>#{cancelId?.slice(-8).toUpperCase()}</strong>? This cannot be undone.
          </Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCancelId(null)} sx={{ textTransform: "none" }}>Keep</Button>
          <Button variant="contained" color="error" onClick={() => cancelId && cancel(cancelId)} disabled={!!actionLoading} sx={{ textTransform: "none" }}>
            {actionLoading ? <CircularProgress size={20} color="inherit" /> : "Yes, Cancel"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Extend Dialog */}
      <AdminBookingExtend
        booking={extendBooking}
        open={!!extendBooking}
        onClose={() => setExtendBooking(null)}
        onUpdated={() => { setSuccessMsg("Trip extended successfully."); fetchBookings(); }}
      />
    </Box>
  );
};

export default AdminBookings;