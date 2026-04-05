import React, { useEffect, useState } from "react";
import {
  Box, Typography, Stack, Rating, TextField, Button,
  Alert, CircularProgress, Divider, Avatar, Chip
} from "@mui/material";
import StarIcon from "@mui/icons-material/Star";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";

type Review = {
  id: string;
  userId: string;
  rating: number;
  comment: string;
  createdAt: string;
};

type Props = {
  vehicleId: string;
  vehicleName: string;
};

const VehicleReviews: React.FC<Props> = ({ vehicleId, vehicleName }) => {
  const { accessToken } = useAuth();

  const [reviews, setReviews]     = useState<Review[]>([]);
  const [loading, setLoading]     = useState(true);
  const [rating, setRating]       = useState<number | null>(0);
  const [comment, setComment]     = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError]         = useState<string | null>(null);
  const [success, setSuccess]     = useState<string | null>(null);

  useEffect(() => {
    fetchReviews();
  }, [vehicleId]);

  const fetchReviews = async () => {
    setLoading(true);
    try {
      const res = await api.get(`/api/reviews/vehicle/${vehicleId}`);
      setReviews(Array.isArray(res.data) ? res.data : []);
    } finally {
      setLoading(false);
    }
  };

  const submitReview = async () => {
    if (!rating || rating < 1) { setError("Please select a rating."); return; }
    setSubmitting(true);
    setError(null);
    try {
      await api.post("/api/reviews", { vehicleId, rating, comment });
      setSuccess("Review submitted! Thank you.");
      setRating(0);
      setComment("");
      fetchReviews();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to submit review.");
    } finally {
      setSubmitting(false);
    }
  };

  const avgRating = reviews.length
    ? reviews.reduce((s, r) => s + r.rating, 0) / reviews.length
    : 0;

  return (
    <Box>
      {/* Summary */}
      <Stack direction="row" alignItems="center" spacing={2} mb={2}>
        <Box textAlign="center">
          <Typography variant="h3" fontWeight={700} color="primary.main">
            {avgRating.toFixed(1)}
          </Typography>
          <Rating value={avgRating} precision={0.5} readOnly size="small" />
          <Typography variant="caption" color="text.secondary">
            {reviews.length} review{reviews.length !== 1 ? "s" : ""}
          </Typography>
        </Box>
        <Divider orientation="vertical" flexItem />
        <Box>
          {[5, 4, 3, 2, 1].map(star => {
            const count = reviews.filter(r => r.rating === star).length;
            const pct   = reviews.length ? (count / reviews.length) * 100 : 0;
            return (
              <Stack key={star} direction="row" alignItems="center" spacing={1}>
                <Typography variant="caption" width={8}>{star}</Typography>
                <StarIcon sx={{ fontSize: 12, color: "warning.main" }} />
                <Box sx={{ width: 100, height: 6, borderRadius: 3, backgroundColor: "grey.200", overflow: "hidden" }}>
                  <Box sx={{ width: `${pct}%`, height: "100%", backgroundColor: "warning.main" }} />
                </Box>
                <Typography variant="caption" color="text.secondary">{count}</Typography>
              </Stack>
            );
          })}
        </Box>
      </Stack>

      <Divider sx={{ mb: 2 }} />

      {/* Submit review */}
      {accessToken ? (
        <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, mb: 3 }}>
          <Typography variant="subtitle2" fontWeight={600} mb={1}>
            Leave a Review
          </Typography>
          <Stack spacing={1.5}>
            <Stack direction="row" alignItems="center" spacing={1}>
              <Typography variant="body2">Your rating:</Typography>
              <Rating
                value={rating}
                onChange={(_, v) => setRating(v)}
                precision={1}
              />
            </Stack>
            <TextField
              label="Comment (optional)"
              value={comment}
              onChange={e => setComment(e.target.value)}
              multiline
              rows={2}
              fullWidth
              size="small"
            />
            {error   && <Alert severity="error"   onClose={() => setError(null)}>{error}</Alert>}
            {success && <Alert severity="success" onClose={() => setSuccess(null)}>{success}</Alert>}
            <Button
              variant="contained"
              onClick={submitReview}
              disabled={submitting}
              size="small"
              sx={{ textTransform: "none", alignSelf: "flex-start" }}
            >
              {submitting ? <CircularProgress size={18} color="inherit" /> : "Submit Review"}
            </Button>
          </Stack>
        </Box>
      ) : (
        <Alert severity="info" sx={{ mb: 2 }}>
          Log in to leave a review. Only customers who have booked this vehicle can review it.
        </Alert>
      )}

      {/* Review list */}
      {loading ? (
        <CircularProgress size={24} />
      ) : reviews.length === 0 ? (
        <Typography variant="body2" color="text.secondary">
          No reviews yet. Be the first to review this vehicle!
        </Typography>
      ) : (
        <Stack spacing={2}>
          {reviews.map(r => (
            <Box key={r.id} sx={{ p: 2, border: "1px solid", borderColor: "divider", borderRadius: 2 }}>
              <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                <Stack direction="row" spacing={1.5} alignItems="center">
                  <Avatar sx={{ width: 32, height: 32, bgcolor: "primary.main", fontSize: 14 }}>
                    {r.userId.slice(0, 2).toUpperCase()}
                  </Avatar>
                  <Box>
                    <Rating value={r.rating} readOnly size="small" />
                    <Typography variant="caption" color="text.secondary" display="block">
                      {new Date(r.createdAt).toLocaleDateString("en-US", {
                        year: "numeric", month: "short", day: "numeric"
                      })}
                    </Typography>
                  </Box>
                </Stack>
                <Chip label={`${r.rating}/5`} size="small" color="warning" sx={{ fontWeight: 700 }} />
              </Stack>
              {r.comment && (
                <Typography variant="body2" color="text.secondary" mt={1}>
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