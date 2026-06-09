import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, TextField,
  Divider, Alert, CircularProgress, Avatar, Dialog,
  DialogTitle, DialogContent, DialogActions, InputAdornment,
  IconButton as MuiIconButton
} from "@mui/material";
import Grid from "@mui/material/Grid";
import PersonIcon from "@mui/icons-material/Person";
import ShieldIcon from "@mui/icons-material/Shield";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import EditIcon from "@mui/icons-material/Edit";
import LockIcon from "@mui/icons-material/Lock";
import EmailIcon from "@mui/icons-material/Email";
import AssignmentIcon from "@mui/icons-material/Assignment";
import VisibilityIcon from "@mui/icons-material/Visibility";
import VisibilityOffIcon from "@mui/icons-material/VisibilityOff";
import { useNavigate } from "react-router-dom";
import api from "../api/client";
import ReferralCard from "../components/ReferralCard";
import { useAuth } from "../auth/AuthContext";

type Booking = {
  id: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  status: string;
  totalPrice: number;
  grandTotal?: number;
  rentalDays: number;
  depositAmount: number;
  rentalType?: string;
};

const riskColor = (bucket: string): "success" | "warning" | "error" => {
  if (bucket === "LOW") return "success";
  if (bucket === "MEDIUM" || bucket === "HIGH") return "warning";
  return "error";
};

const statusColor = (s: string): "success" | "warning" | "error" | "default" => {
  switch (s) {
    case "CONFIRMED":  return "success";
    case "COMPLETED":  return "success";
    case "REQUESTED":  return "warning";
    case "CANCELLED":
    case "REJECTED":   return "error";
    default:           return "default";
  }
};

const showAuditButton = (status: string) =>
  ["CONFIRMED", "REQUESTED", "COMPLETED"].includes(status);

const ProfilePage: React.FC = () => {
  const navigate = useNavigate();
  const { userId, email: jwtEmail, roles, depositAmount: jwtDeposit, riskBucket: jwtRiskBucket, setTokens } = useAuth() as any;

  const [bookings, setBookings]               = useState<Booking[]>([]);
  const [loadingBookings, setLoadingBookings] = useState(true);
  const [success, setSuccess]                 = useState<string | null>(null);

  // Profile edit
  const [profileOpen, setProfileOpen]     = useState(false);
  const [editName, setEditName]           = useState("");
  const [editPhone, setEditPhone]         = useState("");
  const [profileSaving, setProfileSaving] = useState(false);
  const [profileError, setProfileError]   = useState<string | null>(null);

  // Email change
  const [emailOpen, setEmailOpen]         = useState(false);
  const [newEmail, setNewEmail]           = useState("");
  const [emailPassword, setEmailPassword] = useState("");
  const [emailSaving, setEmailSaving]     = useState(false);
  const [emailError, setEmailError]       = useState<string | null>(null);
  const [currentEmail, setCurrentEmail]   = useState(jwtEmail ?? "");

  // Password change
  const [pwOpen, setPwOpen]       = useState(false);
  const [currentPw, setCurrentPw] = useState("");
  const [newPw, setNewPw]         = useState("");
  const [confirmPw, setConfirmPw] = useState("");
  const [showPw, setShowPw]       = useState(false);
  const [pwSaving, setPwSaving]   = useState(false);
  const [pwError, setPwError]     = useState<string | null>(null);

  const isAdmin       = roles?.includes("ADMIN");
  const riskBucket    = jwtRiskBucket ?? "LOW";
  const depositAmount = jwtDeposit    ?? 100;

  useEffect(() => {
    if (!userId) return;
    api.get(`/api/bookings/user/${userId}`)
      .then(res => setBookings(Array.isArray(res.data) ? res.data : []))
      .catch(() => setBookings([]))
      .finally(() => setLoadingBookings(false));
  }, [userId]);

  // ── Profile ──
  const openProfile = () => { setEditName(""); setEditPhone(""); setProfileError(null); setProfileOpen(true); };
  const saveProfile = async () => {
    setProfileSaving(true); setProfileError(null);
    try {
      await api.put("/api/auth/account/profile", { name: editName, phone: editPhone });
      setProfileOpen(false);
      setSuccess("Profile updated.");
    } catch (err: any) {
      setProfileError(err?.response?.data?.error || "Failed to update profile.");
    } finally { setProfileSaving(false); }
  };

  // ── Email ──
  const openEmail = () => { setNewEmail(""); setEmailPassword(""); setEmailError(null); setEmailOpen(true); };
  const saveEmail = async () => {
    if (!newEmail.trim()) { setEmailError("New email is required."); return; }
    if (!emailPassword)   { setEmailError("Current password is required."); return; }
    setEmailSaving(true); setEmailError(null);
    try {
      await api.put("/api/auth/account/email", { newEmail, currentPassword: emailPassword });
      setCurrentEmail(newEmail);
      setEmailOpen(false);
      setSuccess("Email updated. You will be logged out to re-authenticate.");
      setTimeout(() => { setTokens(null, null); window.location.href = "/login"; }, 3000);
    } catch (err: any) {
      setEmailError(err?.response?.data?.error || "Failed to update email.");
    } finally { setEmailSaving(false); }
  };

  // ── Password ──
  const openPw = () => { setCurrentPw(""); setNewPw(""); setConfirmPw(""); setPwError(null); setPwOpen(true); };
  const savePw = async () => {
    if (newPw.length < 8)    { setPwError("Password must be at least 8 characters."); return; }
    if (newPw !== confirmPw) { setPwError("Passwords do not match."); return; }
    setPwSaving(true); setPwError(null);
    try {
      await api.put("/api/auth/account/password", { currentPassword: currentPw, newPassword: newPw });
      setPwOpen(false);
      setSuccess("Password changed successfully.");
    } catch (err: any) {
      setPwError(err?.response?.data?.error || "Failed to change password.");
    } finally { setPwSaving(false); }
  };

  if (!userId) {
    return <Alert severity="warning">Could not load profile — please log out and log back in.</Alert>;
  }

  return (
    <Box maxWidth={800} mx="auto">
      <Typography variant="h5" fontWeight={700} mb={3}>My Profile</Typography>

      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Account Info */}
      <Paper sx={{ p: 3, mb: 3, borderRadius: 3 }}>
        <Stack direction="row" alignItems="center" spacing={1.5} mb={2}>
          <Avatar sx={{ bgcolor: isAdmin ? "warning.main" : "primary.main", width: 48, height: 48 }}>
            <PersonIcon />
          </Avatar>
          <Box flex={1}>
            <Stack direction="row" spacing={1} alignItems="center">
              <Typography variant="h6" fontWeight={600}>{currentEmail}</Typography>
              {isAdmin && <Chip label="ADMIN" size="small" color="warning" sx={{ fontWeight: 700 }} />}
            </Stack>
            <Typography variant="caption" color="text.secondary">User ID: {userId}</Typography>
          </Box>
        </Stack>

        <Divider sx={{ mb: 2 }} />

        <Stack spacing={1.5}>
          {/* Email */}
          <Stack direction="row" justifyContent="space-between" alignItems="center"
            sx={{ p: 1.5, borderRadius: 2, backgroundColor: "grey.50" }}>
            <Stack direction="row" spacing={1.5} alignItems="center">
              <EmailIcon sx={{ fontSize: 20, color: "text.secondary" }} />
              <Box>
                <Typography variant="caption" color="text.secondary">Email / Login</Typography>
                <Typography variant="body2" fontWeight={600}>{currentEmail}</Typography>
              </Box>
            </Stack>
            <Button size="small" startIcon={<EditIcon />} onClick={openEmail} sx={{ textTransform: "none" }}>
              Change
            </Button>
          </Stack>

          {/* Password */}
          <Stack direction="row" justifyContent="space-between" alignItems="center"
            sx={{ p: 1.5, borderRadius: 2, backgroundColor: "grey.50" }}>
            <Stack direction="row" spacing={1.5} alignItems="center">
              <LockIcon sx={{ fontSize: 20, color: "text.secondary" }} />
              <Box>
                <Typography variant="caption" color="text.secondary">Password</Typography>
                <Typography variant="body2">••••••••</Typography>
              </Box>
            </Stack>
            <Button size="small" startIcon={<EditIcon />} onClick={openPw} sx={{ textTransform: "none" }}>
              Change
            </Button>
          </Stack>

          {/* Name/Phone */}
          <Stack direction="row" justifyContent="space-between" alignItems="center"
            sx={{ p: 1.5, borderRadius: 2, backgroundColor: "grey.50" }}>
            <Stack direction="row" spacing={1.5} alignItems="center">
              <PersonIcon sx={{ fontSize: 20, color: "text.secondary" }} />
              <Box>
                <Typography variant="caption" color="text.secondary">Name & Phone</Typography>
                <Typography variant="body2">Update your display name and phone number</Typography>
              </Box>
            </Stack>
            <Button size="small" startIcon={<EditIcon />} onClick={openProfile} sx={{ textTransform: "none" }}>
              Edit
            </Button>
          </Stack>

          {/* Roles */}
          <Stack direction="row" alignItems="center" spacing={1} sx={{ p: 1.5 }}>
            <Typography variant="caption" color="text.secondary">Roles:</Typography>
            {(roles ?? []).map((r: string) => (
              <Chip key={r} label={r} size="small"
                color={r === "ADMIN" ? "warning" : "default"}
                sx={{ fontWeight: 600, fontSize: "0.7rem" }} />
            ))}
          </Stack>
        </Stack>
      </Paper>

      {/* Risk Profile — customers only */}
      {!isAdmin && (
        <Paper sx={{ p: 3, mb: 3, borderRadius: 3 }}>
          <Stack direction="row" spacing={1.5} alignItems="center" mb={2}>
            <ShieldIcon color="primary" />
            <Typography variant="h6" fontWeight={600}>Risk Profile</Typography>
          </Stack>
          <Divider sx={{ mb: 2 }} />
          <Grid container spacing={2}>
            <Grid item xs={6} sm={3}>
              <Typography variant="caption" color="text.secondary">Risk Level</Typography>
              <Box mt={0.5}>
                <Chip label={riskBucket} color={riskColor(riskBucket)} size="small" sx={{ fontWeight: 700 }} />
              </Box>
            </Grid>
            <Grid item xs={6} sm={3}>
              <Typography variant="caption" color="text.secondary">Required Deposit</Typography>
              <Typography variant="body1" fontWeight={700} color="primary.main">
                ${Number(depositAmount).toFixed(2)}
              </Typography>
            </Grid>
          </Grid>
        </Paper>
      )}

      {/* Booking History */}
      <Paper sx={{ p: 3, borderRadius: 3 }}>
        <Stack direction="row" spacing={1.5} alignItems="center" mb={2}>
          <DirectionsCarIcon color="primary" />
          <Typography variant="h6" fontWeight={600}>Booking History</Typography>
        </Stack>
        <Divider sx={{ mb: 2 }} />

        {loadingBookings ? (
          <Box display="flex" justifyContent="center" p={3}><CircularProgress /></Box>
        ) : bookings.length === 0 ? (
          <Typography variant="body2" color="text.secondary">No bookings yet.</Typography>
        ) : (
          <Stack spacing={2}>
            {bookings.map(b => (
              <Box key={b.id} sx={{
                p: 2, border: "1px solid", borderColor: "divider",
                borderRadius: 2, backgroundColor: "grey.50",
              }}>
                <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                  <Box flex={1}>
                    <Typography variant="caption" color="text.secondary"
                      sx={{ fontFamily: "monospace", fontSize: "0.75rem" }}>
                      #{b.id.slice(-8).toUpperCase()}
                    </Typography>
                    <Typography variant="body1" fontWeight={600} mt={0.5}>
                      {new Date(b.startDate).toLocaleDateString()} → {new Date(b.endDate).toLocaleDateString()}
                    </Typography>
                    <Typography variant="body2" color="text.secondary">
                      {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""}
                      {b.rentalType ? ` · ${b.rentalType}` : ""}
                      {" · "}Deposit: ${b.depositAmount?.toFixed(2) ?? "—"}
                    </Typography>
                  </Box>

                  <Stack alignItems="flex-end" spacing={1}>
                    <Stack alignItems="flex-end" spacing={0.5}>
                      <Chip label={b.status} color={statusColor(b.status)} size="small" sx={{ fontWeight: 600 }} />
                      <Typography variant="body1" fontWeight={700} color="primary.main">
                        ${(b.grandTotal ?? b.totalPrice ?? 0).toFixed(2)}
                      </Typography>
                    </Stack>

                    <Stack direction="row" spacing={1} flexWrap="wrap">
                      {b.status === "REQUESTED" && b.dlApprovedAt && (
                        <Button size="small" variant="contained" color="success"
                          onClick={() => navigate(`/book/${b.vehicleId}?resume=${b.id}`)}
                          sx={{ textTransform: "none", fontWeight: 700, fontSize: "0.75rem", borderRadius: 2 }}>
                          ✅ Continue Booking →
                        </Button>
                      )}
                      {b.status === "LICENSE_REVIEW" && (
                        <Button size="small" variant="outlined" color="warning"
                          onClick={() => navigate(`/book/${b.vehicleId}?resume=${b.id}`)}
                          sx={{ textTransform: "none", fontWeight: 600, fontSize: "0.75rem", borderRadius: 2 }}>
                          🕐 DL Under Review
                        </Button>
                      )}
                      {showAuditButton(b.status) && (
                        <Button size="small"
                          variant={b.status === "CONFIRMED" ? "contained" : "outlined"}
                          startIcon={<AssignmentIcon />}
                          onClick={() => navigate(`/bookings/${b.id}/audit`)}
                          sx={{ textTransform: "none", fontWeight: 600, fontSize: "0.75rem", borderRadius: 2 }}>
                          {b.status === "COMPLETED" ? "View Trip Audit" : "Trip Audit"}
                        </Button>
                      )}
                    </Stack>
                  </Stack>
                </Stack>
              </Box>
            ))}
          </Stack>
        )}
      </Paper>

      {/* ── Edit Profile Dialog ── */}
      <Dialog open={profileOpen} onClose={() => setProfileOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Update Name & Phone</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <TextField label="Full Name" value={editName}
              onChange={e => setEditName(e.target.value)} fullWidth autoFocus />
            <TextField label="Phone Number" value={editPhone}
              onChange={e => setEditPhone(e.target.value)} fullWidth />
            {profileError && <Alert severity="error">{profileError}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setProfileOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={saveProfile} disabled={profileSaving}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            {profileSaving ? <CircularProgress size={20} color="inherit" /> : "Save"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* ── Change Email Dialog ── */}
      <Dialog open={emailOpen} onClose={() => setEmailOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Change Email / Login</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <Alert severity="info">
              Changing your email updates your login. You will be logged out to re-authenticate.
            </Alert>
            <TextField label="New Email Address" type="email" value={newEmail}
              onChange={e => setNewEmail(e.target.value)} fullWidth autoFocus />
            <TextField label="Current Password (to confirm)" type="password"
              value={emailPassword} onChange={e => setEmailPassword(e.target.value)} fullWidth />
            {emailError && <Alert severity="error">{emailError}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setEmailOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={saveEmail} disabled={emailSaving}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            {emailSaving ? <CircularProgress size={20} color="inherit" /> : "Change Email"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* ── Change Password Dialog ── */}
      <Dialog open={pwOpen} onClose={() => setPwOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Change Password</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <TextField label="Current Password" type={showPw ? "text" : "password"}
              value={currentPw} onChange={e => setCurrentPw(e.target.value)} fullWidth autoFocus
              InputProps={{ endAdornment: (
                <InputAdornment position="end">
                  <MuiIconButton onClick={() => setShowPw(v => !v)} size="small">
                    {showPw ? <VisibilityOffIcon /> : <VisibilityIcon />}
                  </MuiIconButton>
                </InputAdornment>
              )}} />
            <TextField label="New Password" type={showPw ? "text" : "password"}
              value={newPw} onChange={e => setNewPw(e.target.value)} fullWidth
              helperText="Minimum 8 characters"
              InputProps={{ endAdornment: (
                <InputAdornment position="end">
                  <MuiIconButton onClick={() => setShowPw(v => !v)} size="small">
                    {showPw ? <VisibilityOffIcon /> : <VisibilityIcon />}
                  </MuiIconButton>
                </InputAdornment>
              )}} />
            <TextField label="Confirm New Password" type={showPw ? "text" : "password"}
              value={confirmPw} onChange={e => setConfirmPw(e.target.value)} fullWidth
              error={confirmPw.length > 0 && confirmPw !== newPw}
              helperText={confirmPw.length > 0 && confirmPw !== newPw ? "Passwords do not match" : ""} />
            {pwError && <Alert severity="error">{pwError}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setPwOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={savePw} disabled={pwSaving}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            {pwSaving ? <CircularProgress size={20} color="inherit" /> : "Change Password"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default ProfilePage;