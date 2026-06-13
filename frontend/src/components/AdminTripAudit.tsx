import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, CircularProgress,
  Alert, Table, TableBody, TableCell, TableHead, TableRow,
  TableContainer, Dialog, DialogTitle, DialogContent, DialogActions,
  ImageList, ImageListItem, Divider, Badge, IconButton
} from "@mui/material";
import CameraAltIcon from "@mui/icons-material/CameraAlt";
import VerifiedUserIcon from "@mui/icons-material/VerifiedUser";
import ChatIcon from "@mui/icons-material/Chat";
import VisibilityIcon from "@mui/icons-material/Visibility";
import StarIcon from "@mui/icons-material/Star";
import api from "../api/client";
import dayjs from "dayjs";

type AuditSummary = {
  bookingId: string;
  vehicleId: string;
  identityStatus: string;
  checkinStatus: string;
  checkoutStatus: string;
  tripCompleted: boolean;
  adminPreTripPhotos: any[];
  damageReports: any[];
  messages?: any[];
};

const statusColor = (s: string): "success" | "warning" | "error" | "default" => {
  if (s === "VERIFIED" || s === "COMPLETED") return "success";
  if (s === "IN_PROGRESS" || s === "SUBMITTED") return "warning";
  if (s === "FAILED") return "error";
  return "default";
};

const AdminTripAudit: React.FC = () => {
  const [bookings, setBookings]       = useState<any[]>([]);
  const [audits, setAudits]           = useState<Record<string, AuditSummary>>({});
  const [loading, setLoading]         = useState(true);
  const [selected, setSelected]       = useState<string | null>(null);
  const [photoOpen, setPhotoOpen]     = useState(false);
  const [uploading, setUploading]     = useState(false);
  const [success, setSuccess]         = useState<string | null>(null);
  const [error, setError]             = useState<string | null>(null);
  const [reviewSending, setReviewSending] = useState<string | null>(null);
  const [reviewSent, setReviewSent]       = useState<Record<string, boolean>>({});

  useEffect(() => { fetchBookings(); }, []);

  const requestReview = async (bookingId: string) => {
    setReviewSending(bookingId);
    setError(null);
    setSuccess(null);
    try {
      await api.post(`/api/admin/bookings/${bookingId}/send-review-request`);
      setReviewSent(prev => ({ ...prev, [bookingId]: true }));
      setSuccess("Review request email sent.");
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to send review request.");
    } finally {
      setReviewSending(null);
    }
  };

  const fetchBookings = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/bookings");
      const bks = Array.isArray(res.data) ? res.data : [];
      const active = bks.filter((b: any) =>
        b.status === "CONFIRMED" || b.status === "REQUESTED"
      );
      setBookings(active);

      // Fetch audit + contract photos for each booking
      const auditMap: Record<string, AuditSummary> = {};
      await Promise.all(active.map(async (b: any) => {
        try {
          const [auditRes, photoRes] = await Promise.allSettled([
            api.get(`/api/bookings/${b.id}/audit`),
            api.get(`/api/admin/bookings/${b.id}/photos`)
          ]);
          const auditData = auditRes.status === "fulfilled" ? auditRes.value.data : {};
          const photoData = photoRes.status === "fulfilled" ? photoRes.value.data : {};
          // Merge contract photos into audit summary
          const contractPhotos = photoData?.photos || [];
          const auditPhotos = auditData?.adminPreTripPhotos || [];
          const allPhotos = [...new Set([...contractPhotos, ...auditPhotos])];
          auditMap[b.id] = { ...auditData, adminPreTripPhotos: allPhotos };
        } catch { /* skip if no audit yet */ }
      }));
      setAudits(auditMap);
    } finally { setLoading(false); }
  };

  const uploadPreTripPhotos = async (files: FileList | null) => {
    if (!files || !selected) return;
    setUploading(true); setError(null);
    try {
      const fd = new FormData();
      Array.from(files).forEach(f => fd.append("photos", f));
      await api.post(`/api/bookings/${selected}/audit/admin/photos`, fd, {
        headers: { "Content-Type": "multipart/form-data" }
      });
      setSuccess(`${files.length} pre-trip photos uploaded.`);
      setPhotoOpen(false);
      fetchBookings();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Upload failed.");
    } finally { setUploading(false); }
  };

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h6" fontWeight={700}>Trip Audit Monitor</Typography>
          <Typography variant="body2" color="text.secondary">
            Post pre-trip photos, monitor check-ins, and view damage reports.
          </Typography>
        </Box>
        <Button size="small" variant="outlined" onClick={fetchBookings} sx={{ textTransform: "none" }}>
          Refresh
        </Button>
      </Stack>

      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}
      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
        ) : bookings.length === 0 ? (
          <Box p={4} textAlign="center">
            <Typography variant="body2" color="text.secondary">No active bookings.</Typography>
          </Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Booking</strong></TableCell>
                  <TableCell><strong>Trip Dates</strong></TableCell>
                  <TableCell><strong>Identity</strong></TableCell>
                  <TableCell><strong>Check-In</strong></TableCell>
                  <TableCell><strong>Pre-Trip Photos</strong></TableCell>
                  <TableCell><strong>Damage</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {bookings.map(b => {
                  const audit = audits[b.id];
                  return (
                    <TableRow key={b.id} hover>
                      <TableCell>
                        <Typography variant="caption" sx={{ fontFamily: "monospace" }}>
                          #{b.id.slice(-8).toUpperCase()}
                        </Typography>
                      </TableCell>
                      <TableCell>
                        <Typography variant="caption">
                          {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D")}
                        </Typography>
                      </TableCell>
                      <TableCell>
                        {audit ? (
                          <Stack direction="row" alignItems="center" spacing={0.5}>
                            <Chip label={audit.identityStatus} size="small"
                              color={statusColor(audit.identityStatus)} sx={{ fontSize: "0.65rem" }} />
                            {audit.identityStatus === "VERIFIED" && <VerifiedUserIcon sx={{ fontSize: 14, color: "success.main" }} />}
                          </Stack>
                        ) : <Typography variant="caption" color="text.secondary">No audit</Typography>}
                      </TableCell>
                      <TableCell>
                        {audit ? (
                          <Chip label={audit.checkinStatus} size="small"
                            color={statusColor(audit.checkinStatus)} sx={{ fontSize: "0.65rem" }} />
                        ) : "—"}
                      </TableCell>
                      <TableCell>
                        {audit ? (
                          <Chip
                            label={`${audit.adminPreTripPhotos?.length ?? 0} photos`}
                            size="small"
                            color={(audit.adminPreTripPhotos?.length ?? 0) > 0 ? "success" : "default"}
                            sx={{ fontSize: "0.65rem" }}
                          />
                        ) : "—"}
                      </TableCell>
                      <TableCell>
                        {(audit?.damageReports?.length ?? 0) > 0 ? (
                          <Chip label={`${audit!.damageReports.length} reports`} size="small" color="error"
                            sx={{ fontSize: "0.65rem" }} />
                        ) : (
                          <Typography variant="caption" color="text.secondary">None</Typography>
                        )}
                      </TableCell>
                      <TableCell align="right">
                        <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                          <Button size="small" variant="outlined" startIcon={<CameraAltIcon />}
                            onClick={() => { setSelected(b.id); setPhotoOpen(true); }}
                            sx={{ textTransform: "none", fontSize: "0.7rem" }}>
                            Pre-Trip Photos
                          </Button>
                          <Button size="small" variant="text"
                            href={`/bookings/${b.id}/audit`} target="_blank"
                            startIcon={<VisibilityIcon />}
                            sx={{ textTransform: "none", fontSize: "0.7rem" }}>
                            View
                          </Button>
                          <Button size="small" variant="outlined" color="warning"
                            startIcon={reviewSending === b.id ? <CircularProgress size={12} /> : <StarIcon />}
                            disabled={reviewSending === b.id}
                            onClick={() => requestReview(b.id)}
                            sx={{ textTransform: "none", fontSize: "0.7rem" }}>
                            {reviewSent[b.id] ? "Sent" : "Request Review"}
                          </Button>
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

      {/* Pre-trip photo upload dialog */}
      <Dialog open={photoOpen} onClose={() => setPhotoOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>Upload Pre-Trip Photos</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <Alert severity="info">
              Upload photos of the vehicle condition before the renter picks it up.
              These will be visible to the renter as part of their trip audit.
            </Alert>

            {selected && audits[selected]?.adminPreTripPhotos?.length > 0 && (
              <Box>
                <Typography variant="subtitle2" mb={1}>
                  Existing Photos ({audits[selected].adminPreTripPhotos.length})
                </Typography>
                <ImageList cols={4} gap={6}>
                  {audits[selected].adminPreTripPhotos.map((p: any, i: number) => (
                    <ImageListItem key={i}>
                      <img src={p.url} alt={`Pre-trip ${i+1}`}
                        style={{ height: 70, objectFit: "cover", borderRadius: 6 }} />
                    </ImageListItem>
                  ))}
                </ImageList>
              </Box>
            )}

            <label htmlFor="admin-pretip-photos">
              <input id="admin-pretip-photos" type="file" accept="image/*" multiple
                style={{ display: "none" }}
                onChange={e => uploadPreTripPhotos(e.target.files)} />
              <Button component="span" variant="contained" startIcon={uploading ? <CircularProgress size={16} color="inherit" /> : <CameraAltIcon />}
                disabled={uploading} sx={{ textTransform: "none", fontWeight: 600 }}>
                {uploading ? "Uploading..." : "Select & Upload Photos"}
              </Button>
            </label>

            {error && <Alert severity="error">{error}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setPhotoOpen(false)} sx={{ textTransform: "none" }}>Close</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminTripAudit;