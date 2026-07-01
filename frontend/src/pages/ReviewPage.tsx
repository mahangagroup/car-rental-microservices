import React, { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import {
  Box, Paper, Typography, Stack, Rating, TextField,
  Button, Alert, CircularProgress
} from "@mui/material";
import StarIcon from "@mui/icons-material/Star";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";

const ReviewPage: React.FC = () => {
  const { vehicleId, bookingId } = useParams<{ vehicleId: string; bookingId: string }>();
  const { accessToken } = useAuth();
  const navigate = useNavigate();

  const [vehicle,    setVehicle]    = useState<any>(null);
  const [rating,     setRating]     = useState<number | null>(0);
  const [comment,    setComment]    = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [success,    setSuccess]    = useState(false);
  const [error,      setError]      = useState<string | null>(null);

  useEffect(() => {
    if (vehicleId) {
      api.get(`/api/vehicles/${vehicleId}`).then(r => setVehicle(r.data)).catch(() => {});
    }
    // Auto-redirect to login if session expired
    if (!accessToken) {
      navigate(`/login?redirect=/review/${vehicleId}/${bookingId}`);
    }
  }, [vehicleId, accessToken]);

  const handleSubmit = async () => {
    if (!rating || rating < 1) { setError("Please select a star rating."); return; }
    if (!accessToken) { navigate(`/login?redirect=/review/${vehicleId}/${bookingId}`); return; }
    setSubmitting(true); setError(null);
    try {
      await api.post("/api/reviews", { vehicleId, bookingId, rating, comment });
      setSuccess(true);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to submit review. Please try again.");
    } finally { setSubmitting(false); }
  };

  const vehicleName = vehicle
    ? `${vehicle.year} ${vehicle.make} ${vehicle.model}`
    : "your vehicle";

  if (success) return (
    <Box sx={{ minHeight: "100vh", display: "flex", alignItems: "center",
      justifyContent: "center", backgroundColor: "#f5f5f5", p: 2 }}>
      <Paper sx={{ p: 4, maxWidth: 480, width: "100%", borderRadius: 3, textAlign: "center" }}>
        <Typography fontSize="3rem">⭐</Typography>
        <Typography variant="h5" fontWeight={700} mt={1} mb={1}>Thank You!</Typography>
        <Typography color="text.secondary" mb={3}>
          Your review for <strong>{vehicleName}</strong> has been submitted.
          It helps other customers and supports our business!
        </Typography>
        <Stack spacing={1.5}>
          <Button variant="contained" onClick={() => navigate("/dashboard")}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
            Go to Dashboard
          </Button>
          <Button variant="outlined"
            href="https://share.google/bjzQzS5yVprDHJA0U"
            target="_blank"
            sx={{ textTransform: "none", borderRadius: 2, borderColor: "#EA4335", color: "#EA4335" }}>
            📍 Also Review on Google
          </Button>
        </Stack>
      </Paper>
    </Box>
  );

  return (
    <Box sx={{ minHeight: "100vh", backgroundColor: "#f5f5f5",
      display: "flex", alignItems: "center", justifyContent: "center", p: 2 }}>
      <Paper sx={{ p: 4, maxWidth: 480, width: "100%", borderRadius: 3 }}>
        {/* Header */}
        <Stack direction="row" alignItems="center" spacing={1.5} mb={3}>
          <Typography fontSize="2rem">🚗</Typography>
          <Box>
            <Typography variant="h6" fontWeight={700}>Leave a Review</Typography>
            <Typography variant="body2" color="text.secondary">{vehicleName}</Typography>
          </Box>
        </Stack>

        {!accessToken && (
          <Alert severity="warning" sx={{ mb: 2 }}>
            Please <Button size="small" onClick={() => navigate(`/login?redirect=/review/${vehicleId}/${bookingId}`)}
              sx={{ textTransform: "none", p: 0, minWidth: 0, fontWeight: 700 }}>sign in</Button> to leave a review.
          </Alert>
        )}

        <Stack spacing={3}>
          {/* Star Rating */}
          <Box>
            <Typography variant="subtitle2" fontWeight={700} mb={1}>
              How was your experience? *
            </Typography>
            <Rating
              value={rating}
              onChange={(_, v) => setRating(v)}
              size="large"
              emptyIcon={<StarIcon style={{ opacity: 0.3 }} fontSize="inherit" />}
            />
            <Typography variant="caption" color="text.secondary" display="block" mt={0.5}>
              {rating === 1 ? "Poor" : rating === 2 ? "Fair" : rating === 3 ? "Good" :
               rating === 4 ? "Very Good" : rating === 5 ? "Excellent!" : "Select a rating"}
            </Typography>
          </Box>

          {/* Comment */}
          <TextField
            label="Tell us about your experience (optional)"
            multiline rows={4} fullWidth
            value={comment}
            onChange={e => setComment(e.target.value)}
            placeholder="Was the vehicle clean? How was the pickup/dropoff? Would you recommend MCR?"
          />

          {error && <Alert severity="error">{error}</Alert>}

          <Button
            variant="contained" size="large" fullWidth
            onClick={handleSubmit}
            disabled={submitting || !accessToken}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.5 }}>
            {submitting ? <CircularProgress size={24} color="inherit" /> : "⭐ Submit Review"}
          </Button>

          <Button variant="text" onClick={() => navigate("/dashboard")}
            sx={{ textTransform: "none", color: "text.secondary" }}>
            Skip for now
          </Button>
        </Stack>
      </Paper>
    </Box>
  );
};

export default ReviewPage;
