import React from "react";
import { Routes, Route, Navigate, useLocation, useSearchParams } from "react-router-dom";
import { ThemeProvider, CssBaseline } from "@mui/material";
import theme from "./theme";
import MainLayout from "./layout/MainLayout";
import { AuthProvider, useAuth } from "./auth/AuthContext";
import LoginPage from "./pages/LoginPage";
import RegisterPage from "./pages/RegisterPage";
import VehiclesPage from "./pages/VehiclesPage";
import VehicleDetailPage from "./pages/VehicleDetailPage";
import AdminPage from "./pages/AdminPage";
import AdminFinancials from "./components/AdminFinancials";
import ProfilePage from "./pages/ProfilePage";
import AcceptInvitePage from "./pages/AcceptInvitePage";
import PrivacyPolicyPage from "./pages/PrivacyPolicyPage";
import TermsPage from "./pages/TermsPage";
import ContactPage from "./pages/ContactPage";
import TripAuditPage from "./pages/TripAuditPage";
import { AdminRoute } from "./auth/AdminRoute";
import QuickExtendPage from "./pages/QuickExtendPage";
import HostLandingPage from "./pages/HostLandingPage";
import WeeklyPayPage from "./pages/WeeklyPayPage";
import ContractorApplyPage from "./pages/ContractorApplyPage";
import ContractorPortal    from "./pages/ContractorPortal";
import HostApplyPage       from "./pages/HostApplyPage";
import HostDashboardPage  from "./pages/HostDashboardPage";
import PayBalancePage from "./pages/PayBalancePage";
import ExtensionPayPage   from "./pages/ExtensionPayPage";
import AdminHosts    from "./pages/admin/AdminHosts";
import PaymentPage from "./pages/PaymentPage";
import DashboardPage from "./pages/DashboardPage";
import BookingPage from "./pages/BookingPage";
import AdminBookingDetail from "./pages/admin/AdminBookingDetail";
import ContractSignPage from "./pages/ContractSignPage";
import ReviewPage from "./pages/ReviewPage";

// Remember where a visitor came from (flyer QR codes link to ?src=flyer) before any redirect drops it.
try {
  const src = new URLSearchParams(window.location.search).get("src");
  if (src) localStorage.setItem("mcr_src", src.slice(0, 40));
} catch { /* storage blocked: ignore */ }


const AppRoutes: React.FC = () => {
  const [searchParams] = useSearchParams();
  React.useEffect(() => {
    const ref = searchParams.get("ref");
    if (ref) {
      localStorage.setItem("mcr_referral_code", ref.toUpperCase());
      console.log("Referral code captured:", ref);
    }
  }, []);
  const { accessToken, logout } = useAuth();
  const isAuth = !!accessToken;
  const location = useLocation();

  const centeredPaths = ["/login", "/register", "/accept-invite", "/verify-email"];
  const isCentered = centeredPaths.includes(location.pathname);

  return (
    <MainLayout isAuthenticated={isAuth} onLogout={logout} centered={isCentered}>
      <Routes>
        <Route path="/"                              element={isAuth ? <DashboardPage /> : <VehiclesPage />} />
        <Route path="/dashboard"                      element={isAuth ? <DashboardPage /> : <Navigate to="/register?ref=host" />} />
        <Route path="/vehicles"                      element={<VehiclesPage />} />
        <Route path="/vehicles/:id"                  element={<VehicleDetailPage />} />
        <Route path="/book/:vehicleId"                element={isAuth ? <BookingPage /> : <Navigate to="/login" />} />
        <Route path="/admin/bookings/:bookingId"        element={<AdminBookingDetail />} />
        <Route path="/sign-contract/:token"             element={<ContractSignPage />} />
        <Route path="/login"                         element={isAuth ? <Navigate to="/" /> : <LoginPage />} />
        <Route path="/register"                      element={isAuth ? <Navigate to="/" /> : <RegisterPage />} />
        <Route path="/profile"                       element={isAuth ? <ProfilePage /> : <Navigate to="/login" />} />
        <Route path="/bookings/:bookingId/audit"     element={isAuth ? <TripAuditPage /> : <Navigate to="/login" />} />
        <Route path="/contact"                       element={<ContactPage />} />
        <Route path="/pay/:bookingId"                 element={isAuth ? <PaymentPage /> : <Navigate to="/login" />} />
        <Route path="/become-a-host"                  element={isAuth ? <HostApplyPage /> : <Navigate to="/register?ref=host" />} />
        <Route path="/host/dashboard"                 element={isAuth ? <HostDashboardPage /> : <Navigate to="/login" />} />
        <Route path="/pay-balance/:bookingId" element={<PayBalancePage />} />
        <Route path="/review/:vehicleId/:bookingId" element={<ReviewPage />} />
        <Route path="/review/:vehicleId" element={<ReviewPage />} />
        <Route path="/pay-extension/:bookingId"       element={<ExtensionPayPage />} />
        <Route path="/extend/:bookingId"              element={<QuickExtendPage />} />
        <Route path="/list-your-car"                  element={<HostLandingPage />} />
        <Route path="/pay-week/:bookingId"            element={<WeeklyPayPage />} />
        <Route path="/accept-invite"                 element={<AcceptInvitePage />} />
        <Route path="/verify-email"                  element={<VerifyEmailPage />} />
        <Route path="/privacy-policy"                element={<PrivacyPolicyPage />} />
        <Route path="/terms"                         element={<TermsPage />} />
        <Route path="/admin"                         element={<AdminRoute><AdminPage /></AdminRoute>} />
        <Route path="/admin/financials"              element={<AdminRoute><AdminFinancials /></AdminRoute>} />
        <Route path="*"                              element={<Navigate to="/" />} />
        <Route path="/contractor/apply"  element={<ContractorApplyPage />} />
        <Route path="/contractor/portal" element={<ContractorPortal />} />
      </Routes>
    </MainLayout>
  );
};

const VerifyEmailPage: React.FC = () => {
  const [status, setStatus]   = React.useState<"loading" | "success" | "error">("loading");
  const [message, setMessage] = React.useState("");
  React.useEffect(() => {
    const token = new URLSearchParams(window.location.search).get("token");
    if (!token) { setStatus("error"); setMessage("No token found."); return; }
    import("./api/client").then(({ default: api }) => {
      api.get(`/api/auth/verify-email?token=${token}`)
        .then(() => { setStatus("success"); setMessage("Verified! Redirecting..."); setTimeout(() => (window.location.href = "/login"), 2500); })
        .catch(err => { setStatus("error"); setMessage(err?.response?.data?.error || "Verification failed."); });
    });
  }, []);
  return (
    <div style={{ textAlign: "center", padding: 32 }}>
      {status === "loading" && <p>Verifying...</p>}
      {status === "success" && <p style={{ color: "green" }}>{message}</p>}
      {status === "error"   && <p style={{ color: "red" }}>{message}</p>}
    </div>
  );
};

const App: React.FC = () => (
  <ThemeProvider theme={theme}>
    <CssBaseline />
    <AuthProvider>
      <AppRoutes />
    </AuthProvider>
  </ThemeProvider>
);

export default App;