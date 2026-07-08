import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Box, Typography, Button, Stack, Paper, Chip, CircularProgress,
  Alert, Divider, Card, CardContent, Avatar
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import AssignmentIcon    from "@mui/icons-material/Assignment";
import AdminPanelSettingsIcon from "@mui/icons-material/AdminPanelSettings";
import AddCircleIcon     from "@mui/icons-material/AddCircle";
import ReceiptIcon       from "@mui/icons-material/Receipt";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import dayjs, { Dayjs } from "dayjs";
import { DatePicker } from "@mui/x-date-pickers/DatePicker";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import { loadStripe } from "@stripe/stripe-js";
import { Elements } from "@stripe/react-stripe-js";
import { PaymentForm } from "../components/BookingDialog";
const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "");

const statusColor = (s: string): "success"|"warning"|"error"|"default" => {
  if (["CONFIRMED"].includes(s))  return "success";
  if (["REQUESTED","LICENSE_REVIEW"].includes(s)) return "warning";
  if (["CANCELLED","REJECTED"].includes(s)) return "error";
  return "default";
};

const DashboardPage: React.FC = () => {
  const navigate = useNavigate();
  const { userId, roles } = useAuth() as any;
  const isAdmin = roles?.includes("ADMIN") || roles?.includes("DELEGATE_MANAGER");

  const [bookings,        setBookings]        = useState<any[]>([]);
  const [loadingBookings, setLoadingBookings] = useState(true);
  const [showAll,         setShowAll]         = useState(false);
  const [extendBooking,   setExtendBooking]   = useState<any>(null);
  const [newEndDate,      setNewEndDate]      = useState<any>(null);
  const [extendPreview,   setExtendPreview]   = useState<any>(null);
  const [extendLoading,   setExtendLoading]   = useState(false);
  const [extendError,     setExtendError]     = useState<string|null>(null);
  const [extendSuccess,   setExtendSuccess]   = useState(false);
  const [extendSecret,    setExtendSecret]    = useState<string|null>(null);
  const [userName,        setUserName]        = useState("");

  useEffect(() => {
    if (!userId) return;
    api.get(`/api/bookings/user/${userId}`)
      .then(r => setBookings(Array.isArray(r.data) ? r.data : []))
      .catch(() => {})
      .finally(() => setLoadingBookings(false));
    if (userId) {
      api.get(`/api/auth/admin/users/${userId}`)
        .then(r => setUserName(r.data?.name || r.data?.email || ""))
        .catch(() => {});
    }
  }, []);

  const activeBookings   = bookings.filter(b => ["CONFIRMED","REQUESTED","LICENSE_REVIEW"].includes(b.status));
  const completedBookings = bookings.filter(b => b.status === "COMPLETED");
  const totalRides        = completedBookings.length;
  const totalDays         = completedBookings.reduce((sum: number, b: any) => sum + (b.rentalDays || 0), 0);
  const inactiveBookings = bookings.filter(b => !["CONFIRMED","REQUESTED","LICENSE_REVIEW"].includes(b.status));
  const displayBookings  = showAll ? bookings : activeBookings;

  const pendingBooking = activeBookings.find(b => ["LICENSE_REVIEW","REQUESTED"].includes(b.status));

  return (
    <Box sx={{ maxWidth: 900, mx: "auto", px: 2, py: 4 }}>
      {/* Welcome */}
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h5" fontWeight={700}>
            Welcome back{userName ? `, ${userName.split(" ")[0]}` : ""}! 👋
          </Typography>
          <Typography color="text.secondary">
            {activeBookings.length > 0 ? `You have ${activeBookings.length} active booking${activeBookings.length > 1 ? "s" : ""}` : "Ready to book your next ride?"}
          </Typography>
        </Box>
        <Button variant="contained" startIcon={<DirectionsCarIcon/>}
          onClick={() => navigate("/vehicles")}
          sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
          Browse Vehicles
        </Button>
      </Stack>

      {/* Stats bar */}
      {bookings.length > 0 && (
        <Stack direction="row" spacing={2} mb={3}>
          {[
            { label: "Total Rides", value: totalRides, icon: "🚗" },
            { label: "Days Rented", value: totalDays, icon: "📅" },
            { label: "Active",      value: activeBookings.length, icon: "✅" },
            { label: "Total Bookings", value: bookings.length, icon: "📋" },
          ].map(stat => (
            <Paper key={stat.label} sx={{ flex: 1, p: 2, borderRadius: 2, textAlign: "center", border: "1px solid", borderColor: "divider" }}>
              <Typography fontSize="1.5rem">{stat.icon}</Typography>
              <Typography variant="h6" fontWeight={700}>{stat.value}</Typography>
              <Typography variant="caption" color="text.secondary">{stat.label}</Typography>
            </Paper>
          ))}
        </Stack>
      )}

      {/* Pending booking CTA */}
      {pendingBooking && (
        <Alert severity={pendingBooking.status === "LICENSE_REVIEW" ? "warning" : "success"}
          sx={{ mb: 3, borderRadius: 2 }}
          action={
            <Button color="inherit" size="small" fontWeight={700}
              onClick={() => navigate(`/book/${pendingBooking.vehicleId}?resume=${pendingBooking.id}`)}>
              {pendingBooking.status === "LICENSE_REVIEW" ? "Check Status" : "Continue →"}
            </Button>
          }>
          {pendingBooking.status === "LICENSE_REVIEW"
            ? "🕐 Your driver license is under review. We'll notify you once approved."
            : "✅ Your driver license is approved! Complete your booking now."}
        </Alert>
      )}

      {/* Admin quick links */}
      {isAdmin && (
        <Paper sx={{ p: 2, mb: 3, borderRadius: 2, backgroundColor: "primary.50", border: "1px solid", borderColor: "primary.200" }}>
          <Typography variant="subtitle1" fontWeight={700} mb={1.5}>⚡ Admin Quick Links</Typography>
          <Stack direction="row" spacing={1} flexWrap="wrap">
            {[
              { label: "Bookings",    icon: <AssignmentIcon/>,          path: "/admin" },
              { label: "Financials",  icon: <ReceiptIcon/>,             path: "/admin/financials" },
              { label: "Audit Monitor", icon: <AdminPanelSettingsIcon/>, path: "/admin" },
            ].map(item => (
              <Button key={item.label} variant="outlined" size="small" startIcon={item.icon}
                onClick={() => navigate(item.path)}
                sx={{ textTransform: "none", borderRadius: 2 }}>
                {item.label}
              </Button>
            ))}
          </Stack>
        </Paper>
      )}

      {/* Bookings */}
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Typography variant="h6" fontWeight={700}>My Bookings</Typography>
        <Stack direction="row" spacing={1} alignItems="center">
          {inactiveBookings.length > 0 && (
            <Button size="small" variant="text" onClick={() => setShowAll(!showAll)}
              sx={{ textTransform: "none", fontSize: "0.8rem" }}>
              {showAll ? "Show Active Only" : `Show All (${bookings.length})`}
            </Button>
          )}
        </Stack>
      </Stack>

      {loadingBookings ? (
        <Box display="flex" justifyContent="center" py={4}><CircularProgress/></Box>
      ) : displayBookings.length === 0 ? (
        <Paper sx={{ p: 4, textAlign: "center", borderRadius: 2 }}>
          <Typography color="text.secondary" mb={2}>No active bookings yet.</Typography>
          <Button variant="contained" onClick={() => navigate("/vehicles")}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            Book Your First Ride
          </Button>
        </Paper>
      ) : (
        <Stack spacing={2}>
          {displayBookings.map(b => (
            <Paper key={b.id} sx={{ p: 2, borderRadius: 2, border: "1px solid", borderColor: "divider" }}>
              <Stack spacing={1.5}>
                <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                  <Box flex={1} minWidth={0}>
                    <Stack direction="row" spacing={1} alignItems="center" mb={0.5} flexWrap="wrap">
                      <Typography fontWeight={700} fontSize="0.9rem">#{b.id?.slice(-8).toUpperCase()}</Typography>
                      <Chip label={b.status} size="small" color={statusColor(b.status)}/>
                    </Stack>
                    <Typography variant="body2" color="text.secondary">
                      {b.startDate ? dayjs(b.startDate).format("MMM D") : "—"} → {b.endDate ? dayjs(b.endDate).format("MMM D, YYYY") : "—"}
                      {" · "}{b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""} · {b.rentalType}
                    </Typography>
                    <Typography variant="body2" fontWeight={600} color="primary.main" mt={0.5}>
                      ${b.grandTotal?.toFixed(2) || "—"}
                    </Typography>
                  </Box>
                </Stack>
                <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                  {b.status === "LICENSE_REVIEW" && (
                    <Button size="small" variant="contained" color="warning"
                      onClick={() => navigate(`/book/${b.vehicleId}?resume=${b.id}`)}
                      sx={{ textTransform: "none", fontWeight: 700, fontSize: "0.75rem", borderRadius: 2 }}>
                      🕐 Check Status
                    </Button>
                  )}
                  {b.status === "REQUESTED" && (
                    <Button size="small" variant="contained" color="success"
                      onClick={() => navigate(`/pay/${b.id}`)}
                      sx={{ textTransform: "none", fontWeight: 700, fontSize: "0.75rem", borderRadius: 2 }}>
                      💳 Pay Now
                    </Button>
                  )}
                  {["CONFIRMED","REQUESTED"].includes(b.status) && (
                    <Button size="small" variant="outlined"
                      onClick={() => navigate(`/bookings/${b.id}/audit`)}
                      sx={{ textTransform: "none", fontSize: "0.75rem", borderRadius: 2 }}>
                      Trip Audit
                    </Button>
                  )}
                  {b.status === "CONFIRMED" && (
                    <Button size="small" variant="outlined" color="secondary"
                      onClick={() => { setExtendBooking(b); setExtendPreview(null); setNewEndDate(null); setExtendError(null); setExtendSecret(null); }}
                      sx={{ textTransform: "none", fontSize: "0.75rem", borderRadius: 2 }}>
                      📅 Extend
                    </Button>
                  )}
                  {b.status === "CONFIRMED" && (b.extensionPaymentStatus === "PENDING_PAYMENT" || b.extensionPaymentStatus === "BALANCE_DUE") && (
                    <Button size="small" variant="contained" color="error"
                      onClick={() => navigate(`/pay-extension/${b.id}`)}
                      sx={{ textTransform: "none", fontWeight: 700, fontSize: "0.75rem", borderRadius: 2 }}>
                      🚨 Pay Now — Balance Due
                    </Button>
                  )}
                  {b.status === "CONFIRMED" && (b.grandTotal - (b.rentalCashPaid || 0) - (b.rentalCardPaid || 0)) > 0.01 && b.extensionPaymentStatus !== "PENDING_PAYMENT" && b.extensionPaymentStatus !== "BALANCE_DUE" && (
                    <Button size="small" variant="contained" color="error"
                      onClick={() => navigate(`/pay-balance/${b.id}`)}
                      sx={{ textTransform: "none", fontWeight: 700, fontSize: "0.75rem", borderRadius: 2 }}>
                      💳 Pay Balance ${((b.grandTotal || 0) - (b.rentalCashPaid || 0) - (b.rentalCardPaid || 0)).toFixed(2)}
                    </Button>
                  )}
                </Stack>
              </Stack>
            </Paper>
          ))}
        </Stack>
      )}
      {/* Extend Trip Dialog */}
      {extendBooking && (
        <Paper sx={{ p: { xs: 2, sm: 3 }, mt: 3, borderRadius: 2, border: "1px solid", borderColor: "primary.200",
          maxWidth: "100%", overflow: "hidden" }}>
          <Typography variant="h6" fontWeight={700} mb={1}>📅 Extend Trip #{extendBooking.id?.slice(-8).toUpperCase()}</Typography>
          {extendError && <Alert severity="error" sx={{ mb: 2 }}>{extendError}</Alert>}
          {extendSuccess && <Alert severity="success" sx={{ mb: 2 }}>Trip extended successfully!</Alert>}

      {/* Outstanding balance alert */}
      {displayBookings.some((b: any) =>
        b.extensionPaymentStatus === "PENDING_PAYMENT" ||
        b.extensionPaymentStatus === "BALANCE_DUE") && (
        <Alert severity="error" sx={{ mb: 2 }}
          action={
            <Button color="inherit" size="small" fontWeight={700}
              onClick={() => {
                const b = displayBookings.find((b: any) =>
                  b.extensionPaymentStatus === "PENDING_PAYMENT" ||
                  b.extensionPaymentStatus === "BALANCE_DUE");
                if (b) navigate(`/pay-extension/${b.id}`);
              }}>
              Pay Now →
            </Button>
          }>
          <strong>Outstanding balance</strong> — You have an unpaid extension. Please pay to keep your booking active.
        </Alert>
      )}
          {!extendPreview && !extendSecret && (
            <Stack spacing={2}>
              <Typography variant="body2" color="text.secondary">
                Current end: <strong>{dayjs(extendBooking.endDate).format("MMM D, YYYY")}</strong> · No deposit required
              </Typography>

              {/* Quick extend buttons */}
              <Typography variant="caption" color="text.secondary" fontWeight={600}>Quick options:</Typography>
              <Stack direction="row" spacing={1}>
                {[1, 2, 3, 7].map(days => (
                  <Button key={days} fullWidth variant="outlined" size="large"
                    disabled={extendLoading}
                    onClick={async () => {
                      setExtendLoading(true); setExtendError(null);
                      const nd = dayjs(extendBooking.endDate).add(days, "day");
                      setNewEndDate(nd);
                      try {
                        const r = await api.post(`/api/bookings/${extendBooking.id}/extend-preview`, {
                          newEndDate: nd.toISOString(), weeklyExtension: days === 7
                        });
                        setExtendPreview(r.data);
                      } catch (e: any) {
                        setExtendError(e?.response?.data?.error || "Dates not available.");
                      } finally { setExtendLoading(false); }
                    }}
                    sx={{ textTransform: "none", fontWeight: 700, fontSize: "1rem",
                      py: 1.5, borderRadius: 2, minWidth: 0 }}>
                    +{days}d
                  </Button>
                ))}
              </Stack>

              {/* Custom date */}
              <LocalizationProvider dateAdapter={AdapterDayjs}>
                <DatePicker label="Custom date" value={newEndDate}
                  onChange={(d: Dayjs | null) => { setNewEndDate(d); setExtendPreview(null); }}
                  minDate={dayjs(extendBooking.endDate).add(1, "day")}
                  slotProps={{ textField: { fullWidth: true, size: "small" } }}/>
              </LocalizationProvider>
              {newEndDate && (
                <Button fullWidth variant="contained" disabled={extendLoading}
                  onClick={async () => {
                    setExtendLoading(true); setExtendError(null);
                    try {
                      const r = await api.post(`/api/bookings/${extendBooking.id}/extend-preview`, {
                        newEndDate: newEndDate.toISOString()
                      });
                      setExtendPreview(r.data);
                    } catch (e: any) {
                      setExtendError(e?.response?.data?.error || "Dates not available.");
                    } finally { setExtendLoading(false); }
                  }}
                  sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
                  {extendLoading ? "Checking..." : "Check Price →"}
                </Button>
              )}
              <Button variant="text" size="small" onClick={() => setExtendBooking(null)}
                sx={{ textTransform: "none", color: "text.secondary" }}>Cancel</Button>
            </Stack>
          )}
          {extendPreview && !extendSecret && (
            <Stack spacing={2}>
              <Alert severity="success">✅ Dates available!</Alert>
              {(() => {
                const pastDue = Math.max(0,
                  (extendBooking.grandTotal || 0) -
                  (extendBooking.rentalCardPaid || 0) -
                  (extendBooking.rentalCashPaid || 0));
                const extensionTotal = extendPreview.totalCost;
                const combinedTotal  = extensionTotal + pastDue;
                return (
                  <Box sx={{ backgroundColor: "grey.50", borderRadius: 2, p: 2 }}>
                    {pastDue > 0.01 && (
                      <Stack direction="row" justifyContent="space-between" mb={0.5}>
                        <Typography variant="body2" color="error.main" fontWeight={600}>⚠️ Past due balance</Typography>
                        <Typography variant="body2" color="error.main" fontWeight={600}>${pastDue.toFixed(2)}</Typography>
                      </Stack>
                    )}
                    <Stack direction="row" justifyContent="space-between" mb={0.5}>
                      <Typography variant="body2" color="text.secondary">+{extendPreview.additionalDays} day{extendPreview.additionalDays > 1 ? "s" : ""} extension</Typography>
                      <Typography variant="body2">${extensionTotal.toFixed(2)}</Typography>
                    </Stack>
                    {pastDue > 0.01 && <Divider sx={{ my: 0.5 }}/>}
                    <Stack direction="row" justifyContent="space-between">
                      <Typography fontWeight={700}>{pastDue > 0.01 ? "Total due now" : "Extension cost"}</Typography>
                      <Typography variant="h5" fontWeight={700} color="primary.main">${combinedTotal.toFixed(2)}</Typography>
                    </Stack>
                    {pastDue > 0.01 && (
                      <Typography variant="caption" color="error.main">
                        Includes ${pastDue.toFixed(2)} past due balance + ${extensionTotal.toFixed(2)} extension
                      </Typography>
                    )}
                  </Box>
                );
              })()}
              <Stack direction="row" spacing={1}>
                <Button variant="outlined" onClick={() => setExtendPreview(null)} sx={{ textTransform: "none" }}>Back</Button>
                <Button fullWidth variant="contained" disabled={extendLoading}
                  onClick={async () => {
                    setExtendLoading(true);
                    const pastDue = Math.max(0,
                      (extendBooking.grandTotal || 0) -
                      (extendBooking.rentalCardPaid || 0) -
                      (extendBooking.rentalCashPaid || 0));
                    const combinedTotal = extendPreview.totalCost + pastDue;
                    try {
                      const r = await api.post("/api/payments/create-intent", {
                        amount: combinedTotal,
                        bookingId: extendBooking.id,
                        type: "extension"
                      });
                      setExtendSecret(r.data.clientSecret);
                    } catch { setExtendError("Failed to initialize payment."); }
                    finally { setExtendLoading(false); }
                  }}
                  sx={{ textTransform: "none", fontWeight: 700 }}>
                  {extendLoading ? "..." : `Pay $${(extendPreview.totalCost + Math.max(0, (extendBooking.grandTotal||0)-(extendBooking.rentalCardPaid||0)-(extendBooking.rentalCashPaid||0))).toFixed(2)} to Extend`}
                </Button>
              </Stack>
            </Stack>
          )}
          {extendSecret && (
            <Elements stripe={stripePromise} options={{ clientSecret: extendSecret }}>
              <PaymentForm depositAmount={(extendPreview?.totalCost || 0) + Math.max(0, (extendBooking?.grandTotal||0)-(extendBooking?.rentalCardPaid||0)-(extendBooking?.rentalCashPaid||0))}
                label={`💳 Extension Payment — $${((extendPreview?.totalCost || 0) + Math.max(0, (extendBooking?.grandTotal||0)-(extendBooking?.rentalCardPaid||0)-(extendBooking?.rentalCashPaid||0))).toFixed(2)}`}
                onSuccess={async () => {
                  try {
                    const extRes = await api.post(`/api/bookings/${extendBooking.id}/extend-customer`, {
                      newEndDate: newEndDate.toISOString(),
                      weeklyExtension: !!extendPreview?.weeklyExtension
                    });
                    if (extRes.data?.status === "renewal_pending") {
                      setExtendSuccess(false);
                      setExtendBooking(null);
                      setExtendSecret(null);
                      setExtendError("");
                      // Show renewal pending message
                      alert("✅ Payment received! Your extension request is pending admin approval. You'll receive a new rental agreement to sign shortly.");
                    } else {
                      setExtendSuccess(true);
                      setExtendBooking(null);
                    }
                    api.get(`/api/bookings/user/${userId}`).then(r => setBookings(Array.isArray(r.data) ? r.data : [])).catch(() => {});
                  } catch { setExtendError("Payment succeeded but extension failed. Contact support."); }
                }}
                onError={msg => setExtendError(msg)}
                onBack={() => setExtendSecret(null)} />
            </Elements>
          )}
        </Paper>
      )}
    </Box>
  );
};

export default DashboardPage;
