import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Grid,
  Dialog, DialogTitle, DialogContent, DialogActions,
  TextField, Alert, CircularProgress, Divider, Avatar,
  IconButton, Tooltip, Tab, Tabs
} from "@mui/material";
import CloseIcon        from "@mui/icons-material/Close";
import FlagIcon         from "@mui/icons-material/Flag";
import CheckCircleIcon  from "@mui/icons-material/CheckCircle";
import CancelIcon       from "@mui/icons-material/Cancel";
import VerifiedIcon     from "@mui/icons-material/Verified";
import WarningIcon      from "@mui/icons-material/Warning";
import OpenInNewIcon    from "@mui/icons-material/OpenInNew";
import axios            from "axios";
import dayjs            from "dayjs";
import relativeTime     from "dayjs/plugin/relativeTime";

dayjs.extend(relativeTime);

type User = {
  id: string; email: string; name: string; phone: string;
  roles: string[]; emailVerified: boolean; bookingRestricted: boolean;
  riskBucket: string; riskScore: number; depositAmount: number;
  createdAt: string; lastLoginAt?: string;
  dlStatus?: string; dlPhotoUrl?: string; dlBackPhotoUrl?: string;
  dlFrontPhotoUrl?: string; dlSelfieUrl?: string;
  dlApprovedAt?: string; dlExpiresAt?: string; dlUploadedAt?: string;
  dlRejectionReason?: string; dlNumber?: string; dlState?: string;
  backgroundCheckNotes?: string; flagged?: boolean; flagReason?: string;
};

type Booking = {
  id: string; vehicleDescription: string; startDate: string; endDate: string;
  totalAmount: number; status: string; createdAt: string;
};

type FlagRecord = {
  id: string; flagType: string; severity: string; reason: string;
  status: string; reportedAt: string; incidentDate?: string;
  policeReportNumber?: string; evidenceUrl?: string; notes?: string;
};

type Props = {
  userId: string;
  open: boolean;
  onClose: () => void;
  onUserUpdated: () => void;
};

const RISK_COLOR: Record<string, string> = {
  LOW: "#2e7d32", MEDIUM: "#e65100", HIGH: "#d32f2f", CRITICAL: "#7b1fa2"
};

const DL_STATUS_COLOR: Record<string, "success"|"warning"|"error"|"default"> = {
  APPROVED: "success", PENDING_REVIEW: "warning",
  REJECTED: "error", EXPIRED: "error", NONE: "default"
};

const UserDetailPanel: React.FC<Props> = ({ userId, open, onClose, onUserUpdated }) => {
  const [user,     setUser]     = useState<User | null>(null);
  const [bookings, setBookings] = useState<Booking[]>([]);
  const [flags,    setFlags]    = useState<FlagRecord[]>([]);
  const [loading,  setLoading]  = useState(true);
  const [tab,      setTab]      = useState(0);
  const [error,    setError]    = useState<string | null>(null);
  const [success,  setSuccess]  = useState<string | null>(null);

  // DL rejection dialog
  const [rejectDialog,    setRejectDialog]    = useState(false);
  const [rejectionReason, setRejectionReason] = useState("");
  const [actionLoading,   setActionLoading]   = useState(false);

  const token = localStorage.getItem("accessToken");
  const headers = { Authorization: `Bearer ${token}` };

  const fetchAll = async () => {
    setLoading(true);
    try {
      const [userRes, bookingsRes, flagsRes] = await Promise.all([
        axios.get(`/api/auth/admin/users/${userId}`, { headers }),
        axios.get(`/api/bookings/user/${userId}`, { headers }).catch(() => ({ data: [] })),
        axios.get(`/api/auth/flagged-users/user/${userId}`, { headers }).catch(() => ({ data: [] })),
      ]);
      setUser(userRes.data);
      setBookings(bookingsRes.data || []);
      setFlags(flagsRes.data || []);
    } catch (e: any) {
      setError("Failed to load user details");
    } finally { setLoading(false); }
  };

  useEffect(() => { if (open && userId) fetchAll(); }, [open, userId]);

  const approveDl = async () => {
    setActionLoading(true);
    try {
      await axios.post(`/api/auth/admin/users/${userId}/dl-approve`, {}, { headers });
      setSuccess("Driver's license approved successfully");
      fetchAll(); onUserUpdated();
    } catch { setError("Failed to approve DL"); }
    finally { setActionLoading(false); }
  };

  const rejectDl = async () => {
    setActionLoading(true);
    try {
      await axios.post(`/api/auth/admin/users/${userId}/dl-reject`,
        { reason: rejectionReason }, { headers });
      setRejectDialog(false);
      setSuccess("Driver's license rejected");
      fetchAll(); onUserUpdated();
    } catch { setError("Failed to reject DL"); }
    finally { setActionLoading(false); }
  };

  const toggleRestriction = async () => {
    if (!user) return;
    setActionLoading(true);
    try {
      await axios.patch(`/api/auth/admin/users/${userId}/restriction`,
        { bookingRestricted: !user.bookingRestricted }, { headers });
      setSuccess(`Booking ${user.bookingRestricted ? "unrestricted" : "restricted"}`);
      fetchAll(); onUserUpdated();
    } catch { setError("Failed to update restriction"); }
    finally { setActionLoading(false); }
  };

  const resendVerification = async () => {
    try {
      await axios.post(`/api/auth/admin/users/${userId}/resend-verification`, {}, { headers });
      setSuccess("Verification email resent");
    } catch { setError("Failed to resend verification email"); }
  };

  if (!open) return null;

  return (
    <Dialog open={open} onClose={onClose} maxWidth="md" fullWidth
      PaperProps={{ sx: { borderRadius: 3, height: "90vh" } }}>
      <DialogTitle sx={{ pb: 0 }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center">
          <Typography variant="h6" fontWeight={700}>User Details</Typography>
          <IconButton onClick={onClose}><CloseIcon /></IconButton>
        </Stack>
        {user && (
          <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mt: 1 }}>
            <Tab label="Profile & KYC" sx={{ textTransform: "none" }} />
            <Tab label={`Bookings (${bookings.length})`} sx={{ textTransform: "none" }} />
            <Tab label={`Flags (${flags.length})`} sx={{ textTransform: "none" }} />
          </Tabs>
        )}
      </DialogTitle>

      <DialogContent sx={{ pt: 2, overflowY: "auto" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
        ) : !user ? (
          <Alert severity="error">User not found</Alert>
        ) : (
          <>
            {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
            {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

            {/* ── Tab 0: Profile & KYC ── */}
            {tab === 0 && (
              <Box>
                {/* Header */}
                <Stack direction="row" alignItems="center" spacing={2} mb={3}>
                  <Avatar sx={{ width: 56, height: 56, bgcolor: "primary.main",
                    fontSize: 22, fontWeight: 700 }}>
                    {user.name?.charAt(0) || "?"}
                  </Avatar>
                  <Box flex={1}>
                    <Stack direction="row" alignItems="center" spacing={1} flexWrap="wrap" gap={0.5}>
                      <Typography variant="h6" fontWeight={700}>{user.name}</Typography>
                      {user.flagged && (
                        <Chip icon={<FlagIcon />} label="FLAGGED" color="error" size="small"
                          sx={{ fontWeight: 700 }} />
                      )}
                      {user.bookingRestricted && (
                        <Chip label="BOOKING RESTRICTED" color="warning" size="small"
                          sx={{ fontWeight: 700 }} />
                      )}
                    </Stack>
                    <Typography variant="body2" color="text.secondary">{user.email}</Typography>
                    <Typography variant="caption" color="text.secondary">
                      Joined {dayjs(user.createdAt).format("MMM D, YYYY")} ·
                      {user.lastLoginAt ? ` Last seen ${dayjs(user.lastLoginAt).fromNow()}` : " Never logged in"}
                    </Typography>
                  </Box>
                  <Stack spacing={1}>
                    <Button size="small" variant={user.bookingRestricted ? "contained" : "outlined"}
                      color={user.bookingRestricted ? "success" : "error"}
                      onClick={toggleRestriction} disabled={actionLoading}
                      sx={{ textTransform: "none", fontSize: "0.75rem" }}>
                      {user.bookingRestricted ? "Lift Restriction" : "Restrict Booking"}
                    </Button>
                    {!user.emailVerified && (
                      <Button size="small" variant="outlined" onClick={resendVerification}
                        sx={{ textTransform: "none", fontSize: "0.75rem" }}>
                        Resend Verification
                      </Button>
                    )}
                  </Stack>
                </Stack>

                <Grid container spacing={2} mb={3}>
                  {/* Contact */}
                  <Grid item xs={12} md={6}>
                    <Paper sx={{ p: 2, borderRadius: 2 }}>
                      <Typography variant="caption" color="text.secondary" fontWeight={700}
                        display="block" mb={1.5}>CONTACT INFO</Typography>
                      <Stack spacing={0.75}>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Email</Typography>
                          <Typography variant="body2">{user.email}</Typography>
                        </Stack>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Phone</Typography>
                          <Typography variant="body2">{user.phone || "—"}</Typography>
                        </Stack>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Email Verified</Typography>
                          {user.emailVerified
                            ? <Chip label="Verified" size="small" color="success" sx={{ fontSize: "0.65rem" }} />
                            : <Chip label="Unverified" size="small" color="warning" sx={{ fontSize: "0.65rem" }} />}
                        </Stack>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Role</Typography>
                          <Typography variant="body2">{user.roles?.join(", ")}</Typography>
                        </Stack>
                      </Stack>
                    </Paper>
                  </Grid>

                  {/* Risk */}
                  <Grid item xs={12} md={6}>
                    <Paper sx={{ p: 2, borderRadius: 2 }}>
                      <Typography variant="caption" color="text.secondary" fontWeight={700}
                        display="block" mb={1.5}>RISK ASSESSMENT</Typography>
                      <Stack spacing={0.75}>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Risk Bucket</Typography>
                          <Chip label={user.riskBucket || "LOW"} size="small"
                            sx={{ fontWeight: 700, fontSize: "0.7rem",
                              backgroundColor: RISK_COLOR[user.riskBucket] || "#2e7d32",
                              color: "white" }} />
                        </Stack>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Risk Score</Typography>
                          <Typography variant="body2">{user.riskScore}/6</Typography>
                        </Stack>
                        <Stack direction="row" justifyContent="space-between">
                          <Typography variant="body2" color="text.secondary">Deposit Required</Typography>
                          <Typography variant="body2" fontWeight={700}>
                            ${user.depositAmount?.toFixed(2)}
                          </Typography>
                        </Stack>
                        {user.backgroundCheckNotes && (
                          <Box sx={{ mt: 0.5, p: 1, backgroundColor: "grey.50",
                            borderRadius: 1, borderLeft: "3px solid", borderLeftColor: "warning.main" }}>
                            <Typography variant="caption" color="text.secondary">
                              {user.backgroundCheckNotes}
                            </Typography>
                          </Box>
                        )}
                      </Stack>
                    </Paper>
                  </Grid>

                  {/* KYC — DL Review */}
                  <Grid item xs={12}>
                    <Paper sx={{ p: 2, borderRadius: 2 }}>
                      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1.5}>
                        <Typography variant="caption" color="text.secondary" fontWeight={700}>
                          KYC — DRIVER'S LICENSE
                        </Typography>
                        <Chip
                          label={user.dlStatus || "NOT SUBMITTED"}
                          color={DL_STATUS_COLOR[user.dlStatus || "NONE"]}
                          size="small" sx={{ fontWeight: 700, fontSize: "0.7rem" }} />
                      </Stack>

                      {(!user.dlPhotoUrl && !user.dlFrontPhotoUrl) ? (
                        <Alert severity="info" sx={{ py: 0.5 }}>
                          No driver's license submitted yet.
                        </Alert>
                      ) : (
                        <>
                          {/* DL Photos */}
                          <Grid container spacing={2} mb={2}>
                            {(user.dlFrontPhotoUrl || user.dlPhotoUrl) && (
                              <Grid item xs={12} sm={4}>
                                <Typography variant="caption" color="text.secondary"
                                  display="block" mb={0.5}>FRONT</Typography>
                                <Box sx={{ position: "relative", borderRadius: 2, overflow: "hidden",
                                  border: "1px solid", borderColor: "divider", height: 140,
                                  backgroundColor: "grey.100", cursor: "pointer" }}
                                  onClick={() => window.open(user.dlFrontPhotoUrl || user.dlPhotoUrl, "_blank")}>
                                  <img src={user.dlFrontPhotoUrl || user.dlPhotoUrl}
                                    alt="DL Front" style={{ width: "100%", height: "100%", objectFit: "cover" }} />
                                  <Box sx={{ position: "absolute", top: 4, right: 4,
                                    backgroundColor: "rgba(0,0,0,0.5)", borderRadius: 1, p: 0.25 }}>
                                    <OpenInNewIcon sx={{ fontSize: 14, color: "white" }} />
                                  </Box>
                                </Box>
                              </Grid>
                            )}
                            {user.dlBackPhotoUrl && (
                              <Grid item xs={12} sm={4}>
                                <Typography variant="caption" color="text.secondary"
                                  display="block" mb={0.5}>BACK</Typography>
                                <Box sx={{ position: "relative", borderRadius: 2, overflow: "hidden",
                                  border: "1px solid", borderColor: "divider", height: 140,
                                  backgroundColor: "grey.100", cursor: "pointer" }}
                                  onClick={() => window.open(user.dlBackPhotoUrl, "_blank")}>
                                  <img src={user.dlBackPhotoUrl} alt="DL Back"
                                    style={{ width: "100%", height: "100%", objectFit: "cover" }} />
                                  <Box sx={{ position: "absolute", top: 4, right: 4,
                                    backgroundColor: "rgba(0,0,0,0.5)", borderRadius: 1, p: 0.25 }}>
                                    <OpenInNewIcon sx={{ fontSize: 14, color: "white" }} />
                                  </Box>
                                </Box>
                              </Grid>
                            )}
                            {user.dlSelfieUrl && (
                              <Grid item xs={12} sm={4}>
                                <Typography variant="caption" color="text.secondary"
                                  display="block" mb={0.5}>SELFIE</Typography>
                                <Box sx={{ position: "relative", borderRadius: 2, overflow: "hidden",
                                  border: "1px solid", borderColor: "divider", height: 140,
                                  backgroundColor: "grey.100", cursor: "pointer" }}
                                  onClick={() => window.open(user.dlSelfieUrl, "_blank")}>
                                  <img src={user.dlSelfieUrl} alt="Selfie"
                                    style={{ width: "100%", height: "100%", objectFit: "cover" }} />
                                </Box>
                              </Grid>
                            )}
                          </Grid>

                          {/* DL metadata */}
                          <Grid container spacing={1} mb={2}>
                            {user.dlNumber && (
                              <Grid item xs={6}>
                                <Typography variant="caption" color="text.secondary">DL Number</Typography>
                                <Typography variant="body2" fontWeight={600}>{user.dlNumber}</Typography>
                              </Grid>
                            )}
                            {user.dlState && (
                              <Grid item xs={6}>
                                <Typography variant="caption" color="text.secondary">State</Typography>
                                <Typography variant="body2" fontWeight={600}>{user.dlState}</Typography>
                              </Grid>
                            )}
                            {user.dlExpiresAt && (
                              <Grid item xs={6}>
                                <Typography variant="caption" color="text.secondary">Expiry Date</Typography>
                                <Typography variant="body2" fontWeight={600}
                                  color={new Date(user.dlExpiresAt) < new Date() ? "error.main" : "text.primary"}>
                                  {dayjs(user.dlExpiresAt).format("MMM D, YYYY")}
                                  {new Date(user.dlExpiresAt) < new Date() && " ⚠️ EXPIRED"}
                                </Typography>
                              </Grid>
                            )}
                            {user.dlUploadedAt && (
                              <Grid item xs={6}>
                                <Typography variant="caption" color="text.secondary">Submitted</Typography>
                                <Typography variant="body2">
                                  {dayjs(user.dlUploadedAt).format("MMM D, YYYY h:mm A")}
                                </Typography>
                              </Grid>
                            )}
                            {user.dlApprovedAt && (
                              <Grid item xs={6}>
                                <Typography variant="caption" color="text.secondary">Approved</Typography>
                                <Typography variant="body2">
                                  {dayjs(user.dlApprovedAt).format("MMM D, YYYY")}
                                </Typography>
                              </Grid>
                            )}
                          </Grid>

                          {user.dlRejectionReason && (
                            <Alert severity="error" sx={{ mb: 2, py: 0.5 }}>
                              <strong>Rejection reason:</strong> {user.dlRejectionReason}
                            </Alert>
                          )}

                          {/* Action buttons */}
                          {user.dlStatus === "PENDING_REVIEW" && (
                            <Stack direction="row" spacing={1.5}>
                              <Button variant="contained" color="success" startIcon={<CheckCircleIcon />}
                                onClick={approveDl} disabled={actionLoading}
                                sx={{ textTransform: "none", fontWeight: 700 }}>
                                Approve DL
                              </Button>
                              <Button variant="outlined" color="error" startIcon={<CancelIcon />}
                                onClick={() => setRejectDialog(true)} disabled={actionLoading}
                                sx={{ textTransform: "none" }}>
                                Reject DL
                              </Button>
                            </Stack>
                          )}
                        </>
                      )}
                    </Paper>
                  </Grid>
                </Grid>
              </Box>
            )}

            {/* ── Tab 1: Bookings ── */}
            {tab === 1 && (
              <Box>
                {bookings.length === 0 ? (
                  <Alert severity="info">No bookings found for this user.</Alert>
                ) : bookings.map(b => (
                  <Paper key={b.id} sx={{ p: 2, mb: 1.5, borderRadius: 2,
                    borderLeft: "3px solid",
                    borderLeftColor: b.status === "COMPLETED" ? "success.main" :
                      b.status === "CANCELLED" ? "error.main" : "primary.main" }}>
                    <Stack direction="row" justifyContent="space-between">
                      <Box>
                        <Typography variant="body2" fontWeight={600}>{b.vehicleDescription}</Typography>
                        <Typography variant="caption" color="text.secondary">
                          {dayjs(b.startDate).format("MMM D")} — {dayjs(b.endDate).format("MMM D, YYYY")}
                        </Typography>
                      </Box>
                      <Stack alignItems="flex-end">
                        <Chip label={b.status} size="small"
                          color={b.status === "COMPLETED" ? "success" :
                            b.status === "CANCELLED" ? "error" : "default"}
                          sx={{ fontSize: "0.65rem", mb: 0.5 }} />
                        <Typography variant="body2" fontWeight={700}>
                          ${b.totalAmount?.toFixed(2)}
                        </Typography>
                      </Stack>
                    </Stack>
                  </Paper>
                ))}
              </Box>
            )}

            {/* ── Tab 2: Flags ── */}
            {tab === 2 && (
              <Box>
                {flags.length === 0 ? (
                  <Alert severity="success">No flags on this user.</Alert>
                ) : flags.map(f => (
                  <Paper key={f.id} sx={{ p: 2, mb: 1.5, borderRadius: 2,
                    borderLeft: "4px solid",
                    borderLeftColor: f.severity === "CRITICAL" ? "#7b1fa2" :
                      f.severity === "HIGH" ? "#d32f2f" :
                      f.severity === "MEDIUM" ? "#e65100" : "#f57c00" }}>
                    <Stack direction="row" justifyContent="space-between" mb={1}>
                      <Stack direction="row" alignItems="center" spacing={1}>
                        <FlagIcon sx={{ fontSize: 16, color: "error.main" }} />
                        <Typography variant="body2" fontWeight={700}>{f.flagType}</Typography>
                        <Chip label={f.severity} size="small"
                          sx={{ fontSize: "0.65rem", fontWeight: 700,
                            backgroundColor: f.severity === "CRITICAL" ? "#7b1fa2" :
                              f.severity === "HIGH" ? "#d32f2f" :
                              f.severity === "MEDIUM" ? "#e65100" : "#f57c00",
                            color: "white" }} />
                      </Stack>
                      <Chip label={f.status} size="small"
                        color={f.status === "RESOLVED" ? "success" : "error"}
                        sx={{ fontSize: "0.65rem" }} />
                    </Stack>
                    <Typography variant="body2" mb={0.5}>{f.reason}</Typography>
                    {f.notes && (
                      <Typography variant="caption" color="text.secondary" display="block">{f.notes}</Typography>
                    )}
                    <Stack direction="row" spacing={2} mt={1}>
                      {f.incidentDate && (
                        <Typography variant="caption" color="text.secondary">
                          Incident: {dayjs(f.incidentDate).format("MMM D, YYYY")}
                        </Typography>
                      )}
                      {f.policeReportNumber && (
                        <Typography variant="caption" color="text.secondary">
                          Report #: {f.policeReportNumber}
                        </Typography>
                      )}
                      {f.evidenceUrl && (
                        <Button size="small" href={f.evidenceUrl} target="_blank"
                          sx={{ textTransform: "none", fontSize: "0.7rem", p: 0 }}>
                          View Evidence
                        </Button>
                      )}
                    </Stack>
                    <Typography variant="caption" color="text.disabled" display="block" mt={0.5}>
                      Reported {dayjs(f.reportedAt).format("MMM D, YYYY")}
                    </Typography>
                  </Paper>
                ))}
              </Box>
            )}
          </>
        )}
      </DialogContent>

      {/* DL Rejection Dialog */}
      <Dialog open={rejectDialog} onClose={() => setRejectDialog(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>Reject Driver's License</DialogTitle>
        <DialogContent>
          <TextField fullWidth multiline rows={3} label="Reason for rejection *"
            value={rejectionReason} onChange={e => setRejectionReason(e.target.value)}
            placeholder="e.g. Photo is blurry, DL appears expired, Name does not match account..."
            sx={{ mt: 1 }} />
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setRejectDialog(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="error" onClick={rejectDl}
            disabled={actionLoading || !rejectionReason.trim()}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            {actionLoading ? <CircularProgress size={18} color="inherit" /> : "Reject & Notify User"}
          </Button>
        </DialogActions>
      </Dialog>
    </Dialog>
  );
};

export default UserDetailPanel;
