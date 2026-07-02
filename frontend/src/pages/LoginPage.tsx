import React, { useState } from "react";
import { GoogleOAuthProvider, GoogleLogin } from "@react-oauth/google";
import {
  Box, Paper, TextField, Button, Typography, Stack,
  Divider, Alert, CircularProgress
} from "@mui/material";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useNavigate, useLocation } from "react-router-dom";

type Mode = "login" | "forgot" | "otp";

const LoginPage: React.FC = () => {
  const { setTokens } = useAuth();
  const navigate      = useNavigate();
  const location      = useLocation();
  const params        = new URLSearchParams(location.search);
  const redirectTo    = params.get("redirect") || "";
  const sessionExpired = params.get("session") === "expired";

  const [mode, setMode] = useState<Mode>("login");

  // Login
  const [email, setEmail]       = useState("");
  const [password, setPassword] = useState("");

  // Forgot / OTP
  const [resetEmail, setResetEmail]           = useState("");
  const [otp, setOtp]                         = useState("");
  const [newPassword, setNewPassword]         = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");

  const [loading, setLoading] = useState(false);
  const [error, setError]     = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const clearMessages = () => { setError(null); setSuccess(null); };

  // ── Login ──
  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    clearMessages();
    setLoading(true);
    try {
      const res = await api.post("/api/auth/login", { email, password });
      setTokens(res.data.accessToken, res.data.refreshToken);
      // Check for pending bookings after login
      try {
        const { userId: uid } = res.data;
        const bRes = await import("../api/client").then(m => m.default.get(`/api/bookings/user/${uid}`));
        const bookings = Array.isArray(bRes.data) ? bRes.data : [];
        const pending = bookings.find((b: any) =>
          ["LICENSE_REVIEW", "REQUESTED"].includes(b.status)
        );
        if (redirectTo) {
          navigate(redirectTo);
        } else if (pending) {
          navigate(`/book/${pending.vehicleId}?resume=${pending.id}`);
        } else {
          navigate("/dashboard");
        }
      } catch {
        navigate(redirectTo || "/dashboard");
      }
    } catch (err: any) {
      setError(err.response?.data?.error || "Login failed.");
    } finally { setLoading(false); }
  };

  // ── Request OTP ──
  const handleForgot = async (e: React.FormEvent) => {
    e.preventDefault();
    clearMessages();
    if (!resetEmail.trim()) { setError("Please enter your email."); return; }
    setLoading(true);
    try {
      await api.post("/api/auth/forgot-password", { email: resetEmail });
      setSuccess("A 6-digit code has been sent to your email.");
      setMode("otp");
    } catch (err: any) {
      setError(err.response?.data?.error || "Failed to send reset code.");
    } finally { setLoading(false); }
  };

  // ── Submit OTP + new password ──
  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault();
    clearMessages();
    if (newPassword !== confirmPassword) { setError("Passwords do not match."); return; }
    if (newPassword.length < 8) { setError("Password must be at least 8 characters."); return; }
    setLoading(true);
    try {
      await api.post("/api/auth/reset-password", {
        email: resetEmail, otp, newPassword
      });
      setSuccess("Password reset successfully. Please sign in.");
      setTimeout(() => { setMode("login"); clearMessages(); }, 2000);
    } catch (err: any) {
      setError(err.response?.data?.error || "Reset failed. Please try again.");
    } finally { setLoading(false); }
  };

  // ── Render ──
  return (
    <Paper sx={{ width: "100%", maxWidth: 420, p: 4, borderRadius: 3 }}>

      {/* ── LOGIN ── */}
      {mode === "login" && (
        <>
          <Typography variant="h5" fontWeight={700} mb={0.5}>Welcome back</Typography>
          <Typography variant="body2" color="text.secondary" mb={3}>
            Sign in to your MCR Car Rental account.
          </Typography>
          <form onSubmit={handleLogin}>
            <Stack spacing={2}>
              <TextField
                label="Email" type="email" fullWidth required
                value={email} onChange={e => setEmail(e.target.value)}
              />
              <TextField
                label="Password" type="password" fullWidth required
                value={password} onChange={e => setPassword(e.target.value)}
              />
              <Button
                variant="text" size="small"
                onClick={() => { clearMessages(); setMode("forgot"); }}
                sx={{ alignSelf: "flex-end", textTransform: "none", p: 0, minWidth: 0 }}
              >
                Forgot password?
              </Button>
              {error && <Alert severity="error">{error}</Alert>}
              <Button
                type="submit" variant="contained" fullWidth
                disabled={loading}
                sx={{ fontWeight: 600, textTransform: "none", py: 1.2, borderRadius: 2 }}
              >
                {loading ? <CircularProgress size={22} color="inherit" /> : "Sign in"}
              </Button>
            </Stack>
          </form>
          <Divider sx={{ my: 2 }}>or</Divider>
          <GoogleOAuthProvider clientId={import.meta.env.VITE_GOOGLE_CLIENT_ID || "202873429506-aau93hal3s9d7ne39pnm4tvlfefcdikf.apps.googleusercontent.com"}>
            <Box sx={{ width: "100%", display: "flex", justifyContent: "center" }}>
              <GoogleLogin
                onSuccess={async (credentialResponse) => {
                  try {
                    const res = await api.post("/api/auth/google", {
                      idToken: credentialResponse.credential
                    });
                    setTokens(res.data.accessToken, res.data.refreshToken);
                    const uid = res.data.userId;
                    try {
                      const bRes = await api.get(`/api/bookings/user/${uid}`);
                      const bookings = Array.isArray(bRes.data) ? bRes.data : [];
                      const pending = bookings.find((b: any) =>
                        ["LICENSE_REVIEW","REQUESTED"].includes(b.status)
                      );
                      if (redirectTo) navigate(redirectTo);
                      else if (pending) navigate(`/book/${pending.vehicleId}?resume=${pending.id}`);
                      else navigate("/dashboard");
                    } catch { navigate(redirectTo || "/dashboard"); }
                  } catch (e: any) {
                    setError(e?.response?.data?.error || "Google login failed.");
                  }
                }}
                onError={() => setError("Google login failed.")}
                width="368"
                text="continue_with"
                shape="rectangular"
                size="large"
              />
            </Box>
          </GoogleOAuthProvider>
          <Divider sx={{ my: 2 }} />
          <Stack direction="row" justifyContent="center" alignItems="center" spacing={1}>
            <Typography variant="body2" color="text.secondary">Don't have an account?</Typography>
            <Button
              size="small" onClick={() => navigate("/register")}
              sx={{ textTransform: "none", fontWeight: 600, p: 0, minWidth: 0 }}
            >
              Sign up
            </Button>
          </Stack>
        </>
      )}

      {/* ── FORGOT PASSWORD ── */}
      {mode === "forgot" && (
        <>
          <Typography variant="h5" fontWeight={700} mb={0.5}>Reset password</Typography>
          <Typography variant="body2" color="text.secondary" mb={3}>
            Enter your email and we'll send you a 6-digit reset code.
          </Typography>
          <form onSubmit={handleForgot}>
            <Stack spacing={2}>
              <TextField
                label="Email" type="email" fullWidth required
                value={resetEmail} onChange={e => setResetEmail(e.target.value)}
              />
              {error   && <Alert severity="error">{error}</Alert>}
              {success && <Alert severity="success">{success}</Alert>}
              <Button
                type="submit" variant="contained" fullWidth
                disabled={loading}
                sx={{ fontWeight: 600, textTransform: "none", py: 1.2, borderRadius: 2 }}
              >
                {loading ? <CircularProgress size={22} color="inherit" /> : "Send reset code"}
              </Button>
              <Button
                variant="text" fullWidth
                onClick={() => { clearMessages(); setMode("login"); }}
                sx={{ textTransform: "none" }}
              >
                Back to sign in
              </Button>
            </Stack>
          </form>
        </>
      )}

      {/* ── ENTER OTP + NEW PASSWORD ── */}
      {mode === "otp" && (
        <>
          <Typography variant="h5" fontWeight={700} mb={0.5}>Enter reset code</Typography>
          <Typography variant="body2" color="text.secondary" mb={3}>
            A 6-digit code was sent to <strong>{resetEmail}</strong>. Enter it below along with your new password.
          </Typography>
          <form onSubmit={handleReset}>
            <Stack spacing={2}>
              <TextField
                label="6-digit code" fullWidth required
                inputProps={{ maxLength: 6, inputMode: "numeric" }}
                value={otp} onChange={e => setOtp(e.target.value.replace(/\D/g, ""))}
              />
              <TextField
                label="New password" type="password" fullWidth required
                value={newPassword} onChange={e => setNewPassword(e.target.value)}
              />
              <TextField
                label="Confirm new password" type="password" fullWidth required
                value={confirmPassword} onChange={e => setConfirmPassword(e.target.value)}
              />
              {error   && <Alert severity="error">{error}</Alert>}
              {success && <Alert severity="success">{success}</Alert>}
              <Button
                type="submit" variant="contained" fullWidth
                disabled={loading}
                sx={{ fontWeight: 600, textTransform: "none", py: 1.2, borderRadius: 2 }}
              >
                {loading ? <CircularProgress size={22} color="inherit" /> : "Reset password"}
              </Button>
              <Button
                variant="text" fullWidth
                onClick={() => { clearMessages(); setMode("forgot"); }}
                sx={{ textTransform: "none" }}
              >
                Resend code
              </Button>
              <Button
                variant="text" fullWidth
                onClick={() => { clearMessages(); setMode("login"); }}
                sx={{ textTransform: "none" }}
              >
                Back to sign in
              </Button>
            </Stack>
          </form>
        </>
      )}

    </Paper>
  );
};

export default LoginPage;