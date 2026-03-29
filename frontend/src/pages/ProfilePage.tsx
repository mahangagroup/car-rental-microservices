import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, TextField,
  Divider, Alert, CircularProgress, Avatar, Grid
} from "@mui/material";
import PersonIcon from "@mui/icons-material/Person";
import ShieldIcon from "@mui/icons-material/Shield";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import EditIcon from "@mui/icons-material/Edit";
import SaveIcon from "@mui/icons-material/Save";
import CancelIcon from "@mui/icons-material/Cancel";
import VerifiedIcon from "@mui/icons-material/Verified";
import WarningAmberIcon from "@mui/icons-material/WarningAmber";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";

type Profile = {
  id: string;
  name: string;
  email: string;
  phone: string;
  emailVerified: boolean;
  riskScore: number;
  riskBucket: string;
  depositAmount: number;
  bookingRestricted: boolean;
  backgroundCheckNotes: string;
  createdAt: string;
};

type Booking = {
  id: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  status: string;
  totalPrice: number;
  rentalDays: number;
  depositAmount: number;
};

const riskColor = (bucket: string): "success" | "warning" | "error" => {
  if (bucket === "LOW") return "success";
  if (bucket === "MEDIUM" || bucket === "HIGH") return "warning";
  return "error";
};

const statusColor = (status: string): "success" | "warning" | "error" | "default" => {
  switch (status) {
    case "CONFIRMED": return "success";
    case "REQUESTED": return "warning";
    case "CANCELLED": return "error";
    default:          return "default";
  }
};

const ProfilePage: React.FC = () => {
  const { userId } = useAuth();

  const [profile, setProfile]     = useState<Profile | null>(null);
  const [bookings, setBookings]   = useState<Booking[]>([]);
  const [loading, setLoading]     = useState(true);
  const [editing, setEditing]     = useState(false);
  const [saving, setSaving]       = useState(false);
  const [editName, setEditName]   = useState("");
  const [editPhone, setEditPhone] = useState("");
  const [error, setError]         = useState<string | null>(null);
  const [success, setSuccess]     = useState<string | null>(null);

  useEffect(() => {
    if (!userId) return;
    (async () => {
      try {
        const [profileRes, bookingsRes] = await Promise.all([
          api.get(`/api/users/${userId}`),
          api.get(`/api/bookings/user/${userId}`),
        ]);
        setProfile(profileRes.data);
        setBookings(Array.isArray(bookingsRes.data) ? bookingsRes.data : []);
      } catch {
        setError("Failed to load profile.");
      } finally {
        setLoading(false);
      }
    })();
  }, [userId]);

  const startEdit = () => {
    if (!profile) return;
    setEditName(profile.name);
    setEditPhone(profile.phone);
    setEditing(true);
    setSuccess(null);
    setError(null);
  };

  const cancelEdit = () => {
    setEditing(false);
    setError(null);
  };

  const saveEdit = async () => {
    if (!profile) return;
    setSaving(true);
    setError(null);
    try {
      const res = await api.put(`/api/users/${userId}`, {
        name: editName,
        phone: editPhone,
      });
      setProfile({ ...profile, ...res.data });
      setEditing(false);
      setSuccess("Profile updated successfully.");
    } catch {
      setError("Failed to save changes.");
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <Box display="flex" justifyContent="center" mt={8}>
        <CircularProgress />
      </Box>
    );
  }

  if (!profile) {
    return <Alert severity="error">Could not load profile.</Alert>;
  }

  return (
    <Box maxWidth={800} mx="auto">
      <Typography variant="h5" fontWeight={700} mb={3}>My Profile</Typography>

      {/* Personal Info */}
      <Paper sx={{ p: 3, mb: 3, borderRadius: 3 }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
          <Stack direction="row" spacing={1.5} alignItems="center">
            <Avatar sx={{ bgcolor: "primary.main", width: 48, height: 48 }}>
              <PersonIcon />
            </Avatar>
            <Box>
              <Typography variant="h6" fontWeight={600}>{profile.name || "—"}</Typography>
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography variant="body2" color="text.secondary">{profile.email}</Typography>
                {profile.emailVerified
                  ? <VerifiedIcon sx={{ fontSize: 16, color: "success.main" }} />
                  : <WarningAmberIcon sx={{ fontSize: 16, color: "warning.main" }} />
                }
                <Typography variant="caption" color={profile.emailVerified ? "success.main" : "warning.main"}>
                  {profile.emailVerified ? "Verified" : "Not verified"}
                </Typography>
              </Stack>
            </Box>
          </Stack>
          {!editing && (
            <Button startIcon={<EditIcon />} onClick={startEdit} sx={{ textTransform: "none" }}>
              Edit
            </Button>
          )}
        </Stack>

        <Divider sx={{ mb: 2 }} />

        {editing ? (
          <Stack spacing={2}>
            <TextField
              label="Full Name"
              value={editName}
              onChange={e => setEditName(e.target.value)}
              fullWidth
            />
            <TextField
              label="Phone"
              value={editPhone}
              onChange={e => setEditPhone(e.target.value)}
              fullWidth
            />
            {error && <Alert severity="error">{error}</Alert>}
            <Stack direction="row" spacing={2}>
              <Button
                variant="contained"
                startIcon={saving ? <CircularProgress size={16} color="inherit" /> : <SaveIcon />}
                onClick={saveEdit}
                disabled={saving}
                sx={{ textTransform: "none" }}
              >
                Save
              </Button>
              <Button
                variant="outlined"
                startIcon={<CancelIcon />}
                onClick={cancelEdit}
                disabled={saving}
                sx={{ textTransform: "none" }}
              >
                Cancel
              </Button>
            </Stack>
          </Stack>
        ) : (
          <Grid container spacing={2}>
            <Grid size={{ xs: 12, sm: 6 }}>
              <Typography variant="caption" color="text.secondary">Full Name</Typography>
              <Typography variant="body1">{profile.name || "—"}</Typography>
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <Typography variant="caption" color="text.secondary">Phone</Typography>
              <Typography variant="body1">{profile.phone || "—"}</Typography>
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <Typography variant="caption" color="text.secondary">Email</Typography>
              <Typography variant="body1">{profile.email}</Typography>
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <Typography variant="caption" color="text.secondary">Member Since</Typography>
              <Typography variant="body1">
                {new Date(profile.createdAt).toLocaleDateString("en-US", { year: "numeric", month: "long", day: "numeric" })}
              </Typography>
            </Grid>
          </Grid>
        )}

        {success && !editing && <Alert severity="success" sx={{ mt: 2 }}>{success}</Alert>}
      </Paper>

      {/* Risk & Deposit */}
      <Paper sx={{ p: 3, mb: 3, borderRadius: 3 }}>
        <Stack direction="row" spacing={1.5} alignItems="center" mb={2}>
          <ShieldIcon color="primary" />
          <Typography variant="h6" fontWeight={600}>Risk Profile</Typography>
        </Stack>
        <Divider sx={{ mb: 2 }} />

        {profile.bookingRestricted && (
          <Alert severity="error" sx={{ mb: 2 }}>
            Your account is currently restricted pending admin review. Bookings are disabled until approved.
          </Alert>
        )}

        <Grid container spacing={2}>
          <Grid size={{ xs: 6, sm: 3 }}>
            <Typography variant="caption" color="text.secondary">Risk Level</Typography>
            <Box mt={0.5}>
              <Chip
                label={profile.riskBucket}
                color={riskColor(profile.riskBucket)}
                size="small"
                sx={{ fontWeight: 700 }}
              />
            </Box>
          </Grid>
          <Grid size={{ xs: 6, sm: 3 }}>
            <Typography variant="caption" color="text.secondary">Risk Score</Typography>
            <Typography variant="body1" fontWeight={600}>{profile.riskScore} / 6</Typography>
          </Grid>
          <Grid size={{ xs: 6, sm: 3 }}>
            <Typography variant="caption" color="text.secondary">Required Deposit</Typography>
            <Typography variant="body1" fontWeight={700} color="primary.main">
              {profile.bookingRestricted ? "Pending" : `$${profile.depositAmount.toFixed(2)}`}
            </Typography>
          </Grid>
          <Grid size={{ xs: 12 }}>
            <Typography variant="caption" color="text.secondary">Background Check Notes</Typography>
            <Typography variant="body2" mt={0.5}>{profile.backgroundCheckNotes || "—"}</Typography>
          </Grid>
        </Grid>
      </Paper>

      {/* Booking History */}
      <Paper sx={{ p: 3, borderRadius: 3 }}>
        <Stack direction="row" spacing={1.5} alignItems="center" mb={2}>
          <DirectionsCarIcon color="primary" />
          <Typography variant="h6" fontWeight={600}>Booking History</Typography>
        </Stack>
        <Divider sx={{ mb: 2 }} />

        {bookings.length === 0 ? (
          <Typography variant="body2" color="text.secondary">No bookings yet.</Typography>
        ) : (
          <Stack spacing={2}>
            {bookings.map(b => (
              <Box
                key={b.id}
                sx={{
                  p: 2,
                  border: "1px solid",
                  borderColor: "divider",
                  borderRadius: 2,
                  backgroundColor: "grey.50",
                }}
              >
                <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                  <Box>
                    <Typography variant="body2" color="text.secondary" sx={{ fontFamily: "monospace", fontSize: "0.75rem" }}>
                      Booking #{b.id.slice(-8).toUpperCase()}
                    </Typography>
                    <Typography variant="body1" fontWeight={600} mt={0.5}>
                      {new Date(b.startDate).toLocaleDateString()} → {new Date(b.endDate).toLocaleDateString()}
                    </Typography>
                    <Typography variant="body2" color="text.secondary">
                      {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""} · Deposit: ${b.depositAmount?.toFixed(2) ?? "—"}
                    </Typography>
                  </Box>
                  <Stack alignItems="flex-end" spacing={0.5}>
                    <Chip
                      label={b.status}
                      color={statusColor(b.status)}
                      size="small"
                      sx={{ fontWeight: 600 }}
                    />
                    <Typography variant="body1" fontWeight={700} color="primary.main">
                      ${b.totalPrice.toFixed(2)}
                    </Typography>
                  </Stack>
                </Stack>
              </Box>
            ))}
          </Stack>
        )}
      </Paper>
    </Box>
  );
};

export default ProfilePage;