import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Box, Typography, Button, Stack, Paper, Chip, CircularProgress,
  Alert, Divider, IconButton
} from "@mui/material";
import DirectionsCarIcon      from "@mui/icons-material/DirectionsCar";
import AssignmentIcon         from "@mui/icons-material/Assignment";
import AdminPanelSettingsIcon from "@mui/icons-material/AdminPanelSettings";
import ReceiptIcon            from "@mui/icons-material/Receipt";
import CalendarMonthIcon      from "@mui/icons-material/CalendarMonth";
import ChatIcon               from "@mui/icons-material/Chat";
import PaymentIcon            from "@mui/icons-material/Payment";
import DescriptionIcon        from "@mui/icons-material/Description";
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

  const reload = () => api.get(`/api/bookings/user/${userId}`)
    .then(r => setBookings(Array.isArray(r.data) ? r.data : []))
    .catch(() => {});

  useEffect(() => {
    if (!userId) return;
    api.get(`/api/bookings/user/${userId}`)
      .then(r => setBookings(Array.isArray(r.data) ? r.data : []))
      .catch(() => {})
      .finally(() => setLoadingBookings(false));
    api.get(`/api/auth/admin/users/${userId}`)
      .then(r => setUserName(r.data?.name || r.data?.email || ""))
      .catch(() => {});
  }, [userId]);

  const activeBookings    = bookings.filter(b => ["CONFIRMED","REQUESTED","LICENSE_REVIEW"].includes(b.status));
  const completedBookings = bookings.filter(b => b.status === "COMPLETED");
  const totalRides        = completedBookings.length;
  const totalDays         = completedBookings.reduce((sum: number, b: any) => sum + (b.rentalDays || 0), 0);
  const displayBookings   = showAll ? bookings : activeBookings;
  const pendingBooking    = activeBookings.find(b => ["LICENSE_REVIEW","REQUESTED"].includes(b.status));

  // Any booking with outstanding balance
  const balanceBooking = activeBookings.find(b =>
    (b.extensionPaymentStatus === "PENDING_PAYMENT" || b.extensionPaymentStatus === "BALANCE_DUE") ||
    ((b.grandTotal - (b.rentalCardPaid||0) - (b.rentalCashPaid||0)) > 0.01)
  );

  if (loadingBookings) return (
    <Box display="flex" justifyContent="center" mt={8}><CircularProgress/></Box>
  );

  return (
    <Box sx={{ maxWidth: 600, mx: "auto", px: 2, py: 3 }}>

      {/* Hero header */}
      <Box sx={{ background: "linear-gradient(135deg, #1565C0 0%, #1976D2 100%)",
        borderRadius: 3, p: 3, mb: 2, color: "white" }}>
        <Stack direction="row" justifyContent="space-between" alignItems="flex-start" mb={2}>
          <Box>
            <Typography variant="body2" sx={{ opacity: 0.75, mb: 0.5 }}>Welcome back</Typography>
            <Typography variant="h5" fontWeight={700}>
              {userName ? userName.split(" ")[0] : "there"} 👋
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
            { label: "Rides", value: totalRides },
            { label: "Days", value: totalDays },
            { label: "Active", value: activeBookings.length },
          ].map(s => (
            <Box key={s.label} sx={{ flex: 1, background: "rgba(255,255,255,0.15)",
              borderRadius: 2, p: 1.5, textAlign: "center" }}>
              <Typography variant="h6" fontWeight={700}>{s.value}</Typography>
              <Typography variant="caption" sx={{ opacity: 0.8 }}>{s.label}</Typography>
            </Box>
          ))}
        </Stack>
      </Box>

      {/* Outstanding balance alert */}
      {balanceBooking && (
        <Paper sx={{ p: 2, mb: 2, borderRadius: 2, backgroundColor: "#ffebee",
          border: "1px solid #ffcdd2" }}>
          <Stack direction="row" alignItems="center" spacing={1.5}>
            <PaymentIcon sx={{ color: "error.main", flexShrink: 0 }}/>
            <Box flex={1}>
              <Typography variant="body2" fontWeight={700} color="error.main">
                Balance due
              </Typography>
              <Typography variant="caption" color="error.main">
                Pay now to keep your trip active
              </Typography>
            </Box>
            <Button variant="contained" color="error" size="small"
              onClick={() => navigate(`/pay-extension/${balanceBooking.id}`)}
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
            sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
            Admin
          </Typography>
          <Stack direction="row" spacing={1} mt={1} flexWrap="wrap" useFlexGap>
            {[
              { label: "Bookings", icon: <AssignmentIcon fontSize="small"/>, path: "/admin" },
              { label: "Financials", icon: <ReceiptIcon fontSize="small"/>, path: "/admin/financials" },
              { label: "Audit", icon: <AdminPanelSettingsIcon fontSize="small"/>, path: "/admin" },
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

      {/* Active bookings */}
      {activeBookings.length > 0 && (
        <Stack spacing={2} mb={2}>
          {activeBookings.map((b: any) => {
            const balanceDue = Math.max(0, (b.grandTotal||0) - (b.rentalCardPaid||0) - (b.rentalCashPaid||0));
            const isExtending = extendBooking?.id === b.id;
            return (
              <Paper key={b.id} sx={{ borderRadius: 3, overflow: "hidden",
                border: "1px solid", borderColor: "primary.200" }}>
                {/* Card header */}
                <Box sx={{ p: 2, background: "#f8faff" }}>
                  <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                    <Box>
                      <Typography variant="caption" color="text.secondary" fontWeight={600}
                        sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
                        #{b.id?.slice(-8).toUpperCase()}
                      </Typography>
                      <Typography variant="h6" fontWeight={700} sx={{ lineHeight: 1.2 }}>
                        {b.vehicleName || b.vehicleId?.slice(-6)}
                      </Typography>
                    </Box>
                    <Chip label={b.status} color={statusColor(b.status)} size="small"
                      sx={{ fontWeight: 700 }}/>
                  </Stack>
                </Box>

                <Divider/>

                {/* Dates */}
                <Box sx={{ p: 2 }}>
                  <Stack direction="row" spacing={1.5} mb={2}>
                    <Box sx={{ flex: 1, background: "#f5f5f5", borderRadius: 2, p: 1.5 }}>
                      <Typography variant="caption" color="text.secondary">Pick up</Typography>
                      <Typography variant="body2" fontWeight={700}>
                        {dayjs(b.startDate).format("MMM D, YYYY")}
                      </Typography>
                    </Box>
                    <Box sx={{ flex: 1, background: "#e3f2fd", borderRadius: 2, p: 1.5 }}>
                      <Typography variant="caption" color="text.secondary">Return by</Typography>
                      <Typography variant="body2" fontWeight={700} color="primary.main">
                        {dayjs(b.endDate).format("MMM D")} · {b.dropoffTime || "6:00 PM"}
                      </Typography>
                    </Box>
                  </Stack>

                  {/* Total */}
                  <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
                    <Typography variant="body2" color="text.secondary">
                      {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""} · ${b.dailyRate}/day
                    </Typography>
                    <Typography variant="h6" fontWeight={700} color="primary.main">
                      ${b.grandTotal?.toFixed(2)}
                    </Typography>
                  </Stack>

                  {/* Action buttons */}
                  <Stack direction="row" spacing={1}>
                    <Button fullWidth variant="outlined" size="medium"
                      startIcon={<DescriptionIcon/>}
                      onClick={() => navigate(`/bookings/${b.id}/audit`)}
                      sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.8rem" }}>
                      Audit
                    </Button>
                    {b.status === "CONFIRMED" && (
                      <Button fullWidth variant="outlined" size="medium"
                        startIcon={<CalendarMonthIcon/>}
                        onClick={() => {
                          setExtendBooking(isExtending ? null : b);
                          setExtendPreview(null);
                          setExtendError(null);
                          setExtendSecret(null);
                          setNewEndDate(null);
                        }}
                        sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.8rem",
                          backgroundColor: isExtending ? "primary.main" : "transparent",
                          color: isExtending ? "white" : "primary.main" }}>
                        Extend
                      </Button>
                    )}
                    {(b.extensionPaymentStatus === "PENDING_PAYMENT" ||
                      b.extensionPaymentStatus === "BALANCE_DUE" || balanceDue > 0.01) && (
                      <Button fullWidth variant="contained" color="error" size="medium"
                        startIcon={<PaymentIcon/>}
                        onClick={() => navigate(`/pay-extension/${b.id}`)}
                        sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.8rem",
                          fontWeight: 700 }}>
                        Pay
                      </Button>
                    )}
                    {b.status === "CONFIRMED" && balanceDue <= 0.01 &&
                      b.extensionPaymentStatus === "PAID" && (
                      <Button fullWidth variant="outlined" size="medium"
                        startIcon={<PaymentIcon/>}
                        onClick={() => navigate(`/pay-balance/${b.id}`)}
                        sx={{ textTransform: "none", borderRadius: 2, fontSize: "0.8rem" }}>
                        Pay balance
                      </Button>
                    )}
                  </Stack>
                </Box>

                {/* Extend panel */}
                {isExtending && (
                  <Box sx={{ borderTop: "1px solid", borderColor: "divider", p: 2,
                    backgroundColor: "#fafafa" }}>
                    {extendError && <Alert severity="error" sx={{ mb: 2 }}>{extendError}</Alert>}
                    {extendSuccess && <Alert severity="success" sx={{ mb: 2 }}>Trip extended!</Alert>}

                    {!extendPreview && !extendSecret && (
                      <Stack spacing={1.5}>
                        <Typography variant="caption" color="text.secondary" fontWeight={700}
                          sx={{ textTransform: "uppercase", letterSpacing: 0.5 }}>
                          Quick extend
                        </Typography>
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
                        </LocalizationProvider>
                        {newEndDate && !extendPreview && (
                          <Button fullWidth variant="contained" disabled={extendLoading}
                            onClick={async () => {
                              setExtendLoading(true); setExtendError(null);
                              try {
                                const r = await api.post(`/api/bookings/${b.id}/extend-preview`, {
                                  newEndDate: newEndDate.toISOString()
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
                                New return: {dayjs(extendPreview.newEndDate).format("MMM D, YYYY")}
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
                                (b.grandTotal||0) - (b.rentalCardPaid||0) - (b.rentalCashPaid||0));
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
                          label={`💳 Extension Payment`}
                          onSuccess={async () => {
                            try {
                              const extRes = await api.post(`/api/bookings/${b.id}/extend-customer`, {
                                newEndDate: newEndDate.toISOString(),
                                weeklyExtension: !!extendPreview?.weeklyExtension
                              });
                              if (extRes.data?.status === "renewal_pending") {
                                setExtendBooking(null);
                                setExtendSecret(null);
                                alert("Payment received! Extension pending admin approval.");
                              } else {
                                setExtendSuccess(true);
                                setExtendBooking(null);
                              }
                              reload();
                            } catch { setExtendError("Payment succeeded but extension failed. Contact support."); }
                          }}
                          onError={msg => setExtendError(msg)}
                          onBack={() => setExtendSecret(null)} />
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
        <Paper sx={{ p: 4, borderRadius: 3, textAlign: "center", mb: 2 }}>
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

      {/* Past bookings */}
      {completedBookings.length > 0 && (
        <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center"
            sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider" }}>
            <Typography variant="subtitle1" fontWeight={700}>Past bookings</Typography>
            <Button size="small" onClick={() => setShowAll(!showAll)}
              sx={{ textTransform: "none", color: "primary.main" }}>
              {showAll ? "Show less" : `Show all (${completedBookings.length})`}
            </Button>
          </Stack>
          {(showAll ? completedBookings : completedBookings.slice(0, 3)).map((b: any, i: number) => (
            <Box key={b.id} sx={{ p: 2,
              borderBottom: i < (showAll ? completedBookings.length - 1 : Math.min(2, completedBookings.length - 1))
                ? "1px solid" : "none",
              borderColor: "divider" }}>
              <Stack direction="row" justifyContent="space-between" alignItems="center">
                <Box>
                  <Typography variant="body2" fontWeight={600}>
                    {b.vehicleName || `#${b.id?.slice(-8).toUpperCase()}`}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D, YYYY")} · {b.rentalDays} days
                  </Typography>
                </Box>
                <Typography variant="body2" fontWeight={700} color="primary.main">
                  ${b.grandTotal?.toFixed(2)}
                </Typography>
              </Stack>
            </Box>
          ))}
        </Paper>
      )}
    </Box>
  );
};

export default DashboardPage;
