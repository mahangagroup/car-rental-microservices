import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Box, Typography, Button, Stack, Paper, Chip, CircularProgress,
  Alert, Divider, IconButton, Avatar, Collapse, LinearProgress
} from "@mui/material";
import DirectionsCarIcon      from "@mui/icons-material/DirectionsCar";
import AssignmentIcon         from "@mui/icons-material/Assignment";
import AdminPanelSettingsIcon from "@mui/icons-material/AdminPanelSettings";
import ReceiptIcon            from "@mui/icons-material/Receipt";
import CalendarMonthIcon      from "@mui/icons-material/CalendarMonth";
import ChatIcon               from "@mui/icons-material/Chat";
import PaymentIcon            from "@mui/icons-material/Payment";
import DescriptionIcon        from "@mui/icons-material/Description";
import ExpandMoreIcon         from "@mui/icons-material/ExpandMore";
import ExpandLessIcon         from "@mui/icons-material/ExpandLess";
import CheckCircleIcon        from "@mui/icons-material/CheckCircle";
import AccessTimeIcon         from "@mui/icons-material/AccessTime";
import HistoryIcon            from "@mui/icons-material/History";
import BadgeIcon              from "@mui/icons-material/Badge";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import dayjs, { Dayjs } from "dayjs";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import { loadStripe } from "@stripe/stripe-js";
import { Elements } from "@stripe/react-stripe-js";
import { PaymentForm } from "../components/BookingDialog";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "pk_live_51NpNayEfIWnhA9dgEUBNBdS1na4tubAgmC1yn0g2cR9QLV15yUBmKmPe5jQhufU2Btqcz7gZGIRyodxHhHnjOX0Y005zXtpWfH");

const statusColor = (s: string): "success"|"warning"|"error"|"default" => {
  if (s === "CONFIRMED")  return "success";
  if (["REQUESTED","LICENSE_REVIEW"].includes(s)) return "warning";
  if (["CANCELLED","REJECTED"].includes(s)) return "error";
  return "default";
};

const statusLabel = (s: string) => {
  const map: Record<string, string> = {
    CONFIRMED: "Active",
    REQUESTED: "Pending approval",
    LICENSE_REVIEW: "DL under review",
    COMPLETED: "Completed",
    CANCELLED: "Cancelled",
    REJECTED: "Declined",
  };
  return map[s] || s;
};

// Trip progress: percentage of rental days elapsed
const tripProgress = (startDate: string, endDate: string): number => {
  const now  = dayjs();
  const start = dayjs(startDate);
  const end   = dayjs(endDate);
  if (now.isBefore(start)) return 0;
  if (now.isAfter(end))    return 100;
  const total   = end.diff(start, "minute");
  const elapsed = now.diff(start, "minute");
  return Math.min(100, Math.round((elapsed / total) * 100));
};

const DashboardPage: React.FC = () => {
  const navigate = useNavigate();
  const { userId, roles } = useAuth() as any;
  const isAdmin = roles?.includes("ADMIN") || roles?.includes("DELEGATE_MANAGER");

  const [bookings,        setBookings]        = useState<any[]>([]);
  const [vehicles,        setVehicles]        = useState<Record<string, any>>({});
  const [contracts,       setContracts]       = useState<Record<string, any>>({});
  const [messages,        setMessages]        = useState<Record<string, number>>({});
  const [userProfile,     setUserProfile]     = useState<any>(null);
  const [loadingBookings, setLoadingBookings] = useState(true);
  const [showAllPast,     setShowAllPast]     = useState(false);
  const [expandedId,      setExpandedId]      = useState<string|null>(null);

  // Extend state
  const [extendBooking,   setExtendBooking]   = useState<any>(null);
  const [auditData,       setAuditData]       = useState<Record<string, any>>({});
  const [bookingCharges,  setBookingCharges]  = useState<Record<string, any[]>>({});
  const [newEndDate,      setNewEndDate]      = useState<any>(null);
  const [newDropoffTime,  setNewDropoffTime]  = useState<string>("");
  const [extendPreview,   setExtendPreview]   = useState<any>(null);
  const [extendLoading,   setExtendLoading]   = useState(false);
  const [extendError,     setExtendError]     = useState<string|null>(null);
  const [extendSuccess,   setExtendSuccess]   = useState(false);
  const [extendSecret,    setExtendSecret]    = useState<string|null>(null);

  const reload = () => api.get(`/api/bookings/user/${userId}`)
    .then(r => setBookings(Array.isArray(r.data) ? r.data : []))
    .catch(() => {});

  useEffect(() => {
    if (!userId) return;
    api.get(`/api/bookings/user/${userId}`)
      .then(async r => {
        const bks = Array.isArray(r.data) ? r.data : [];
        setBookings(bks);

        // Load vehicle names
        const vMap: Record<string, any> = {};
        await Promise.all(bks.map(async (b: any) => {
          if (b.vehicleId && !vMap[b.vehicleId]) {
            try {
              const vr = await api.get(`/api/vehicles/${b.vehicleId}`);
              vMap[b.vehicleId] = vr.data;
            } catch {}
          }
        }));
        setVehicles(vMap);

        // Load contracts for active bookings
        const cMap: Record<string, any> = {};
        await Promise.all(
          bks.filter((b: any) => b.status === "CONFIRMED").map(async (b: any) => {
            try {
              const cr = await api.get(`/api/admin/bookings/${b.id}/contract`);
              const contracts = Array.isArray(cr.data) ? cr.data : [];
              if (contracts.length > 0) cMap[b.id] = contracts[contracts.length - 1];
            } catch {}
          })
        );
        setContracts(cMap);

        // Load unread message counts
        const mMap: Record<string, number> = {};
        await Promise.all(
          bks.filter((b: any) => b.status === "CONFIRMED").map(async (b: any) => {
            try {
              const mr = await api.get(`/api/bookings/${b.id}/audit/messages`);
              const msgs = Array.isArray(mr.data) ? mr.data : [];
              const unread = msgs.filter((m: any) => m.senderRole !== "CUSTOMER" && !m.read).length;
              if (unread > 0) mMap[b.id] = unread;
            } catch {}
          })
        );
        setMessages(mMap);
      })
      .catch(() => {})
      .finally(() => setLoadingBookings(false));

    // Load user profile for DL status
    api.get(`/api/auth/admin/users/${userId}`)
      .then(r => setUserProfile(r.data))
      .catch(() => {});
  }, [userId]);

  const activeBookings    = bookings.filter(b => ["CONFIRMED","REQUESTED","LICENSE_REVIEW"].includes(b.status));
  const completedBookings = bookings.filter(b => b.status === "COMPLETED");
  const cancelledBookings = bookings.filter(b => ["CANCELLED","REJECTED"].includes(b.status));
  const totalDays         = completedBookings.reduce((sum: number, b: any) => sum + (b.rentalDays || 0), 0);

  const pendingBooking = activeBookings.find(b => ["LICENSE_REVIEW","REQUESTED"].includes(b.status));
  const balanceBooking = activeBookings.find((b: any) =>
    (b.extensionPaymentStatus === "PENDING_PAYMENT" && (b.pendingExtensionTotal || 0) > 0.01) ||
    b.extensionPaymentStatus === "BALANCE_DUE" ||
    (Math.max(0, (b.grandTotal||0) - (b.rentalCardPaid||0) - (b.rentalCashPaid||0)) > 0.01 && b.rentalFeeCollected !== true)
  );

  const getVehicleName = (b: any) => {
    const v = vehicles[b.vehicleId];
    if (v) return `${v.year} ${v.make} ${v.model}`;
    return `#${b.id?.slice(-8).toUpperCase()}`;
  };

  const getVehicleInitials = (b: any) => {
    const v = vehicles[b.vehicleId];
    if (v) return `${v.make?.[0] || ""}${v.model?.[0] || ""}`;
    return "🚗";
  };

  if (loadingBookings) return (
    <Box display="flex" justifyContent="center" mt={8}><CircularProgress/></Box>
  );

  return (
    <Box sx={{ maxWidth: 600, mx: "auto", px: 2, py: 3 }}>

      {/* Hero */}
      <Box sx={{ background: "linear-gradient(135deg, #1565C0 0%, #1976D2 100%)",
        borderRadius: 3, p: 3, mb: 2, color: "white" }}>
        <Stack direction="row" justifyContent="space-between" alignItems="flex-start" mb={2}>
          <Box>
            <Typography variant="body2" sx={{ opacity: 0.75, mb: 0.5 }}>Welcome back</Typography>
            <Typography variant="h5" fontWeight={700}>
              {userProfile?.name ? userProfile.name.split(" ")[0] : "there"} 👋
            </Typography>
          </Box>
          <Button onClick={() => navigate("/vehicles")} size="small"
            sx={{ color: "white", borderColor: "rgba(255,255,255,0.5)", border: "1px solid",
              borderRadius: 2, textTransform: "none", fontWeight: 600, whiteSpace: "nowrap" }}
            startIcon={<DirectionsCarIcon/>}>
            Browse
          </Button>
        </Stack>
        <Stack direction="row" spacing={1.5}>
          {[
            { label: "Trips", value: completedBookings.length },
            { label: "Days rented", value: totalDays },
            { label: "Active now", value: activeBookings.filter(b => b.status === "CONFIRMED").length },
          ].map(s => (
            <Box key={s.label} sx={{ flex: 1, background: "rgba(255,255,255,0.15)",
              borderRadius: 2, p: 1.5, textAlign: "center" }}>
              <Typography variant="h6" fontWeight={700}>{s.value}</Typography>
              <Typography variant="caption" sx={{ opacity: 0.8 }}>{s.label}</Typography>
            </Box>
          ))}
        </Stack>
      </Box>

      {/* DL status banner */}
      {userProfile && (
        <Paper sx={{ p: 1.5, mb: 2, borderRadius: 2, display: "flex", alignItems: "center",
          gap: 1.5, border: "1px solid",
          borderColor: userProfile.dlValid ? "success.200" : "warning.200",
          backgroundColor: userProfile.dlValid ? "#f0fdf4" : "#fffbeb" }}>
          <BadgeIcon sx={{ color: userProfile.dlValid ? "success.main" : "warning.main", fontSize: 20 }}/>
          <Box flex={1}>
            <Typography variant="caption" fontWeight={700}
              color={userProfile.dlValid ? "success.dark" : "warning.dark"}>
              {userProfile.dlValid
                ? `Driver license verified · Valid until ${userProfile.dlExpiresAt ? dayjs(userProfile.dlExpiresAt).format("MMM YYYY") : "—"}`
                : userProfile.dlStatus === "PENDING_REVIEW"
                  ? "Driver license under review"
                  : "Driver license not yet verified"}
            </Typography>
          </Box>
          {!userProfile.dlValid && userProfile.dlStatus !== "PENDING_REVIEW" && (
            <Button size="small" variant="contained" color="warning"
              onClick={async () => {
                const activeBooking = activeBookings[0];
                if (!activeBooking) {
                  alert("You need an active booking to verify your identity.");
                  return;
                }
                try {
                  const r = await api.post(`/api/bookings/${activeBooking.id}/audit/identity/start`);
                  if (r.data?.verificationUrl) {
                    window.location.href = r.data.verificationUrl;
                  }
                } catch (e: any) {
                  alert(e?.response?.data?.error || "Failed to start verification. Please try again.");
                }
              }}
              sx={{ textTransform: "none", fontSize: "0.7rem", borderRadius: 2, whiteSpace: "nowrap", fontWeight: 700 }}>
              Verify ID with Stripe →
            </Button>
          )}
        </Paper>
      )}

      {/* Outstanding balance alert */}
      {balanceBooking && (
        <Paper sx={{ p: 2, mb: 2, borderRadius: 2, backgroundColor: "#ffebee",
          border: "1px solid #ffcdd2" }}>
          <Stack direction="row" alignItems="center" spacing={1.5}>
            <PaymentIcon sx={{ color: "error.main", flexShrink: 0 }}/>
            <Box flex={1}>
              <Typography variant="body2" fontWeight={700} color="error.main">
                Payment due — ${Math.max(0,
                  (balanceBooking.extensionAmountDue || 0) ||
                  (balanceBooking.grandTotal - (balanceBooking.rentalCardPaid||0) - (balanceBooking.rentalCashPaid||0))
                ).toFixed(2)}
              </Typography>
              <Typography variant="caption" color="error.main">
                Pay now to keep your trip active
              </Typography>
            </Box>
            <Button variant="contained" color="error" size="small"
              onClick={() => {
                if (balanceBooking.extensionPaymentStatus === "PENDING_PAYMENT" && balanceBooking.pendingExtensionTotal > 0) {
                  navigate(`/pay-extension/${balanceBooking.id}`);
                } else {
                  navigate(`/pay-balance/${balanceBooking.id}`);
                }
              }}
              sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, whiteSpace: "nowrap" }}>
              Pay now
            </Button>
          </Stack>
        </Paper>
      )}

      {/* DL pending alert */}
      {pendingBooking && (
        <Alert severity={pendingBooking.status === "LICENSE_REVIEW" ? "warning" : "success"}
          sx={{ mb: 2, borderRadius: 2 }}
          action={
            <Button color="inherit" size="small"
              onClick={() => navigate(`/book/${pendingBooking.vehicleId}?resume=${pendingBooking.id}`)}>
              {pendingBooking.status === "LICENSE_REVIEW" ? "Check status" : "Continue"}
            </Button>
          }>
          {pendingBooking.status === "LICENSE_REVIEW"
            ? "Your driver license is under review. We'll notify you once approved."
            : "Driver license approved! Complete your booking now."}
        </Alert>
      )}

      {/* Admin quick links */}
      {isAdmin && (
        <Paper sx={{ p: 2, mb: 2, borderRadius: 2, backgroundColor: "#e3f2fd",
          border: "1px solid #90caf9" }}>
          <Typography variant="caption" fontWeight={700} color="primary.main"
            sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>Admin</Typography>
          <Stack direction="row" spacing={1} mt={1} flexWrap="wrap" useFlexGap>
            {[
              { label: "Bookings",   icon: <AssignmentIcon fontSize="small"/>,         path: "/admin" },
              { label: "Financials", icon: <ReceiptIcon fontSize="small"/>,             path: "/admin/financials" },
              { label: "Audit",      icon: <AdminPanelSettingsIcon fontSize="small"/>,  path: "/admin" },
            ].map(item => (
              <Button key={item.label} variant="outlined" size="small" startIcon={item.icon}
                onClick={() => navigate(item.path)}
                sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.78rem" }}>
                {item.label}
              </Button>
            ))}
          </Stack>
        </Paper>
      )}

      {/* ── Subscription upsell banner ── */}
      {activeBookings.some((b: any) => b.rentalType === "DAILY" && !b.stripeSubscriptionId) && (
        <Paper sx={{ p: 2, mb: 2, borderRadius: 3, background: "linear-gradient(135deg, #1565C0, #1976D2)", color: "white" }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" flexWrap="wrap" gap={1}>
            <Box>
              <Typography fontWeight={700} fontSize={15}>🔁 Skip daily invoices — go weekly!</Typography>
              <Typography variant="body2" sx={{ opacity: 0.85, mt: 0.5 }}>
                Auto-pay weekly and never worry about missed payments. Same great vehicle, less hassle.
              </Typography>
            </Box>
            <Button variant="contained" size="small"
              sx={{ backgroundColor: "#F59E0B", color: "#0f172a", fontWeight: 700, textTransform: "none", whiteSpace: "nowrap",
                "&:hover": { backgroundColor: "#d97706" } }}
              onClick={() => {
                const dailyBooking = activeBookings.find((b: any) => b.rentalType === "DAILY" && !b.stripeSubscriptionId);
                if (dailyBooking) {
                  setExtendBooking(dailyBooking);
                  setExpandedId(dailyBooking.id);
                  setTimeout(() => {
                    const el = document.getElementById("subscribe-section-" + dailyBooking.id);
                    if (el) el.scrollIntoView({ behavior: "smooth", block: "center" });
                  }, 500);
                }
              }}>
              Subscribe Now →
            </Button>
          </Stack>
        </Paper>
      )}

      {/* ── Identity verification tracker ── */}
      {activeBookings.map((b: any) => {
        const audit = auditData[b.id];
        const isVerified = audit?.identityStatus === "VERIFIED" || audit?.identityStatus === "APPROVED";
        const isPending = audit?.identityStatus === "SUBMITTED" || audit?.identityStatus === "PENDING_REVIEW" || audit?.identityStatus === "PENDING";
        const hoursToStart = dayjs(b.startDate).diff(dayjs(), "hour");
        const isUrgent = !isVerified && !isPending && hoursToStart <= 24 && hoursToStart >= 0;
        const isOverdue = !isVerified && !isPending && hoursToStart < 0;

        if (isVerified) return (
          <Paper key={b.id + "-id"} sx={{ p: 1.5, mb: 1.5, borderRadius: 3, border: "2px solid #2e7d32", backgroundColor: "#f1f8e9" }}>
            <Stack direction="row" alignItems="center" spacing={1.5}>
              <Box sx={{ width: 32, height: 32, borderRadius: "50%", backgroundColor: "#2e7d32", display: "flex", alignItems: "center", justifyContent: "center", color: "white", fontWeight: 700 }}>✓</Box>
              <Box>
                <Typography fontWeight={700} fontSize={13} color="#2e7d32">Identity Verified</Typography>
                <Typography variant="caption" color="#388e3c">Your identity has been confirmed — you are all set!</Typography>
              </Box>
            </Stack>
          </Paper>
        );

        if (isPending) return (
          <Paper key={b.id + "-id"} sx={{ p: 1.5, mb: 1.5, borderRadius: 3, border: "2px solid #1565C0", backgroundColor: "#e3f2fd" }}>
            <Stack direction="row" alignItems="center" spacing={1.5}>
              <Box sx={{ width: 32, height: 32, borderRadius: "50%", backgroundColor: "#1565C0", display: "flex", alignItems: "center", justifyContent: "center", color: "white", fontSize: 14 }}>⏳</Box>
              <Box>
                <Typography fontWeight={700} fontSize={13} color="#1565C0">Identity Under Review</Typography>
                <Typography variant="caption" color="#1976D2">We are reviewing your documents — usually within 24 hours</Typography>
              </Box>
            </Stack>
          </Paper>
        );

        const bgColor = isUrgent || isOverdue ? "#ffebee" : "#fff8e1";
        const borderColor = isUrgent || isOverdue ? "#c62828" : "#f57c00";
        const textColor = isUrgent || isOverdue ? "#c62828" : "#e65100";
        const btnColor = isUrgent || isOverdue ? "#c62828" : "#f57c00";
        const label = isOverdue ? "Identity Verification Overdue"
          : isUrgent ? "Identity Verification Required — Trip starts soon!"
          : "Identity Verification Required";
        const sub = isOverdue ? "Your trip has started but verification is incomplete"
          : isUrgent ? "Trip starts in " + hoursToStart + " hour" + (hoursToStart !== 1 ? "s" : "") + " — verify now!"
          : "Complete before your trip on " + dayjs(b.startDate).format("MMM D");

        return (
          <Paper key={b.id + "-id"} sx={{ p: 1.5, mb: 1.5, borderRadius: 3, border: "2px solid " + borderColor, backgroundColor: bgColor }}>
            <Stack direction="row" alignItems="center" justifyContent="space-between" flexWrap="wrap" gap={1}>
              <Stack direction="row" alignItems="center" spacing={1.5}>
                <Box sx={{ width: 32, height: 32, borderRadius: "50%", backgroundColor: btnColor, display: "flex", alignItems: "center", justifyContent: "center", color: "white", fontWeight: 700, fontSize: 14 }}>!</Box>
                <Box>
                  <Typography fontWeight={700} fontSize={13} color={textColor}>{label}</Typography>
                  <Typography variant="caption" color={textColor}>{sub}</Typography>
                </Box>
              </Stack>
              <Button size="small" variant="contained"
                sx={{ backgroundColor: btnColor, fontWeight: 700, textTransform: "none", whiteSpace: "nowrap", "&:hover": { backgroundColor: btnColor } }}
                onClick={async () => {
                  try {
                    const r = await api.post("/api/bookings/" + b.id + "/audit/identity/start");
                    if (r.data?.verificationUrl) window.location.href = r.data.verificationUrl;
                  } catch (e: any) { alert(e?.response?.data?.error || "Failed to start verification."); }
                }}>
                Verify ID now
              </Button>
            </Stack>
          </Paper>
        );
      })}



      {/* ── Active bookings ── */}
      {activeBookings.length > 0 && (
        <Stack spacing={2} mb={3}>
          <Typography variant="subtitle2" fontWeight={700} color="text.secondary"
            sx={{ textTransform: "uppercase", letterSpacing: 0.5, px: 0.5 }}>
            Current & upcoming
          </Typography>
          {activeBookings.map((b: any) => {
            const vehicle    = vehicles[b.vehicleId];
            const contract   = contracts[b.id];
            const unread     = messages[b.id] || 0;
            const progress   = b.status === "CONFIRMED" ? tripProgress(b.startDate, b.endDate) : 0;
            const balanceDue = (() => { const raw = Math.max(0, Math.round(((b.grandTotal||0) - (b.rentalCardPaid||0) - (b.rentalCashPaid||0)) * 100) / 100); return raw < 0.05 ? 0 : raw; })();
            const totalPaid  = (b.rentalCardPaid||0) + (b.rentalCashPaid||0);
            const isExpanded = expandedId === b.id;
            const isExtending = extendBooking?.id === b.id;
            const daysLeft   = dayjs(b.endDate).diff(dayjs(), "day");
            const isOverdue  = dayjs().isAfter(dayjs(b.endDate));

            return (
              <Paper key={b.id} sx={{ borderRadius: 3, overflow: "hidden",
                border: "1px solid", borderColor: isOverdue ? "error.200" : "primary.200",
                boxShadow: "0 2px 8px rgba(21,101,192,0.08)" }}>

                {/* Trip progress bar */}
                {b.status === "CONFIRMED" && (
                  <LinearProgress variant="determinate" value={progress}
                    sx={{ height: 3, backgroundColor: "#e3f2fd",
                      "& .MuiLinearProgress-bar": {
                        backgroundColor: isOverdue ? "#d32f2f" : progress > 75 ? "#f57c00" : "#1565C0"
                      }
                    }}/>
                )}

                {/* Card header */}
                <Box sx={{ p: 2, background: "#f8faff" }}>
                  <Stack direction="row" spacing={1.5} alignItems="center">
                    <Avatar sx={{ width: 44, height: 44, backgroundColor: "primary.100",
                      color: "primary.main", fontWeight: 700, fontSize: "0.85rem" }}>
                      {getVehicleInitials(b)}
                    </Avatar>
                    <Box flex={1} minWidth={0}>
                      <Typography variant="body1" fontWeight={700} noWrap>
                        {getVehicleName(b)}
                      </Typography>
                      <Stack direction="row" spacing={0.5} alignItems="center">
                        <Chip label={statusLabel(b.status)} color={statusColor(b.status)}
                          size="small" sx={{ fontWeight: 700, fontSize: "0.65rem", height: 18 }}/>
                        <Typography variant="caption" color="text.secondary">
                          #{b.id?.slice(-8).toUpperCase()}
                        </Typography>
                      </Stack>
                    </Box>
                    <Stack alignItems="flex-end" spacing={0.5}>
                      {unread > 0 && (
                        <Chip label={`${unread} new`} size="small" color="error"
                          sx={{ fontSize: "0.6rem", height: 16, cursor: "pointer" }}
                          onClick={() => navigate(`/bookings/${b.id}/audit`)}/>
                      )}
                      <IconButton size="small" onClick={() => setExpandedId(isExpanded ? null : b.id)}>
                        {isExpanded ? <ExpandLessIcon fontSize="small"/> : <ExpandMoreIcon fontSize="small"/>}
                      </IconButton>
                    </Stack>
                  </Stack>
                </Box>

                <Divider/>

                {/* Dates + key info */}
                <Box sx={{ p: 2 }}>
                  <Stack direction="row" spacing={1.5} mb={2}>
                    <Box sx={{ flex: 1, background: "#f5f5f5", borderRadius: 2, p: 1.5 }}>
                      <Typography variant="caption" color="text.secondary">Pick up</Typography>
                      <Typography variant="body2" fontWeight={700}>
                        {dayjs(b.startDate).format("MMM D, YYYY")}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {b.pickupTime || "6:00 PM"}
                      </Typography>
                    </Box>
                    <Box sx={{ flex: 1, background: isOverdue ? "#ffebee" : "#e3f2fd",
                      borderRadius: 2, p: 1.5 }}>
                      <Typography variant="caption" color="text.secondary">Return by</Typography>
                      <Typography variant="body2" fontWeight={700}
                        color={isOverdue ? "error.main" : "primary.main"}>
                        {dayjs(b.endDate).format("MMM D, YYYY")}
                      </Typography>
                      <Typography variant="caption"
                        color={isOverdue ? "error.main" : "text.secondary"}>
                        {isOverdue
                          ? `${Math.abs(daysLeft)}d overdue`
                          : daysLeft === 0 ? "Due today"
                          : daysLeft === 1 ? "Due tomorrow"
                          : `${daysLeft} days left`}
                      </Typography>
                    </Box>
                  </Stack>

                  {/* Daily rate + current period */}
                  <Stack direction="row" spacing={1.5} mb={2}>
                    <Box sx={{ flex: 1, background: "#f9f9f9", borderRadius: 2, p: 1.5 }}>
                      <Typography variant="caption" color="text.secondary">Daily rate</Typography>
                      <Typography variant="body2" fontWeight={700} color="primary.main">
                        ${b.dailyRate?.toFixed(2)}/day
                      </Typography>
                    </Box>
                    <Box sx={{ flex: 1, background: "#f9f9f9", borderRadius: 2, p: 1.5 }}>
                      <Typography variant="caption" color="text.secondary">This period</Typography>
                      <Typography variant="body2" fontWeight={700}
                        color={balanceDue > 0.01 ? "error.main" : "success.main"}>
                        {balanceDue > 0.01 ? `$${balanceDue.toFixed(2)} due` : "✅ Paid"}
                      </Typography>
                    </Box>
                  </Stack>

                  {/* Extension pending notice */}
                  {b.extensionPaymentStatus === "PENDING_PAYMENT" && (
                    <Alert severity="info" sx={{ mb: 2, borderRadius: 2, py: 0.5 }}
                      action={
                        <Button size="small" color="inherit"
                          onClick={() => navigate(`/pay-extension/${b.id}`)}>
                          Pay
                        </Button>
                      }>
                      Extension to {b.pendingExtensionEndDate
                        ? dayjs(b.pendingExtensionEndDate).format("MMM D")
                        : "—"} pending payment — ${b.pendingExtensionTotal?.toFixed(2)}
                    </Alert>
                  )}

                  {/* Additional charges */}
                  {bookingCharges[b.id]?.filter((c: any) => c.status === "PENDING").map((charge: any) => (
                    <Alert key={charge.id} severity="warning" sx={{ mb: 1, borderRadius: 2, py: 0.5 }}
                      action={
                        <Button size="small" color="warning" variant="contained"
                          sx={{ fontWeight: 700, textTransform: "none", whiteSpace: "nowrap" }}
                          onClick={() => window.open(charge.paymentLink, "_blank")}>
                          Pay ${parseFloat(charge.amount).toFixed(2)}
                        </Button>
                      }>
                      {charge.description || charge.type} — ${parseFloat(charge.amount).toFixed(2)}
                    </Alert>
                  ))}

                  {/* Pay Deposit button — show when deposit not collected */}
                  {!b.depositCollected && b.depositAmount > 0 && (
                    <Alert severity="warning" sx={{ mb: 2, borderRadius: 2, py: 0.5 }}
                      action={
                        <Button size="small" color="warning" variant="contained"
                          sx={{ fontWeight: 700, textTransform: "none", whiteSpace: "nowrap" }}
                          onClick={() => navigate(`/pay-balance/${b.id}?type=deposit`)}>
                          Pay ${b.depositAmount?.toFixed(2)} deposit
                        </Button>
                      }>
                      Security deposit required to confirm your booking
                    </Alert>
                  )}

                  {/* Action buttons */}
                  <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                    <Button variant="outlined" size="small" startIcon={<ChatIcon/>}
                      onClick={() => navigate(`/bookings/${b.id}/audit`)}
                      sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.78rem", position: "relative" }}>
                      Messages{unread > 0 ? ` (${unread})` : ""}
                    </Button>
                    <Button variant="outlined" size="small"
                      onClick={() => navigate(`/bookings/${b.id}/audit#section-identity`)}
                      sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.78rem" }}>
                      🪪 ID Verification
                    </Button>
                    <Button variant="outlined" size="small"
                      onClick={() => navigate(`/bookings/${b.id}/audit#section-checkin`)}
                      sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.78rem" }}>
                      🚗 Trip Check-in
                    </Button>
                    {b.status === "CONFIRMED" && (
                      <Button variant="outlined" size="small" startIcon={<CalendarMonthIcon/>}
                        onClick={() => {
                          if (b.extensionPaymentStatus === "PENDING_ADMIN_APPROVAL") {
                            setExtendBooking(isExtending ? null : b);
                            return;
                          }
                          setExtendBooking(isExtending ? null : b);
                          setExtendPreview(null); setExtendError(null);
                          setExtendSecret(null);  setNewEndDate(null);
                        }}
                        sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.78rem",
                          backgroundColor: isExtending ? "primary.main" : "transparent",
                          color: isExtending ? "white" : "primary.main" }}>
                        Extend trip
                      </Button>
                    )}
                    {(b.extensionPaymentStatus === "PENDING_PAYMENT" ||
                      b.extensionPaymentStatus === "BALANCE_DUE" || balanceDue > 0.01) && (
                      <Button variant="contained" color="error" size="small" startIcon={<PaymentIcon/>}
                        onClick={() => {
                          if (b.extensionPaymentStatus === "PENDING_PAYMENT" && b.pendingExtensionTotal > 0) {
                            navigate(`/pay-extension/${b.id}`);
                          } else {
                            navigate(`/pay-balance/${b.id}`);
                          }
                        }}
                        sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.78rem",
                          fontWeight: 700 }}>
                        Pay now
                      </Button>
                    )}
                  </Stack>
                </Box>

                {/* Expanded details — contract, payment history, extensions */}
                <Collapse in={isExpanded}>
                  <Divider/>
                  <Box sx={{ p: 2, backgroundColor: "#fafafa" }}>
                    <Stack spacing={2}>

                      {/* Contract */}
                      <Box>
                        <Typography variant="caption" fontWeight={700} color="text.secondary"
                          sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
                          Rental Agreement
                        </Typography>
                        {contract ? (
                          <Stack direction="row" alignItems="center" spacing={1} mt={0.5}
                            sx={{ p: 1.5, background: "white", borderRadius: 2,
                              border: "1px solid", borderColor: "divider" }}>
                            <DescriptionIcon fontSize="small" color="primary"/>
                            <Box flex={1}>
                              <Typography variant="body2" fontWeight={600}>
                                Rental Contract
                              </Typography>
                              <Typography variant="caption" color="text.secondary">
                                {contract.status === "SIGNED"
                                  ? `Signed ${dayjs(contract.signedAt).format("MMM D, YYYY")}`
                                  : contract.status === "SIGNED_OFFLINE"
                                  ? "Signed offline"
                                  : "Awaiting signature"}
                              </Typography>
                            </Box>
                            <Chip
                              label={contract.status === "SIGNED" || contract.status === "SIGNED_OFFLINE"
                                ? "✅ Signed" : "⏳ Pending"}
                              size="small"
                              color={contract.status === "SIGNED" || contract.status === "SIGNED_OFFLINE"
                                ? "success" : "warning"}
                              sx={{ fontSize: "0.65rem" }}/>
                            {(contract.status !== "SIGNED" && contract.status !== "SIGNED_OFFLINE") &&
                              contract.signingToken && (
                              <Button size="small" variant="contained"
                                href={`/sign-contract/${contract.signingToken}`}
                                sx={{ textTransform: "none", fontSize: "0.7rem", borderRadius: 2 }}>
                                Sign now
                              </Button>
                            )}
                          </Stack>
                        ) : (
                          <Typography variant="caption" color="text.secondary" sx={{ mt: 0.5, display: "block" }}>
                            No contract generated yet.
                          </Typography>
                        )}
                      </Box>

                      <Divider/>

                      {/* Current period summary — no cumulative totals shown to customer */}
                      <Box>
                        <Typography variant="caption" fontWeight={700} color="text.secondary"
                          sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
                          Current Period
                        </Typography>
                        <Stack spacing={0.5} mt={0.5}>
                          <Stack direction="row" justifyContent="space-between" alignItems="center"
                            sx={{ p: 1.5, background: "white", borderRadius: 1.5,
                              border: "1px solid", borderColor: "divider" }}>
                            <Box>
                              <Typography variant="body2" fontWeight={600}>
                                {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D, YYYY")}
                              </Typography>
                              <Typography variant="caption" color="text.secondary">
                                ${b.dailyRate?.toFixed(2)}/day · {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""}
                              </Typography>
                            </Box>
                            <Typography variant="body2" fontWeight={700} color="success.main">
                              ✅ Paid
                            </Typography>
                          </Stack>

                          {/* Pending extension if any */}
                          {b.extensionPaymentStatus === "PENDING_PAYMENT" && b.pendingExtensionTotal > 0 && (
                            <Stack direction="row" justifyContent="space-between" alignItems="center"
                              sx={{ p: 1.5, background: "#fff8e1", borderRadius: 1.5,
                                border: "1px solid", borderColor: "warning.200" }}>
                              <Box>
                                <Typography variant="body2" fontWeight={600}>Next day</Typography>
                                <Typography variant="caption" color="text.secondary">
                                  Until {b.pendingExtensionEndDate
                                    ? dayjs(b.pendingExtensionEndDate).format("MMM D, YYYY h:mm A")
                                    : "—"}
                                </Typography>
                              </Box>
                              <Typography variant="body2" fontWeight={700} color="warning.dark">
                                ⏳ ${b.pendingExtensionTotal?.toFixed(2)} due
                              </Typography>
                            </Stack>
                          )}
                        </Stack>
                      </Box>

                      {/* Vehicle details */}
                      {vehicle && (
                        <>
                          <Divider/>
                          <Box>
                            <Typography variant="caption" fontWeight={700} color="text.secondary"
                              sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
                              Vehicle
                            </Typography>
                            <Stack direction="row" spacing={1.5} alignItems="center" mt={0.5}
                              sx={{ p: 1.5, background: "white", borderRadius: 2,
                                border: "1px solid", borderColor: "divider" }}>
                              {vehicle.imageUrl && (
                                <Box component="img" src={vehicle.imageUrl}
                                  sx={{ width: 60, height: 44, objectFit: "cover", borderRadius: 1 }}/>
                              )}
                              <Box>
                                <Typography variant="body2" fontWeight={700}>
                                  {vehicle.year} {vehicle.make} {vehicle.model}
                                </Typography>
                                <Typography variant="caption" color="text.secondary">
                                  {b.mileageOption === "UNLIMITED" ? "Unlimited miles" : `${b.milesPerDay} mi/day`}
                                  {b.rideshareBooking ? " · Rideshare permitted" : ""}
                                </Typography>
                              </Box>
                            </Stack>
                          </Box>
                        </>
                      )}
                    </Stack>
                  </Box>
                </Collapse>

                {/* Extend panel */}
                {isExtending && (
                  <Box sx={{ borderTop: "1px solid", borderColor: "divider", p: 2,
                    backgroundColor: "#fafafa" }}>
                    {extendError && <Alert severity="error" sx={{ mb: 2 }}>{extendError}</Alert>}
                    {b.extensionPaymentStatus === "PENDING_ADMIN_APPROVAL" && (
                      <Alert severity="info" sx={{ mb: 2, borderRadius: 2 }}>
                        ⏳ Your extension payment was received and is awaiting approval. Your trip dates will be updated shortly. Questions? Call (469) 215-5413.
                      </Alert>
                    )}
                    {balanceDue > 0.01 && b.extensionPaymentStatus !== "PENDING_ADMIN_APPROVAL" && (
                      <Alert severity="warning" sx={{ mb: 2, borderRadius: 2 }}
                        action={
                          <Button size="small" color="warning" variant="contained"
                            sx={{ fontWeight: 700, textTransform: "none" }}
                            onClick={() => navigate(`/pay-balance/${b.id}`)}>
                            Pay ${balanceDue.toFixed(2)}
                          </Button>
                        }>
                        You have an outstanding balance of <strong>${balanceDue.toFixed(2)}</strong>. Please pay your balance before extending.
                      </Alert>
                    )}
                    {extendSuccess && <Alert severity="success" sx={{ mb: 2 }}>Trip extended!</Alert>}

                    {!extendPreview && !extendSecret && (
                      <Stack spacing={1.5}>
                        <Typography variant="caption" color="text.secondary" fontWeight={700}
                          sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
                          Extend trip
                        </Typography>
                        {!b.stripeSubscriptionId && b.rentalType !== "WEEKLY_SUBSCRIPTION" && (
                          <Alert id={"subscribe-section-" + b.id} severity="info" sx={{ py: 0.5 }}
                            action={
                              <Button size="small" color="info" variant="contained" sx={{ fontWeight: 700, textTransform: "none", whiteSpace: "nowrap" }}
                                onClick={async () => {
                                  if (!window.confirm(`Switch to weekly subscription at $${(b.customWeeklyRate || b.dailyRate * 7).toFixed(2)}/week? Your card will be charged automatically every week.`)) return;
                                  try {
                                    await api.post(`/api/bookings/${b.id}/subscribe-weekly`, { weeklyPrice: b.customWeeklyRate || vehicles[b.vehicleId]?.weeklyRate || b.dailyRate * 7 });
                                    alert("Weekly subscription activated! You will be charged automatically every week.");
                                    window.location.reload();
                                  } catch (e: any) {
                                    alert(e?.response?.data?.error || "Failed to create subscription.");
                                  }
                                }}>
                                Subscribe ${(b.customWeeklyRate || vehicles[b.vehicleId]?.weeklyRate || b.dailyRate * 7).toFixed(2)}/wk
                              </Button>
                            }>
                            Skip daily invoices — switch to weekly auto-pay
                          </Alert>
                        )}
                        {b.stripeSubscriptionId && (
                          <Alert severity="success" sx={{ py: 0.5 }}>
                            ✅ Weekly subscription active — auto-charged ${(b.customWeeklyRate || b.dailyRate * 7).toFixed(2)}/week
                          </Alert>
                        )}
                        <Stack direction="row" spacing={1}>
                          {[1, 2, 3, 7].map(days => (
                            <Button key={days} fullWidth variant="outlined" size="large"
                              disabled={extendLoading}
                              onClick={async () => {
                                setExtendLoading(true); setExtendError(null);
                                const nd = dayjs(b.endDate).add(days, "day");
                                setNewEndDate(nd);
                                try {
                                  const r = await api.post(`/api/bookings/${b.id}/extend-preview`, {
                                    newEndDate: nd.toISOString(), weeklyExtension: days === 7
                                  });
                                  setExtendPreview(r.data);
                                } catch (e: any) {
                                  setExtendError(e?.response?.data?.error || "Dates not available.");
                                } finally { setExtendLoading(false); }
                              }}
                              sx={{ textTransform: "none", fontWeight: 700, py: 1.5,
                                borderRadius: 2, minWidth: 0, fontSize: "1rem" }}>
                              +{days}d
                            </Button>
                          ))}
                        </Stack>
                        <LocalizationProvider dateAdapter={AdapterDayjs}>
                          <DatePicker label="Custom date" value={newEndDate}
                            onChange={(d: Dayjs | null) => { setNewEndDate(d); setExtendPreview(null); }}
                            minDate={dayjs(b.endDate).add(1, "day")}
                            slotProps={{ textField: { fullWidth: true, size: "small" } }}/>
                          <TextField select fullWidth size="small" label="Return time (optional)"
                            value={newDropoffTime}
                            onChange={e => { setNewDropoffTime(e.target.value); setExtendPreview(null); }}
                            SelectProps={{ native: true }}>
                            <option value="">Same as current ({b.dropoffTime || "06:00"})</option>
                            <option value="07:00">7:00 AM</option>
                            <option value="08:00">8:00 AM</option>
                            <option value="09:00">9:00 AM</option>
                            <option value="10:00">10:00 AM</option>
                            <option value="12:00">12:00 PM</option>
                            <option value="14:00">2:00 PM</option>
                            <option value="16:00">4:00 PM</option>
                            <option value="18:00">6:00 PM</option>
                            <option value="20:00">8:00 PM</option>
                            <option value="22:00">10:00 PM</option>
                          </TextField>
                        </LocalizationProvider>
                        {newEndDate && !extendPreview && (
                          <Button fullWidth variant="contained" disabled={extendLoading}
                            onClick={async () => {
                              setExtendLoading(true); setExtendError(null);
                              try {
                                const r = await api.post(`/api/bookings/${b.id}/extend-preview`, {
                                  newEndDate: newEndDate.toISOString(),
                                  dropoffTime: newDropoffTime || b.dropoffTime
                                });
                                setExtendPreview(r.data);
                              } catch (e: any) {
                                setExtendError(e?.response?.data?.error || "Dates not available.");
                              } finally { setExtendLoading(false); }
                            }}
                            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
                            {extendLoading ? "Checking..." : "Check price →"}
                          </Button>
                        )}
                        <Button variant="text" size="small"
                          onClick={() => { setExtendBooking(null); setExtendPreview(null); }}
                          sx={{ textTransform: "none", color: "text.secondary" }}>
                          Cancel
                        </Button>
                      </Stack>
                    )}

                    {extendPreview && !extendSecret && (
                      <Stack spacing={2}>
                        {(() => {
                          const pastDue = Math.max(0,
                            (b.grandTotal||0) - (b.rentalCardPaid||0) - (b.rentalCashPaid||0));
                          const combined = extendPreview.totalCost + pastDue;
                          return (
                            <Box sx={{ background: "#e3f2fd", borderRadius: 2, p: 2 }}>
                              {pastDue > 0.01 && (
                                <Stack direction="row" justifyContent="space-between" mb={0.5}>
                                  <Typography variant="body2" color="error.main" fontWeight={600}>
                                    Past due balance
                                  </Typography>
                                  <Typography variant="body2" color="error.main" fontWeight={600}>
                                    ${pastDue.toFixed(2)}
                                  </Typography>
                                </Stack>
                              )}
                              <Stack direction="row" justifyContent="space-between" mb={0.5}>
                                <Typography variant="body2" color="text.secondary">
                                  +{extendPreview.additionalDays} day{extendPreview.additionalDays > 1 ? "s" : ""}
                                  {" · "}${extendPreview.dailyRate}/day
                                </Typography>
                                <Typography variant="body2">${extendPreview.totalCost.toFixed(2)}</Typography>
                              </Stack>
                              {pastDue > 0.01 && <Divider sx={{ my: 0.5 }}/>}
                              <Stack direction="row" justifyContent="space-between">
                                <Typography fontWeight={700}>Total due</Typography>
                                <Typography variant="h6" fontWeight={700} color="primary.main">
                                  ${combined.toFixed(2)}
                                </Typography>
                              </Stack>
                              <Typography variant="caption" color="text.secondary">
                                New return: {dayjs(extendPreview.newEndDate).format("MMM D, YYYY")} · {newDropoffTime ? newDropoffTime : (b.dropoffTime || "06:00")}
                              </Typography>
                            </Box>
                          );
                        })()}
                        <Stack direction="row" spacing={1}>
                          <Button variant="outlined"
                            onClick={() => { setExtendPreview(null); setNewEndDate(null); }}
                            sx={{ textTransform: "none", borderRadius: 2 }}>
                            Back
                          </Button>
                          <Button fullWidth variant="contained" size="large" disabled={extendLoading}
                            onClick={async () => {
                              setExtendLoading(true);
                              const pastDue = Math.max(0,
                                (b.grandTotal||0)-(b.rentalCardPaid||0)-(b.rentalCashPaid||0));
                              const combined = extendPreview.totalCost + pastDue;
                              try {
                                const r = await api.post("/api/payments/create-intent", {
                                  amount: combined, bookingId: b.id, type: "extension"
                                });
                                setExtendSecret(r.data.clientSecret);
                              } catch { setExtendError("Failed to initialize payment."); }
                              finally { setExtendLoading(false); }
                            }}
                            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.5 }}>
                            {extendLoading ? <CircularProgress size={20} color="inherit"/> :
                              `Pay $${(extendPreview.totalCost + Math.max(0,
                                (b.grandTotal||0)-(b.rentalCardPaid||0)-(b.rentalCashPaid||0))
                              ).toFixed(2)} →`}
                          </Button>
                        </Stack>
                      </Stack>
                    )}

                    {extendSecret && (
                      <Elements stripe={stripePromise} options={{ clientSecret: extendSecret }}>
                        <PaymentForm
                          depositAmount={(extendPreview?.totalCost || 0) + Math.max(0,
                            (extendBooking?.grandTotal||0)-(extendBooking?.rentalCardPaid||0)-(extendBooking?.rentalCashPaid||0))}
                          label="💳 Extension Payment"
                          onSuccess={async () => {
                            try {
                              const extRes = await api.post(`/api/bookings/${b.id}/extend-customer`, {
                                newEndDate: newEndDate.toISOString(),
                                weeklyExtension: !!extendPreview?.weeklyExtension
                              });
                              if (extRes.data?.status === "renewal_pending") {
                                setExtendBooking(null); setExtendSecret(null);
                                alert("Payment received! Extension pending admin approval.");
                              } else {
                                setExtendSuccess(true); setExtendBooking(null);
                              }
                              reload();
                            } catch { setExtendError("Payment succeeded but extension failed. Contact support."); }
                          }}
                          onError={msg => setExtendError(msg)}
                          onBack={() => setExtendSecret(null)}/>
                      </Elements>
                    )}
                  </Box>
                )}
              </Paper>
            );
          })}
        </Stack>
      )}

      {/* Empty state */}
      {!loadingBookings && activeBookings.length === 0 && (
        <Paper sx={{ p: 4, borderRadius: 3, textAlign: "center", mb: 3 }}>
          <Typography fontSize="3rem" mb={1}>🚗</Typography>
          <Typography variant="h6" fontWeight={700} mb={0.5}>No active bookings</Typography>
          <Typography color="text.secondary" mb={2}>Ready for your next adventure?</Typography>
          <Button variant="contained" startIcon={<DirectionsCarIcon/>}
            onClick={() => navigate("/vehicles")}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
            Browse vehicles
          </Button>
        </Paper>
      )}

      {/* ── Trip History ── */}
      {completedBookings.length > 0 && (
        <Paper sx={{ borderRadius: 3, overflow: "hidden", mb: 2 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center"
            sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider" }}>
            <Stack direction="row" spacing={1} alignItems="center">
              <HistoryIcon fontSize="small" color="action"/>
              <Typography variant="subtitle1" fontWeight={700}>Trip history</Typography>
            </Stack>
            <Button size="small" onClick={() => setShowAllPast(!showAllPast)}
              sx={{ textTransform: "none", color: "primary.main" }}>
              {showAllPast ? "Show less" : `All ${completedBookings.length} trips`}
            </Button>
          </Stack>
          {(showAllPast ? completedBookings : completedBookings.slice(0, 3)).map((b: any, i: number) => {
            const vehicle = vehicles[b.vehicleId];
            return (
              <Box key={b.id} sx={{ p: 2,
                borderBottom: i < (showAllPast ? completedBookings.length - 1 : Math.min(2, completedBookings.length - 1))
                  ? "1px solid" : "none",
                borderColor: "divider" }}>
                <Stack direction="row" spacing={1.5} alignItems="center">
                  <Avatar sx={{ width: 36, height: 36, backgroundColor: "grey.100",
                    color: "grey.600", fontSize: "0.75rem", fontWeight: 700 }}>
                    {vehicle ? `${vehicle.make?.[0] || ""}${vehicle.model?.[0] || ""}` : "🚗"}
                  </Avatar>
                  <Box flex={1} minWidth={0}>
                    <Typography variant="body2" fontWeight={600} noWrap>
                      {vehicle ? `${vehicle.year} ${vehicle.make} ${vehicle.model}` : `#${b.id?.slice(-8).toUpperCase()}`}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D, YYYY")}
                      {" · "}{b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""}
                      {b.dailyRate ? ` · $${b.dailyRate}/day` : ""}
                    </Typography>
                  </Box>
                  <Chip label="Completed" size="small" color="default"
                    icon={<CheckCircleIcon sx={{ fontSize: "0.75rem !important" }}/>}
                    sx={{ fontSize: "0.6rem", height: 18 }}/>
                </Stack>
              </Box>
            );
          })}
        </Paper>
      )}

      {/* Need help */}
      <Paper sx={{ p: 2, borderRadius: 2, background: "#f8faff",
        border: "1px solid", borderColor: "primary.100" }}>
        <Typography variant="body2" fontWeight={700} mb={0.5}>Need help?</Typography>
        <Typography variant="caption" color="text.secondary" display="block" mb={1}>
          Call or text us anytime — we're here to help.
        </Typography>
        <Stack direction="row" spacing={1}>
          <Button size="small" variant="outlined" href="tel:+14692155413"
            sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.75rem" }}>
            📞 (469) 215-5413
          </Button>
          <Button size="small" variant="outlined" href="mailto:support@drivemcr.com"
            sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.75rem" }}>
            ✉️ Email us
          </Button>
        </Stack>
      </Paper>
    </Box>
  );
};

export default DashboardPage;
