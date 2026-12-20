import React, { useEffect, useState } from "react";
import {
  Box, Typography, Stack, Paper, Chip, Grid, Divider,
  Alert, CircularProgress, Button, Table, TableHead,
  TableRow, TableCell, TableBody, Avatar
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import AttachMoneyIcon   from "@mui/icons-material/AttachMoney";
import BookOnlineIcon    from "@mui/icons-material/BookOnline";
import StarIcon          from "@mui/icons-material/Star";
import { useNavigate }  from "react-router-dom";
import api from "../api/client";
import dayjs from "dayjs";
import HostEarnings from "../components/HostEarnings";

const statusColor = (s: string): any => {
  if (s === "CONFIRMED" || s === "ACTIVE") return "success";
  if (s === "REQUESTED" || s === "LICENSE_REVIEW") return "warning";
  if (s === "CANCELLED" || s === "REJECTED") return "error";
  return "default";
};

const HostDashboardPage: React.FC = () => {
  const navigate = useNavigate();
  const [host,     setHost]     = useState<any>(null);
  const [vehicles, setVehicles] = useState<any[]>([]);
  const [bookings, setBookings] = useState<any[]>([]);
  const [loading,  setLoading]  = useState(true);
  const [error,    setError]    = useState<string|null>(null);

  useEffect(() => {
    (async () => {
      try {
        // Get host profile
        const hRes = await api.get("/api/auth/hosts/me");
        setHost(hRes.data);

        if (hRes.data?.status !== "APPROVED") { setLoading(false); return; }

        // Get all vehicles and filter by this host
        const vRes = await api.get("/api/vehicles");
        const allVehicles = Array.isArray(vRes.data) ? vRes.data
          : vRes.data.content ?? vRes.data.vehicles ?? [];
        const myVehicles = allVehicles.filter((v: any) => v.hostId === hRes.data.id);
        setVehicles(myVehicles);

        // Get bookings for host vehicles
        if (myVehicles.length > 0) {
          const bRes = await api.get("/api/bookings/host/" + hRes.data.id + "/statement");
          setBookings(Array.isArray(bRes.data) ? bRes.data : []);
        }
      } catch (e: any) {
        setError("Failed to load host dashboard.");
      } finally { setLoading(false); }
    })();
  }, []);

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress/></Box>;

  if (!host) return (
    <Box maxWidth={500} mx="auto" px={2} py={8} textAlign="center">
      <Typography variant="h6" mb={2}>You are not registered as a host yet.</Typography>
      <Button variant="contained" onClick={() => navigate("/become-a-host")}
        sx={{ textTransform: "none", borderRadius: 2 }}>
        Apply to Become a Host
      </Button>
    </Box>
  );

  if (host.status === "PENDING") return (
    <Box maxWidth={500} mx="auto" px={2} py={8} textAlign="center">
      <Typography fontSize="3rem">⏳</Typography>
      <Typography variant="h5" fontWeight={700} mb={1}>Application Under Review</Typography>
      <Typography color="text.secondary" mb={2}>
        We received your application for <strong>{host.businessName}</strong>. 
        We'll contact you at <strong>{host.email}</strong> within 24 hours.
      </Typography>
      <Chip label="PENDING REVIEW" color="warning" sx={{ fontWeight: 700 }}/>
    </Box>
  );

  if (host.status === "SUSPENDED") return (
    <Box maxWidth={500} mx="auto" px={2} py={8} textAlign="center">
      <Alert severity="error">
        Your host account has been suspended. Contact support@drivemcr.com for assistance.
      </Alert>
    </Box>
  );

  // Calculate earnings
  const confirmedBookings = bookings.filter(b =>
    ["CONFIRMED","ACTIVE","COMPLETED"].includes(b.status));
  const grossRevenue  = confirmedBookings.reduce((s, b) => s + (b.grandTotal || 0), 0);
  const commission    = host.commissionRate || 20;
  const netEarnings   = grossRevenue * (1 - commission / 100);
  const platformFee   = grossRevenue * (commission / 100);

  return (
    <Box maxWidth={1000} mx="auto" px={2} py={4}>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      {/* Header */}
      <Stack direction="row" justifyContent="space-between" alignItems="flex-start" mb={3}>
        <Box>
          <Typography variant="h5" fontWeight={800}>{host.businessName}</Typography>
          <Typography color="text.secondary">{host.city}, {host.state} · Host since {dayjs(host.createdAt).format("MMM YYYY")}</Typography>
        </Box>
        <Chip label="APPROVED HOST" color="success" sx={{ fontWeight: 700 }}/>
      </Stack>

      {/* Stats */}
      <Grid container spacing={2} mb={3}>
        {[
          { label: "Your Vehicles", value: vehicles.length, icon: <DirectionsCarIcon/>, color: "#1976d2" },
          { label: "Total Bookings", value: bookings.length, icon: <BookOnlineIcon/>, color: "#9c27b0" },
          { label: "Gross Revenue", value: `$${grossRevenue.toFixed(2)}`, icon: <AttachMoneyIcon/>, color: "#2e7d32" },
          { label: `Your Earnings (${100-commission}%)`, value: `$${netEarnings.toFixed(2)}`, icon: <StarIcon/>, color: "#ed6c02" },
        ].map(s => (
          <Grid item xs={6} sm={3} key={s.label}>
            <Paper variant="outlined" sx={{ p: 2, borderRadius: 2, textAlign: "center" }}>
              <Box sx={{ color: s.color, mb: 0.5 }}>{s.icon}</Box>
              <Typography variant="h5" fontWeight={800} color={s.color}>{s.value}</Typography>
              <Typography variant="caption" color="text.secondary">{s.label}</Typography>
            </Paper>
          </Grid>
        ))}
      </Grid>

      <HostEarnings />

      {/* Commission breakdown */}
      <Paper variant="outlined" sx={{ p: 2, mb: 3, borderRadius: 2, backgroundColor: "grey.50" }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center">
          <Typography variant="body2" color="text.secondary">
            MCR Platform Fee ({commission}%): <strong>${platformFee.toFixed(2)}</strong>
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Your Net Earnings ({100-commission}%): <strong style={{color:"#2e7d32"}}>${netEarnings.toFixed(2)}</strong>
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Payout: <strong>Weekly via Stripe</strong>
          </Typography>
        </Stack>
      </Paper>

      {/* Vehicles */}
      <Typography variant="h6" fontWeight={700} mb={1.5}>Your Vehicles</Typography>
      {vehicles.length === 0 ? (
        <Alert severity="info" sx={{ mb: 3 }}>
          No vehicles listed yet. Contact support@drivemcr.com to add your vehicles.
        </Alert>
      ) : (
        <Grid container spacing={2} mb={3}>
          {vehicles.map(v => (
            <Grid item xs={12} sm={6} key={v.id}>
              <Paper variant="outlined" sx={{ p: 2, borderRadius: 2, display: "flex", gap: 2, alignItems: "center" }}>
                <Avatar src={v.imageUrl} variant="rounded" sx={{ width: 64, height: 64 }}>
                  <DirectionsCarIcon/>
                </Avatar>
                <Box>
                  <Typography fontWeight={700}>{v.year} {v.make} {v.model}</Typography>
                  <Typography variant="caption" color="text.secondary">${v.dailyRate}/day</Typography>
                  <br/>
                  <Chip label={v.status} size="small"
                    color={v.status === "AVAILABLE" ? "success" : "default"}
                    sx={{ fontSize: "0.65rem", mt: 0.5 }}/>
                </Box>
              </Paper>
            </Grid>
          ))}
        </Grid>
      )}

      {/* Recent Bookings */}
      <Typography variant="h6" fontWeight={700} mb={1.5}>Recent Bookings</Typography>
      {bookings.length === 0 ? (
        <Alert severity="info">No bookings yet on your vehicles.</Alert>
      ) : (
        <Paper variant="outlined" sx={{ borderRadius: 2, overflow: "hidden" }}>
          <Table size="small">
            <TableHead sx={{ backgroundColor: "grey.50" }}>
              <TableRow>
                <TableCell><strong>Booking ID</strong></TableCell>
                <TableCell><strong>Vehicle</strong></TableCell>
                <TableCell><strong>Period</strong></TableCell>
                <TableCell><strong>Total</strong></TableCell>
                <TableCell><strong>Your Earnings</strong></TableCell>
                <TableCell><strong>Status</strong></TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {bookings.slice(0, 20).map(b => (
                <TableRow key={b.id} hover>
                  <TableCell>
                    <Typography variant="caption" fontWeight={700}>
                      #{b.id?.slice(-8).toUpperCase()}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Typography variant="body2">{b.vehicleName || "—"}</Typography>
                  </TableCell>
                  <TableCell>
                    <Typography variant="caption">
                      {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D, YYYY")}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Typography variant="body2" fontWeight={600}>
                      ${(b.grandTotal || 0).toFixed(2)}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Typography variant="body2" fontWeight={600} color="success.main">
                      {b.hostNet != null ? "$" + Number(b.hostNet).toFixed(2) : "\u2014"}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Chip label={b.status} size="small" color={statusColor(b.status)}
                      sx={{ fontSize: "0.65rem", fontWeight: 600 }}/>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Paper>
      )}
    </Box>
  );
};

export default HostDashboardPage;
