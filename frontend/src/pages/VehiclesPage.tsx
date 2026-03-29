import React, { useEffect, useState } from "react";
import api from "../api/client";
import BookingDialog from "../components/BookingDialog";
import {
  Grid, Card, CardContent, CardMedia, Typography, CardActions,
  Button, Rating, Stack, Box, Chip, Skeleton
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import LocationOnIcon from "@mui/icons-material/LocationOn";
import { useAuth } from "../auth/AuthContext";
import { useNavigate } from "react-router-dom";

type Vehicle = {
  id: string;
  make: string;
  model: string;
  year: number;
  status: string;
  dailyRate: number;
  location: string;
  averageRating?: number | null;
  imageUrl?: string;
};

const CAR_FALLBACK = "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

const VehiclesPage: React.FC = () => {
  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [loading, setLoading] = useState(true);
  const [selectedVehicle, setSelectedVehicle] = useState<{ id: string; dailyRate?: number } | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const { accessToken } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    (async () => {
      try {
        const res = await api.get("/api/vehicles");
        const data = res.data;
        // Handles: bare array, { vehicles: [] }, { data: [] }, Spring Boot Page { content: [] }
        setVehicles(Array.isArray(data) ? data : (data.vehicles ?? data.data ?? data.content ?? []));
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  return (
    <>
      {/* Hero Banner */}
      <Box
        sx={{
          position: "relative",
          height: { xs: 260, md: 400 },
          backgroundImage: `linear-gradient(to bottom, rgba(0,0,0,0.45), rgba(0,0,0,0.75)),
            url(https://images.unsplash.com/photo-1492144534655-ae79c964c9d7?auto=format&fit=crop&w=1600&q=80)`,
          backgroundSize: "cover",
          backgroundPosition: "center",
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          justifyContent: "center",
          textAlign: "center",
          px: 2,
          mx: -3,
          mt: -4,
        }}
      >
        <Typography
          variant="h3"
          fontWeight={700}
          color="white"
          sx={{ fontSize: { xs: "2rem", md: "3rem" }, letterSpacing: 1 }}
        >
          Drive in Style
        </Typography>
        <Typography
          variant="h6"
          color="rgba(255,255,255,0.85)"
          mt={1}
          fontWeight={300}
          sx={{ fontSize: { xs: "1rem", md: "1.25rem" } }}
        >
          Premium vehicles for every journey
        </Typography>
        {!accessToken && (
          <Stack direction="row" spacing={2} mt={3}>
            <Button
              variant="contained"
              size="large"
              onClick={() => navigate("/login")}
              sx={{
                borderRadius: 2,
                fontWeight: 600,
                textTransform: "none",
                px: 4,
                backgroundColor: "white",
                color: "primary.main",
                "&:hover": { backgroundColor: "rgba(255,255,255,0.9)" },
              }}
            >
              Sign In
            </Button>
            <Button
              variant="outlined"
              size="large"
              onClick={() => navigate("/register")}
              sx={{
                borderRadius: 2,
                fontWeight: 600,
                textTransform: "none",
                px: 4,
                borderColor: "white",
                color: "white",
                "&:hover": { borderColor: "white", backgroundColor: "rgba(255,255,255,0.1)" },
              }}
            >
              Register
            </Button>
          </Stack>
        )}
      </Box>

      {/* Section Title */}
      <Box mt={6} mb={3}>
        <Typography variant="h5" fontWeight={600} color="text.primary">
          Available Vehicles
        </Typography>
        <Box sx={{ width: 48, height: 3, backgroundColor: "primary.main", mt: 1, borderRadius: 2 }} />
      </Box>

      {/* Vehicle Grid */}
      <Grid container spacing={3}>
        {loading
          ? Array.from({ length: 6 }).map((_, i) => (
              <Grid size={{ xs: 12, sm: 6, md: 4 }} key={i}>
                <Skeleton variant="rectangular" height={200} sx={{ borderRadius: 2 }} />
                <Skeleton height={40} sx={{ mt: 1 }} />
                <Skeleton width="60%" />
              </Grid>
            ))
          : vehicles.map((v) => (
              <Grid size={{ xs: 12, sm: 6, md: 4 }} key={v.id}>
                <Card
                  sx={{
                    borderRadius: 3,
                    overflow: "hidden",
                    boxShadow: "0 4px 20px rgba(0,0,0,0.08)",
                    transition: "transform 0.2s, box-shadow 0.2s",
                    "&:hover": {
                      transform: "translateY(-4px)",
                      boxShadow: "0 12px 32px rgba(0,0,0,0.15)",
                    },
                  }}
                >
                  <CardMedia
                    component="img"
                    height="200"
                    image={v.imageUrl || CAR_FALLBACK}
                    alt={`${v.make} ${v.model}`}
                    sx={{ objectFit: "cover" }}
                  />
                  <CardContent sx={{ pb: 1 }}>
                    <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                      <Typography variant="h6" fontWeight={600}>
                        {v.make} {v.model}
                      </Typography>
                      <Chip
                        label={v.status}
                        size="small"
                        color={v.status === "AVAILABLE" ? "success" : "default"}
                        sx={{ fontSize: "0.7rem", fontWeight: 600 }}
                      />
                    </Stack>

                    <Stack direction="row" alignItems="center" spacing={0.5} mt={0.5}>
                      <DirectionsCarIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                      <Typography variant="body2" color="text.secondary">
                        {v.year}
                      </Typography>
                      <Typography variant="body2" color="text.secondary" mx={0.5}>·</Typography>
                      <LocationOnIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                      <Typography variant="body2" color="text.secondary">
                        {v.location}
                      </Typography>
                    </Stack>

                    <Stack direction="row" alignItems="center" spacing={1} mt={1}>
                      <Rating value={v.averageRating ?? 0} precision={0.5} readOnly size="small" />
                      <Typography variant="body2" color="text.secondary">
                        {v.averageRating ? v.averageRating.toFixed(1) : "No reviews"}
                      </Typography>
                    </Stack>

                    <Typography mt={1.5} variant="h6" fontWeight={700} color="primary.main">
                      ${v.dailyRate.toFixed(2)}
                      <Typography component="span" variant="body2" color="text.secondary" fontWeight={400}>
                        {" "}/day
                      </Typography>
                    </Typography>
                  </CardContent>

                  <CardActions sx={{ px: 2, pb: 2 }}>
                    <Button
                      fullWidth
                      variant="contained"
                      disabled={v.status !== "AVAILABLE"}
                      onClick={() => {
                        if (!accessToken) {
                          navigate("/login");
                          return;
                        }
                        setSelectedVehicle({ id: v.id, dailyRate: v.dailyRate });
                        setDialogOpen(true);
                      }}
                      sx={{
                        borderRadius: 2,
                        fontWeight: 600,
                        textTransform: "none",
                        fontSize: "0.95rem",
                        py: 1,
                      }}
                    >
                      {v.status === "AVAILABLE" ? "Book Now" : "Unavailable"}
                    </Button>
                  </CardActions>
                </Card>
              </Grid>
            ))}
      </Grid>

      <BookingDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        vehicleId={selectedVehicle?.id ?? ""}
        dailyRate={selectedVehicle?.dailyRate}
        onBooked={(bookingId) => {
          alert("Booking created: " + bookingId);
          setDialogOpen(false);
        }}
      />
    </>
  );
};

export default VehiclesPage;