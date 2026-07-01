import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, CircularProgress,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Alert, Dialog, DialogTitle, DialogContent, DialogActions,
  Tooltip, IconButton, Avatar, TextField,
  Select, MenuItem, FormControl, InputLabel
} from "@mui/material";
import CheckIcon     from "@mui/icons-material/Check";
import CloseIcon     from "@mui/icons-material/Close";
import CancelIcon    from "@mui/icons-material/Cancel";
import DescriptionIcon from "@mui/icons-material/Description";
import ExtensionIcon from "@mui/icons-material/Extension";
import DeleteForeverIcon from "@mui/icons-material/DeleteForever";
import PersonIcon    from "@mui/icons-material/Person";
import EmailIcon     from "@mui/icons-material/Email";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import api from "../api/client";
import { useNavigate } from "react-router-dom";
import AdminBookingExtend from "./AdminBookingExtend";

type Booking = {
  id: string;
  userId: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  status: string;
  dlPhotoUrl?: string;
  dlApprovedAt?: string;
  rentalType: string;
  totalPrice: number;
  grandTotal: number;
  taxAmount: number;
  rentalDays: number;
  depositAmount: number;
  dailyRate: number;
  rentalCardPaid?: number;
  rentalCashPaid?: number;
  depositCardPaid?: number;
  depositCashPaid?: number;
  riskBucket: string;
  riskScore: number;
  mileageOption: string;
  rideshareBooking: boolean;
  extensions?: any[];
};

type UserInfo = {
  id: string;
  name: string;
  email: string;
  phone?: string;
};

type VehicleInfo = {
  id: string;
  make: string;
  model: string;
  year: number;
  imageUrl?: string;
};

const statusColor = (s: string): "success" | "warning" | "error" | "default" => {
  switch (s) {
    case "CONFIRMED":  return "success";
    case "LICENSE_REVIEW": return "warning";
    case "REQUESTED":  return "warning";
    case "CANCELLED":
    case "REJECTED":   return "error";
    default:           return "default";
  }
};

const riskColor = (b: string): "success" | "warning" | "error" => {
  if (b === "LOW")    return "success";
  if (b === "MEDIUM") return "warning";
  if (b === "HIGH")   return "error";
  return "success";
};

const AdminBookings: React.FC = () => {
  const navigate = useNavigate();
  const [bookings, setBookings]           = useState<Booking[]>([]);
  const [statusFilter, setStatusFilter]   = useState<string>("active");
  const [users, setUsers]                 = useState<Record<string, UserInfo>>({});
  const [vehicles, setVehicles]           = useState<Record<string, VehicleInfo>>({});
  const [loading, setLoading]             = useState(true);
  const [error, setError]                 = useState<string | null>(null);
  const [successMsg, setSuccessMsg]       = useState<string | null>(null);
  const [cancelId, setCancelId]           = useState<string | null>(null);
  const [extendBooking, setExtendBooking] = useState<Booking | null>(null);
  const [actionLoading, setActionLoading] = useState<string | null>(null);
  const [rejectDlId,    setRejectDlId]    = useState<string | null>(null);
  const [rejectNotes,   setRejectNotes]   = useState("");
  const [manualOpen,    setManualOpen]    = useState(false);
  const [manualLoading, setManualLoading] = useState(false);
  const [manualError,   setManualError]   = useState<string | null>(null);
  const [manualSuccess, setManualSuccess] = useState<string | null>(null);
  const [mUserId,       setMUserId]       = useState("");
  const [mVehicleId,    setMVehicleId]    = useState("");
  const [mStartDate,    setMStartDate]    = useState("");
  const [mEndDate,      setMEndDate]      = useState("");
  const [mPickupTime,   setMPickupTime]   = useState("09:00");
  const [mDropoffTime,  setMDropoffTime]  = useState("09:00");
  const [mRentalType,   setMRentalType]   = useState("DAILY");
  const [mDailyRate,    setMDailyRate]    = useState("");
  const [mTotalPrice,   setMTotalPrice]   = useState("");
  const [mDeposit,      setMDeposit]      = useState("");
  const [mRideshare,    setMRideshare]    = useState(false);
  const [mNotes,        setMNotes]        = useState("");
  const [mCashPaid,     setMCashPaid]     = useState("");
  const [mCardPaid,     setMCardPaid]     = useState("");
  const [deleteId, setDeleteId]           = useState<string | null>(null);
  const [deleteLoading, setDeleteLoading] = useState(false);

  useEffect(() => { fetchAll(); }, []);

  const fetchAll = async () => {
    setLoading(true);
    try {
      const [bookingsRes, usersRes, vehiclesRes] = await Promise.all([
        api.get("/api/bookings"),
        api.get("/api/auth/admin/users"),
        api.get("/api/vehicles"),
      ]);

      const bookingData = Array.isArray(bookingsRes.data) ? bookingsRes.data : [];
      setBookings(bookingData);

      // Build user lookup map
      const userMap: Record<string, UserInfo> = {};
      if (Array.isArray(usersRes.data)) {
        usersRes.data.forEach((u: any) => {
          userMap[u.id] = { id: u.id, name: u.name || "Unknown", email: u.email, phone: u.phone };
        });
      }
      setUsers(userMap);

      // Build vehicle lookup map
      const vehicleMap: Record<string, VehicleInfo> = {};
      if (Array.isArray(vehiclesRes.data)) {
        vehiclesRes.data.forEach((v: any) => {
          vehicleMap[v.id] = { id: v.id, make: v.make, model: v.model, year: v.year, imageUrl: v.imageUrl, dailyRate: v.dailyRate, weeklyRate: v.weeklyRate };
        });
      }
      setVehicles(vehicleMap);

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
      setSuccessMsg("Booking approved."); fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to approve.");
    } finally { setActionLoading(null); }
  };

  const approveDl = async (id: string) => {
    setActionLoading(id + "_dl_approve");
    try {
      await api.post(`/api/bookings/${id}/dl-approve`);
      setSuccessMsg("Driver license approved! Customer can now proceed.");
      fetchAll();
    } catch(err: any) {
      setError(err?.response?.data?.error || "Failed to approve driver license.");
    } finally { setActionLoading(null); }
  };

  const reject = async (id: string) => {
    setActionLoading(id + "_reject");
    try {
      await api.post(`/api/bookings/${id}/cancel`, { reason: "Rejected by admin" });
      setSuccessMsg("Booking rejected."); fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to reject.");
    } finally { setActionLoading(null); }
  };

  const rejectDl = async (id: string, reason: string) => {
    setActionLoading(id + "_dl_reject");
    try {
      await api.post(`/api/bookings/${id}/dl-reject`, { reason });
      setSuccessMsg("Driver license rejected. Customer notified.");
      setRejectDlId(null); setRejectNotes("");
      fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to reject driver license.");
    } finally { setActionLoading(null); }
  };

  const cancel = async (id: string) => {
    setActionLoading(id + "_cancel");
    try {
      await api.post(`/api/bookings/${id}/cancel`);
      setSuccessMsg("Booking cancelled."); setCancelId(null); fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to cancel.");
    } finally { setActionLoading(null); }
  };

  const INACTIVE_STATUSES = ["CANCELLED", "REJECTED"];

  const filteredBookings = statusFilter === "all"
    ? bookings
    : bookings.filter(b => !INACTIVE_STATUSES.includes(b.status));

  // Stats
  const stats = {
    total:     bookings.length,
    dlReview: bookings.filter(b => b.status === "LICENSE_REVIEW").length,
    requested: bookings.filter(b => b.status === "REQUESTED").length,
    confirmed: bookings.filter(b => b.status === "CONFIRMED").length,
    revenue:   bookings.filter(b => b.status === "CONFIRMED" || b.status === "COMPLETED")
                        .reduce((sum, b) => sum + (b.grandTotal ?? 0), 0),
  };

  const deleteBooking = async (id: string) => {
    setDeleteLoading(true);
    try {
      await api.delete(`/api/bookings/${id}`);
      setSuccessMsg("Booking deleted."); setDeleteId(null); fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to delete booking.");
    } finally { setDeleteLoading(false); }
  };

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Typography variant="h6" fontWeight={700}>All Bookings</Typography>
        <Stack direction="row" spacing={1} alignItems="center">
          <FormControl size="small" sx={{ minWidth: 140 }}>
            <InputLabel id="status-filter-label">Show</InputLabel>
            <Select
              labelId="status-filter-label"
              label="Show"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as string)}
            >
              <MenuItem value="active">Active</MenuItem>
              <MenuItem value="all">All</MenuItem>
            </Select>
          </FormControl>
          <Button size="small" variant="contained" color="primary"
            onClick={() => { setManualOpen(true); setManualError(null); setManualSuccess(null); }}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            + Manual Booking
          </Button>
          <Button size="small" onClick={fetchAll} sx={{ textTransform: "none" }}>Refresh</Button>
        </Stack>
      </Stack>

      {/* Stats */}
      <Stack direction="row" spacing={2} mb={3} flexWrap="wrap">
        {[
          { label: "Total",         value: stats.total,                    color: "text.primary" },
          { label: "Pending",       value: stats.requested,                color: "warning.main" },
          { label: "Confirmed",     value: stats.confirmed,                color: "success.main" },
          { label: "Revenue",       value: `$${stats.revenue.toFixed(0)}`, color: "primary.main" },
        ].map(s => (
          <Paper key={s.label} sx={{ px: 2.5, py: 1.5, borderRadius: 2, minWidth: 110 }}>
            <Typography variant="h5" fontWeight={700} color={s.color}>{s.value}</Typography>
            <Typography variant="caption" color="text.secondary">{s.label}</Typography>
          </Paper>
        ))}
      </Stack>

      {/* Today's Payment Alerts */}
      {(() => {
        const today = new Date();
        const todayStr = today.toISOString().substring(0, 10);
        const todayPayments = bookings.filter(b => {
          if (!["CONFIRMED", "ACTIVE", "REQUESTED"].includes(b.status)) return false;
          const endDate = b.endDate ? b.endDate.substring(0, 10) : "";
          const startDate = b.startDate ? b.startDate.substring(0, 10) : "";
          const unpaid = (b.rentalCardPaid || 0) + (b.rentalCashPaid || 0) < (b.grandTotal || 0);
          const depositUnpaid = (b.depositCardPaid || 0) + (b.depositCashPaid || 0) < (b.depositAmount || 0);
          return (endDate === todayStr || startDate === todayStr) && (unpaid || depositUnpaid);
        });
        const returningToday = bookings.filter(b => {
          if (!["CONFIRMED", "ACTIVE"].includes(b.status)) return false;
          return b.endDate ? b.endDate.substring(0, 10) === todayStr : false;
        });
        if (todayPayments.length === 0 && returningToday.length === 0) return null;
        return (
          <Stack spacing={1.5} mb={2}>
            {returningToday.length > 0 && (
              <Alert severity="warning" icon="🚗">
                <strong>{returningToday.length} vehicle{returningToday.length > 1 ? "s" : ""} returning today:</strong>{" "}
                {returningToday.map(b => `#${b.id.slice(-8).toUpperCase()}`).join(", ")}
              </Alert>
            )}
            {todayPayments.length > 0 && (
              <Alert severity="info" icon="💳">
                <strong>{todayPayments.length} booking{todayPayments.length > 1 ? "s" : ""} with pending payments today:</strong>{" "}
                {todayPayments.map(b => (
                  <span key={b.id} style={{ marginRight: 8 }}>
                    <strong>#{b.id.slice(-8).toUpperCase()}</strong>{" "}
                    (${((b.grandTotal || 0) - (b.rentalCardPaid || 0) - (b.rentalCashPaid || 0)).toFixed(2)} due)
                  </span>
                ))}
              </Alert>
            )}
          </Stack>
        );
      })()}

      {error      && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {successMsg && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMsg(null)}>{successMsg}</Alert>}

      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
        ) : filteredBookings.length === 0 ? (
          <Box p={4} textAlign="center">
            <Typography variant="body2" color="text.secondary">No bookings found.</Typography>
          </Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Booking</strong></TableCell>
                  <TableCell><strong>Customer</strong></TableCell>
                  <TableCell><strong>Vehicle</strong></TableCell>
                  <TableCell><strong>Period</strong></TableCell>
                  <TableCell><strong>Amount</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {filteredBookings
                  .sort((a, b) => new Date(b.startDate).getTime() - new Date(a.startDate).getTime())
                  .map(b => {
                  const user    = users[b.userId];
                  const vehicle = vehicles[b.vehicleId];

                  return (
                    <TableRow key={b.id} hover>
                      {/* Booking ID + Status + Risk */}
                      <TableCell sx={{ minWidth: 120 }}>
                        <Typography variant="caption" sx={{ fontFamily: "monospace", fontWeight: 700, display: "block" }}>
                          #{b.id.slice(-8).toUpperCase()}
                        </Typography>
                        <Stack direction="row" spacing={0.5} mt={0.5} flexWrap="wrap" useFlexGap>
                          <Chip label={b.status} color={statusColor(b.status)}
                            size="small" sx={{ fontWeight: 600, fontSize: "0.6rem", height: 18 }} />
                          {b.riskBucket && (
                            <Chip label={b.riskBucket} color={riskColor(b.riskBucket)}
                              size="small" sx={{ fontSize: "0.6rem", height: 18 }} />
                          )}
                          {b.extensions && b.extensions.length > 0 && (
                            <Chip label={`+${b.extensions.length}ext`} size="small" color="info"
                              sx={{ fontSize: "0.6rem", height: 18 }} />
                          )}
                          {b.rideshareBooking && (
                            <Chip label="RS" size="small" color="primary"
                              sx={{ fontSize: "0.6rem", height: 18 }} />
                          )}
                        </Stack>
                      </TableCell>

                      {/* Customer */}
                      <TableCell sx={{ minWidth: 140, maxWidth: 180 }}>
                        {user ? (
                          <Tooltip title={`${user.email}${user.phone ? " · " + user.phone : ""}`}>
                            <Stack direction="row" alignItems="center" spacing={0.8}>
                              <Avatar sx={{ width: 26, height: 26, fontSize: "0.65rem",
                                backgroundColor: "primary.100", color: "primary.main", flexShrink: 0 }}>
                                {user.name?.charAt(0)?.toUpperCase() || "?"}
                              </Avatar>
                              <Box sx={{ overflow: "hidden" }}>
                                <Typography variant="body2" fontWeight={600} sx={{ lineHeight: 1.2 }} noWrap>
                                  {user.name}
                                </Typography>
                                <Typography variant="caption" color="text.secondary" noWrap display="block">
                                  {user.email}
                                </Typography>
                              </Box>
                            </Stack>
                          </Tooltip>
                        ) : (
                          <Typography variant="caption" color="text.secondary">
                            {b.userId.slice(-8)}
                          </Typography>
                        )}
                      </TableCell>

                      {/* Vehicle */}
                      <TableCell sx={{ minWidth: 120 }}>
                        {vehicle ? (
                          <Box>
                            <Typography variant="body2" fontWeight={600} sx={{ lineHeight: 1.2 }} noWrap>
                              {vehicle.make} {vehicle.model}
                            </Typography>
                            <Typography variant="caption" color="text.secondary">
                              {vehicle.year}
                            </Typography>
                          </Box>
                        ) : (
                          <Typography variant="caption" color="text.secondary">
                            {b.vehicleId.slice(-8)}
                          </Typography>
                        )}
                      </TableCell>

                      {/* Period */}
                      <TableCell>
                        <Typography variant="caption" fontWeight={500}>
                          {new Date(b.startDate).toLocaleDateString("en-US", { month: "short", day: "numeric" })}
                          {" → "}
                          {new Date(b.endDate).toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" })}
                        </Typography>
                        <Typography variant="caption" color="text.secondary" display="block">
                          {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""} · {b.rentalType || "DAILY"}
                        </Typography>
                      </TableCell>

                      {/* Amount */}
                      <TableCell sx={{ minWidth: 90 }}>
                        <Typography fontWeight={700} color="primary.main" variant="body2">
                          ${b.grandTotal?.toFixed(2) ?? b.totalPrice?.toFixed(2)}
                        </Typography>
                        <Typography variant="caption" color="text.secondary">
                          +${b.depositAmount?.toFixed(2)} dep
                        </Typography>
                      </TableCell>

                      {/* Actions */}
                      <TableCell align="right">
                        <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                          {b.status === "LICENSE_REVIEW" && (
                            <Stack spacing={0.5} alignItems="flex-end">
                              {b.dlPhotoUrl && (
                                <Button size="small" variant="text" color="primary"
                                  href={b.dlPhotoUrl} target="_blank"
                                  sx={{ textTransform: "none", fontSize: "0.7rem", p: 0.5 }}>
                                  🪪 View DL
                                </Button>
                              )}
                              <Stack direction="row" spacing={0.5}>
                                <Button size="small" variant="contained" color="success"
                                  disabled={!!actionLoading}
                                  onClick={() => approveDl(b.id)}
                                  sx={{ textTransform: "none", fontSize: "0.7rem", minWidth: 80 }}>
                                  {actionLoading === b.id + "_dl_approve" ? "..." : "✅ Approve DL"}
                                </Button>
                                <Button size="small" variant="outlined" color="error"
                                  disabled={!!actionLoading}
                                  onClick={() => { setRejectDlId(b.id); setRejectNotes(""); }}
                                  sx={{ textTransform: "none", fontSize: "0.7rem", minWidth: 70 }}>
                                  {actionLoading === b.id + "_dl_reject" ? "..." : "❌ Reject"}
                                </Button>
                              </Stack>
                            </Stack>
                          )}
                          {b.status === "REQUESTED" && (
                            <>
                              <Button size="small" variant="contained" color="success"
                                startIcon={actionLoading === b.id + "_approve"
                                  ? <CircularProgress size={12} color="inherit" /> : <CheckIcon />}
                                onClick={() => approve(b.id)} disabled={!!actionLoading}
                                sx={{ textTransform: "none", minWidth: 80 }}>
                                Approve
                              </Button>
                              <Button size="small" variant="outlined" color="error"
                                startIcon={actionLoading === b.id + "_reject"
                                  ? <CircularProgress size={12} color="inherit" /> : <CloseIcon />}
                                onClick={() => reject(b.id)} disabled={!!actionLoading}
                                sx={{ textTransform: "none", minWidth: 70 }}>
                                Reject
                              </Button>
                            </>
                          )}
                          {(b.status === "CONFIRMED" || b.status === "REQUESTED" || b.status === "LICENSE_REVIEW") && (
                            <Tooltip title="View booking detail">
                              <IconButton size="small" color="secondary"
                                onClick={() => navigate(`/admin/bookings/${b.id}`)}>
                                <DescriptionIcon fontSize="small"/>
                              </IconButton>
                            </Tooltip>
                          )}
                          {b.status === "CONFIRMED" && (
                            <Tooltip title="Extend trip">
                              <IconButton size="small" color="primary" onClick={() => setExtendBooking(b)}>
                                <ExtensionIcon fontSize="small" />
                              </IconButton>
                            </Tooltip>
                          )}
                          {(b.status === "CONFIRMED" || b.status === "REQUESTED" || b.status === "LICENSE_REVIEW") && (
                            <Tooltip title="Cancel booking">
                              <IconButton size="small" color="warning" onClick={() => setCancelId(b.id)}>
                                <CancelIcon fontSize="small" />
                              </IconButton>
                            </Tooltip>
                          )}
                        </Stack>
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      {/* Cancel Dialog */}
      <Dialog open={!!cancelId} onClose={() => setCancelId(null)} maxWidth="xs" fullWidth>
        <DialogTitle>Cancel Booking</DialogTitle>
        <DialogContent>
          {cancelId && users[bookings.find(b => b.id === cancelId)?.userId ?? ""] && (
            <Alert severity="info" sx={{ mb: 1.5 }}>
              Customer: <strong>{users[bookings.find(b => b.id === cancelId)!.userId].name}</strong>
              {" · "}{users[bookings.find(b => b.id === cancelId)!.userId].email}
            </Alert>
          )}
          <Typography variant="body2">
            Cancel booking <strong>#{cancelId?.slice(-8).toUpperCase()}</strong>? This cannot be undone.
          </Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCancelId(null)} sx={{ textTransform: "none" }}>Keep</Button>
          <Button variant="contained" color="error"
            onClick={() => cancelId && cancel(cancelId)}
            disabled={!!actionLoading} sx={{ textTransform: "none" }}>
            {actionLoading ? <CircularProgress size={20} color="inherit" /> : "Yes, Cancel"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Delete Booking Dialog */}
      <Dialog open={!!deleteId} onClose={() => setDeleteId(null)} maxWidth="xs" fullWidth>
        <DialogTitle>Delete Booking</DialogTitle>
        <DialogContent>
          <Alert severity="warning" sx={{ mb: 1 }}>
            This permanently removes the booking record. Use for test bookings only.
          </Alert>
          <Typography variant="body2">
            Delete booking <strong>#{deleteId?.slice(-8).toUpperCase()}</strong>?
          </Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDeleteId(null)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="error" onClick={() => deleteId && deleteBooking(deleteId)}
            disabled={deleteLoading} sx={{ textTransform: "none" }}>
            {deleteLoading ? <CircularProgress size={20} color="inherit" /> : "Delete"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Extend Dialog */}
      <AdminBookingExtend
        booking={extendBooking} open={!!extendBooking}
        onClose={() => setExtendBooking(null)}
        onUpdated={() => { setSuccessMsg("Trip extended successfully."); fetchAll(); }}
      />

      {/* ── Manual Booking Dialog ── */}
      <Dialog open={manualOpen} onClose={() => setManualOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>Create Manual Booking</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            {manualError   && <Alert severity="error"   onClose={() => setManualError(null)}>{manualError}</Alert>}
            {manualSuccess && <Alert severity="success" onClose={() => setManualSuccess(null)}>{manualSuccess}</Alert>}

            <TextField select fullWidth value={mUserId}
              onChange={e => setMUserId(e.target.value)}
              SelectProps={{ native: true }}
              helperText="Select the customer for this booking">
              <option value="">-- Select customer --</option>
              {Object.entries(users).map(([id, u]: any) => (
                <option key={id} value={id}>{(u.name || u.email)} ({u.email})</option>
              ))}
            </TextField>
            <TextField select fullWidth value={mVehicleId}
              onChange={e => {
                setMVehicleId(e.target.value);
                const v = (vehicles as any)[e.target.value];
                if (v && !mDailyRate) setMDailyRate(String(v.dailyRate || ""));
              }}
              SelectProps={{ native: true }}
              helperText="Select the vehicle to book">
              <option value="">-- Select vehicle --</option>
              {Object.entries(vehicles).map(([id, v]: any) => (
                <option key={id} value={id}>{v.year} {v.make} {v.model} -- ${v.dailyRate}/day</option>
              ))}
            </TextField>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Start Date" type="date" value={mStartDate}
                onChange={e => setMStartDate(e.target.value)}
                InputLabelProps={{ shrink: true }}/>
              <TextField fullWidth label="End Date" type="date" value={mEndDate}
                onChange={e => setMEndDate(e.target.value)}
                InputLabelProps={{ shrink: true }}/>
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField select fullWidth label="Pickup Time" value={mPickupTime}
                onChange={e => setMPickupTime(e.target.value)}
                SelectProps={{ native: true }}>
              <option value="06:00">6:00 AM</option>
              <option value="07:00">7:00 AM</option>
              <option value="08:00">8:00 AM</option>
              <option value="09:00">9:00 AM</option>
              <option value="10:00">10:00 AM</option>
              <option value="11:00">11:00 AM</option>
              <option value="12:00">12:00 PM</option>
              <option value="13:00">1:00 PM</option>
              <option value="14:00">2:00 PM</option>
              <option value="15:00">3:00 PM</option>
              <option value="16:00">4:00 PM</option>
              <option value="17:00">5:00 PM</option>
              <option value="18:00">6:00 PM</option>
              <option value="19:00">7:00 PM</option>
              <option value="20:00">8:00 PM</option>
              <option value="21:00">9:00 PM</option>
              <option value="22:00">10:00 PM</option>
              </TextField>
              <TextField select fullWidth label="Dropoff Time" value={mDropoffTime}
                onChange={e => setMDropoffTime(e.target.value)}
                SelectProps={{ native: true }}>
              <option value="06:00">6:00 AM</option>
              <option value="07:00">7:00 AM</option>
              <option value="08:00">8:00 AM</option>
              <option value="09:00">9:00 AM</option>
              <option value="10:00">10:00 AM</option>
              <option value="11:00">11:00 AM</option>
              <option value="12:00">12:00 PM</option>
              <option value="13:00">1:00 PM</option>
              <option value="14:00">2:00 PM</option>
              <option value="15:00">3:00 PM</option>
              <option value="16:00">4:00 PM</option>
              <option value="17:00">5:00 PM</option>
              <option value="18:00">6:00 PM</option>
              <option value="19:00">7:00 PM</option>
              <option value="20:00">8:00 PM</option>
              <option value="21:00">9:00 PM</option>
              <option value="22:00">10:00 PM</option>
              </TextField>
            </Stack>
            <TextField select fullWidth label="Rental Type" value={mRentalType}
              onChange={e => setMRentalType(e.target.value)} SelectProps={{ native: true }}>
              <option value="DAILY">Daily</option>
              <option value="WEEKLY">Weekly</option>
              <option value="MONTHLY">Monthly</option>
            </TextField>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Daily Rate ($)" type="number" value={mDailyRate}
                onChange={e => setMDailyRate(e.target.value)}/>
              <TextField fullWidth label="Total Price ($)" type="number" value={mTotalPrice}
                onChange={e => setMTotalPrice(e.target.value)}/>
              <TextField fullWidth label="Deposit ($)" type="number" value={mDeposit}
                onChange={e => setMDeposit(e.target.value)}/>
            </Stack>
            <Typography variant="subtitle2" fontWeight={600} color="text.secondary" mt={1}>
              Payments Already Received
            </Typography>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Cash Paid ($)" type="number" value={mCashPaid}
                onChange={e => setMCashPaid(e.target.value)}
                helperText="Amount received in cash"/>
              <TextField fullWidth label="Card/Stripe Paid ($)" type="number" value={mCardPaid}
                onChange={e => setMCardPaid(e.target.value)}
                helperText="Amount charged to card"/>
            </Stack>
            {(parseFloat(mTotalPrice) > 0) && (
              <Alert severity={
                parseFloat(mTotalPrice) - (parseFloat(mCashPaid)||0) - (parseFloat(mCardPaid)||0) <= 0
                  ? "success" : "info"
              } sx={{ py: 0.5 }}>
                Balance due: ${Math.max(0, (parseFloat(mTotalPrice)||0) - (parseFloat(mCashPaid)||0) - (parseFloat(mCardPaid)||0)).toFixed(2)}
              </Alert>
            )}
            <TextField fullWidth label="Notes (optional)" value={mNotes}
              onChange={e => setMNotes(e.target.value)} multiline rows={2}/>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setManualOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" disabled={manualLoading || !mUserId || !mVehicleId || !mStartDate || !mEndDate}
            sx={{ textTransform: "none", fontWeight: 700 }}
            onClick={async () => {
              setManualLoading(true); setManualError(null);
              try {
                const res = await api.post("/api/admin/bookings/manual", {
                  userId:          mUserId,
                  vehicleId:       mVehicleId,
                  startDate:       new Date(mStartDate).toISOString(),
                  endDate:         new Date(mEndDate).toISOString(),
                  pickupTime:      mPickupTime,
                  dropoffTime:     mDropoffTime,
                  rentalType:      mRentalType,
                  rideshareBooking: mRideshare,
                  dailyRate:       parseFloat(mDailyRate) || 0,
                  totalPrice:      parseFloat(mTotalPrice) || 0,
                  depositAmount:   parseFloat(mDeposit) || 0,
                  cashPaid:        parseFloat(mCashPaid) || 0,
                  cardPaid:        parseFloat(mCardPaid) || 0,
                });
                setManualSuccess("Booking created! ID: " + res.data.bookingId);
                setMUserId(""); setMVehicleId(""); setMStartDate(""); setMEndDate("");
                setMDailyRate(""); setMTotalPrice(""); setMDeposit(""); setMNotes(""); setMCashPaid(""); setMCardPaid("");
                fetchAll();
              } catch (e: any) {
                setManualError(e?.response?.data?.error || "Failed to create booking");
              } finally { setManualLoading(false); }
            }}>
            {manualLoading ? <CircularProgress size={20} color="inherit"/> : "Create Booking"}
          </Button>
        </DialogActions>
      </Dialog>
      {/* DL Rejection Modal */}
      {rejectDlId && (
        <Dialog open onClose={() => setRejectDlId(null)} maxWidth="sm" fullWidth>
          <DialogTitle>Reject Driver License</DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <Typography variant="body2" color="text.secondary">
                Provide a reason for rejection. This will be sent to the customer and saved for admin records.
              </Typography>
              <TextField
                fullWidth multiline rows={3}
                label="Rejection reason / notes"
                value={rejectNotes}
                onChange={e => setRejectNotes(e.target.value)}
                placeholder="e.g. Unauthorized use of vehicle charge on record. Background check failed MCR policy."
              />
              <Alert severity="warning" sx={{ fontSize: "0.82rem" }}>
                This note will be visible to all admins for consistency.
              </Alert>
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setRejectDlId(null)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" color="error" disabled={!rejectNotes.trim() || !!actionLoading}
              onClick={() => rejectDl(rejectDlId, rejectNotes)}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              {actionLoading ? "Rejecting..." : "Reject & Notify Customer"}
            </Button>
          </DialogActions>
        </Dialog>
      )}
    </Box>
  );
};

export default AdminBookings;
