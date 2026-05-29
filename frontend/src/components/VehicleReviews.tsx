import React, { useEffect, useState } from "react";
import {
  Box, Typography, Stack, Rating, TextField, Button,
  Alert, CircularProgress, Divider, Avatar, Chip
} from "@mui/material";
import StarIcon          from "@mui/icons-material/Star";
import VerifiedUserIcon  from "@mui/icons-material/VerifiedUser";
import api               from "../api/client";
import { useAuth }       from "../auth/AuthContext";

type Review = {
  id: string;
  userId: string;
  displayName?: string;
  rating: number;
  comment: string;
  createdAt: string;
};

type Props = {
  vehicleId: string;
  vehicleName: string;
  bookingId?: string; // pre-fill if coming from a booking
};

const VehicleReviews: React.FC<Props> = ({ vehicleId, vehicleName, bookingId }) => {
  const { accessToken } = useAuth();

  const [reviews, setReviews]       = useState<Review[]>([]);
  const [loading, setLoading]       = useState(true);
  const [rating, setRating]         = useState<number | null>(0);
  const [comment, setComment]       = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError]           = useState<string | null>(null);
  const [success, setSuccess]       = useState<string | null>(null);

  useEffect(() => { fetchReviews(); }, [vehicleId]);

  const fetchReviews = async () => {
    setLoading(true);
    try {
      const res = await api.get(`/api/reviews/vehicle/${vehicleId}`);
      setReviews(Array.isArray(res.data) ? res.data : []);
    } catch { setReviews([]); }
    finally { setLoading(false); }
  };

  const submitReview = async () => {
    if (!rating || rating < 1) { setError("Please select a rating."); return; }
    setSubmitting(true); setError(null);
    try {
      await api.post("/api/reviews", {
        vehicleId, rating, comment,
        bookingId: bookingId || undefined
      });
      setSuccess("Thank you for your review! It helps other customers and supports our business.");
      setRating(0); setComment("");
      fetchReviews();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to submit review.");
    } finally { setSubmitting(false); }
  };

  const avgRating = reviews.length
    ? reviews.reduce((s, r) => s + r.rating, 0) / reviews.length : 0;

  const getInitials = (r: Review) => {
    if (r.displayName && r.displayName !== "Verified Renter")
      return r.displayName.substring(0, 2).toUpperCase();
    return "VR";
  };

  const getAvatarColor = (userId: string) => {
    const colors = ["#1565C0","#2e7d32","#c62828","#6a1b9a","#00838f","#e65100"];
    return colors[userId.charCodeAt(0) % colors.length];
  };

  return (
    <Box>
      {/* Summary */}
      <Stack direction="row" alignItems="center" spacing={2} mb={2}>
        <Box textAlign="center">
          <Typography variant="h3" fontWeight={700} color="primary.main">
            {reviews.length > 0 ? avgRating.toFixed(1) : "—"}
          </Typography>
          <Rating value={avgRating} precision={0.5} readOnly size="small" />
          <Typography variant="caption" color="text.secondary" display="block">
            {reviews.length} review{reviews.length !== 1 ? "s" : ""}
          </Typography>
        </Box>
        {reviews.length > 0 && (
          <>
            <Divider orientation="vertical" flexItem />
            <Box flex={1}>
              {[5, 4, 3, 2, 1].map(star => {
                const count = reviews.filter(r => r.rating === star).length;
                const pct   = reviews.length ? (count / reviews.length) * 100 : 0;
                return (
                  <Stack key={star} direction="row" alignItems="center" spacing={1} mb={0.25}>
                    <Typography variant="caption" width={8}>{star}</Typography>
                    <StarIcon sx={{ fontSize: 12, color: "warning.main" }} />
                    <Box sx={{ flex: 1, height: 6, borderRadius: 3,
                      backgroundColor: "grey.200", overflow: "hidden" }}>
                      <Box sx={{ width: `${pct}%`, height: "100%",
                        backgroundColor: "warning.main", transition: "width 0.3s" }} />
                    </Box>
                    <Typography variant="caption" color="text.secondary" width={16}>{count}</Typography>
                  </Stack>
                );
              })}
            </Box>
          </>
        )}
      </Stack>

      <Divider sx={{ mb: 2 }} />

      {/* Submit review */}
      {accessToken ? (
        <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, mb: 3,
          border: "1px solid", borderColor: "divider" }}>
          <Typography variant="subtitle2" fontWeight={700} mb={0.5}>
            Share Your Experience
          </Typography>
          <Typography variant="caption" color="text.secondary" display="block" mb={1.5}>
            Your review helps other customers and supports MCR Car Rental
          </Typography>
          <Stack spacing={1.5}>
            <Stack direction="row" alignItems="center" spacing={1}>
              <Typography variant="body2">Your rating:</Typography>
              <Rating value={rating} onChange={(_, v) => setRating(v)} precision={1} size="large" />
            </Stack>
            <TextField label="Tell us about your experience (optional)"
              value={comment} onChange={e => setComment(e.target.value)}
              multiline rows={3} fullWidth size="small"
              placeholder="How was the vehicle? Was pickup easy? Would you recommend MCR?" />
            {error   && <Alert severity="error"   onClose={() => setError(null)}>{error}</Alert>}
            {success && <Alert severity="success" onClose={() => setSuccess(null)}>{success}</Alert>}
            <Button variant="contained" onClick={submitReview} disabled={submitting}
              size="small" sx={{ textTransform: "none", alignSelf: "flex-start", px: 3 }}>
              {submitting ? <CircularProgress size={18} color="inherit" /> : "Submit Review"}
            </Button>
          </Stack>
        </Box>
      ) : (
        <Alert severity="info" sx={{ mb: 2 }}>
          Log in to leave a review. Only verified renters can review vehicles.
        </Alert>
      )}

      {/* Review list */}
      {loading ? (
        <CircularProgress size={24} />
      ) : reviews.length === 0 ? (
        <Box sx={{ textAlign: "center", py: 3 }}>
          <Typography variant="body2" color="text.secondary">
            No reviews yet — be the first to review this vehicle!
          </Typography>
        </Box>
      ) : (
        <Stack spacing={2}>
          {reviews.map(r => (
            <Box key={r.id} sx={{ p: 2, border: "1px solid", borderColor: "divider",
              borderRadius: 2, backgroundColor: "white" }}>
              <Stack direction="row" justifyContent="space-between" alignItems="flex-start" mb={1}>
                <Stack direction="row" spacing={1.5} alignItems="center">
                  <Avatar sx={{ width: 36, height: 36, fontSize: 13, fontWeight: 700,
                    bgcolor: getAvatarColor(r.userId) }}>
                    {getInitials(r)}
                  </Avatar>
                  <Box>
                    <Stack direction="row" alignItems="center" spacing={0.5}>
                      <Typography variant="body2" fontWeight={600}>
                        {r.displayName || "Verified Renter"}
                      </Typography>
                      <VerifiedUserIcon sx={{ fontSize: 14, color: "success.main" }} />
                    </Stack>
                    <Typography variant="caption" color="text.secondary">
                      {new Date(r.createdAt).toLocaleDateString("en-US", {
                        year: "numeric", month: "short", day: "numeric"
                      })}
                    </Typography>
                  </Box>
                </Stack>
                <Stack direction="row" alignItems="center" spacing={0.5}>
                  <Rating value={r.rating} readOnly size="small" />
                  <Chip label={`${r.rating}/5`} size="small" color="warning"
                    sx={{ fontWeight: 700, fontSize: "0.7rem" }} />
                </Stack>
              </Stack>
              {r.comment && (
                <Typography variant="body2" color="text.secondary" lineHeight={1.7}>
                  {r.comment}
                </Typography>
              )}
            </Box>
          ))}
        </Stack>
      )}
    </Box>
  );
};

export default VehicleReviews;
