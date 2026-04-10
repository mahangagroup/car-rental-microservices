import React, { useEffect, useState } from "react";
import api from "../api/client";
import BookingDialog from "../components/BookingDialog";
import VehicleReviews from "../components/VehicleReviews";
import {
  Grid, Card, CardContent, CardMedia, Typography, CardActions,
  Button, Rating, Stack, Box, Chip, Skeleton, Dialog,
  DialogTitle, DialogContent, IconButton, Divider, Tooltip
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import LocationOnIcon from "@mui/icons-material/LocationOn";
import StarIcon from "@mui/icons-material/Star";
import SpeedIcon from "@mui/icons-material/Speed";
import LocalTaxiIcon from "@mui/icons-material/LocalTaxi";
import CloseIcon from "@mui/icons-material/Close";
import { useAuth } from "../auth/AuthContext";
import { useNavigate } from "react-router-dom";
import dayjs from "dayjs";

type Vehicle = {
  id: string;
  make: string;
  model: string;
  year: number;
  status: string;
  dailyRate: number;
  weeklyRate?: number;
  monthlyRate?: number;
  location: string;
  averageRating?: number | null;
  imageUrl?: string;
  mileageType?: string;
  milesPerDay?: number;
  extraMileRate?: number;
  rideshareEligible?: boolean;
};

type Booking = {
  id: string;
  vehicleId: string;
  startDate: string;
  endDate: string;
  status: string;
};

const CAR_FALLBACK = "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

const VehiclesPage: React.FC = () => {
  const [vehicles, setVehicles]               = useState<Vehicle[]>([]);
  const [activeBookings, setActiveBookings]   = useState<Booking[]>([]);
  const [loading, setLoading]                 = useState(true);
  const [selectedVehicle, setSelectedVehicle] = useState<Vehicle | null>(null);
  const [dialogOpen, setDialogOpen]           = useState(false);
  const [reviewVehicle, setReviewVehicle]     = useState<Vehicle | null>(null);
  const { accessToken } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    (async () => {
      try {
        const res = await api.get("/api/vehicles");
        const data = res.data;
        setVehicles(Array.isArray(data) ? data : (data.content ?? data.vehicles ?? data.data ?? []));

        try {
          const bookingRes = await api.get("/api/bookings");
          const bookings   = Array.isArray(bookingRes.data) ? bookingRes.data : [];
          const now        = dayjs();
          setActiveBookings(bookings.filter((b: Booking) =>
            (b.status === "CONFIRMED" || b.status === "REQUESTED") &&
            dayjs(b.startDate).isBefore(now) &&
            dayjs(b.endDate).isAfter(now)
          ));
        } catch { /* bookings require auth */ }
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  const isOnTrip = (vehicleId: string) => activeBookings.some(b => b.vehicleId === vehicleId);

  const getStatus = (v: Vehicle) => {
    if (isOnTrip(v.id)) return { label: "On Trip", color: "warning" as const };
    if (v.status === "AVAILABLE") return { label: "Available", color: "success" as const };
    return { label: v.status, color: "default" as const };
  };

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
          display: "flex", flexDirection: "column",
          alignItems: "center", justifyContent: "center",
          textAlign: "center", px: 2, mx: -3, mt: -4,
        }}
      >
        <Typography variant="h3" fontWeight={700} color="white"
          sx={{ fontSize: { xs: "2rem", md: "3rem" }, letterSpacing: 1 }}>
          Drive in Style
        </Typography>
        <Typography variant="h6" color="rgba(255,255,255,0.85)" mt={1} fontWeight={300}
          sx={{ fontSize: { xs: "1rem", md: "1.25rem" } }}>
          Premium vehicles for every journey
        </Typography>
        {!accessToken && (
          <Stack direction="row" spacing={2} mt={3}>
            <Button variant="contained" size="large" onClick={() => navigate("/login")}
              sx={{ borderRadius: 2, fontWeight: 600, textTransform: "none", px: 4,
                backgroundColor: "white", color: "primary.main",
                "&:hover": { backgroundColor: "rgba(255,255,255,0.9)" } }}>
              Sign In
            </Button>
            <Button variant="outlined" size="large" onClick={() => navigate("/register")}
              sx={{ borderRadius: 2, fontWeight: 600, textTransform: "none", px: 4,
                borderColor: "white", color: "white",
                "&:hover": { borderColor: "white", backgroundColor: "rgba(255,255,255,0.1)" } }}>
              Register
            </Button>
          </Stack>
        )}
      </Box>

      <Box mt={6} mb={3}>
        <Typography variant="h5" fontWeight={600}>Available Vehicles</Typography>
        <Box sx={{ width: 48, height: 3, backgroundColor: "primary.main", mt: 1, borderRadius: 2 }} />
      </Box>

      <Grid container spacing={3}>
        {loading
          ? Array.from({ length: 6 }).map((_, i) => (
              <Grid size={{ xs: 12, sm: 6, md: 4 }} key={i}>
                <Skeleton variant="rectangular" height={200} sx={{ borderRadius: 2 }} />
                <Skeleton height={40} sx={{ mt: 1 }} />
                <Skeleton width="60%" />
              </Grid>
            ))
          : vehicles.map(v => {
              const statusInfo = getStatus(v);
              const onTrip     = isOnTrip(v.id);
              // Allow booking even if on trip (advance booking for future dates)
              const canBook    = v.status === "AVAILABLE" || onTrip;

              return (
                <Grid size={{ xs: 12, sm: 6, md: 4 }} key={v.id}>
                  <Card sx={{
                    borderRadius: 3, overflow: "hidden",
                    boxShadow: "0 4px 20px rgba(0,0,0,0.08)",
                    transition: "transform 0.2s, box-shadow 0.2s",
                    "&:hover": { transform: "translateY(-4px)", boxShadow: "0 12px 32px rgba(0,0,0,0.15)" },
                  }}>
                    <Box sx={{ position: "relative" }}>
                      <CardMedia component="img" height="200"
                        image={v.imageUrl || CAR_FALLBACK}
                        alt={`${v.make} ${v.model}`}
                        sx={{ objectFit: "cover" }}
                      />
                      {onTrip && (
                        <Box sx={{
                          position: "absolute", top: 8, left: 8,
                          backgroundColor: "rgba(0,0,0,0.65)", borderRadius: 2, px: 1.5, py: 0.5,
                        }}>
                          <Typography variant="caption" color="warning.light" fontWeight={700}>
                            🚗 Currently On Trip
                          </Typography>
                        </Box>
                      )}
                      {v.rideshareEligible && (
                        <Box sx={{
                          position: "absolute", top: 8, right: 8,
                          backgroundColor: "primary.main", borderRadius: 2, px: 1, py: 0.25,
                        }}>
                          <Stack direction="row" alignItems="center" spacing={0.25}>
                            <LocalTaxiIcon sx={{ fontSize: 12, color: "white" }} />
                            <Typography variant="caption" color="white" fontWeight={700} sx={{ fontSize: "0.65rem" }}>
                              Rideshare OK
                            </Typography>
                          </Stack>
                        </Box>
                      )}
                    </Box>

                    <CardContent sx={{ pb: 1 }}>
                      <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                        <Typography variant="h6" fontWeight={600}>{v.make} {v.model}</Typography>
                        <Chip label={statusInfo.label} size="small" color={statusInfo.color}
                          sx={{ fontSize: "0.7rem", fontWeight: 600 }} />
                      </Stack>

                      <Stack direction="row" alignItems="center" spacing={0.5} mt={0.5}>
                        <DirectionsCarIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                        <Typography variant="body2" color="text.secondary">{v.year}</Typography>
                        <Typography variant="body2" color="text.secondary" mx={0.5}>·</Typography>
                        <LocationOnIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                        <Typography variant="body2" color="text.secondary">{v.location}</Typography>
                      </Stack>

                      {/* Mileage badge */}
                      <Stack direction="row" alignItems="center" spacing={0.5} mt={0.5}>
                        <SpeedIcon sx={{ fontSize: 14, color: "text.secondary" }} />
                        <Typography variant="caption" color="text.secondary">
                          {v.mileageType === "UNLIMITED"
                            ? "Unlimited Miles"
                            : v.milesPerDay ? `${v.milesPerDay} mi/day` : "Unlimited Miles"}
                        </Typography>
                      </Stack>

                      <Stack direction="row" alignItems="center" spacing={1} mt={0.5}>
                        <Rating value={v.averageRating ?? 0} precision={0.5} readOnly size="small" />
                        <Typography variant="body2" color="text.secondary"
                          sx={{ cursor: "pointer", "&:hover": { color: "primary.main" } }}
                          onClick={() => setReviewVehicle(v)}>
                          {v.averageRating ? v.averageRating.toFixed(1) : "No reviews"}
                        </Typography>
                      </Stack>

                      {/* Pricing tiers */}
                      <Stack direction="row" spacing={1} mt={1} flexWrap="wrap">
                        <Typography variant="h6" fontWeight={700} color="primary.main">
                          ${Number(v.dailyRate).toFixed(0)}
                          <Typography component="span" variant="caption" color="text.secondary">/day</Typography>
                        </Typography>
                        {v.weeklyRate && (
                          <Typography variant="body2" color="success.main" fontWeight={600}>
                            ${Number(v.weeklyRate).toFixed(0)}
                            <Typography component="span" variant="caption" color="text.secondary">/wk</Typography>
                          </Typography>
                        )}
                        {v.monthlyRate && (
                          <Typography variant="body2" color="info.main" fontWeight={600}>
                            ${Number(v.monthlyRate).toFixed(0)}
                            <Typography component="span" variant="caption" color="text.secondary">/mo</Typography>
                          </Typography>
                        )}
                      </Stack>

                      {onTrip && (
                        <Typography variant="caption" color="warning.main" display="block" mt={0.5}>
                          📅 Book in advance for future dates
                        </Typography>
                      )}
                    </CardContent>

                    <CardActions sx={{ px: 2, pb: 2 }}>
                      <Stack direction="row" spacing={1} width="100%">
                        <Button fullWidth variant="contained"
                          disabled={!canBook}
                          onClick={() => {
                            if (!accessToken) { navigate("/login"); return; }
                            setSelectedVehicle(v);
                            setDialogOpen(true);
                          }}
                          sx={{ borderRadius: 2, fontWeight: 600, textTransform: "none", py: 1 }}>
                          {v.status !== "AVAILABLE" && !onTrip ? "Unavailable" : "Book Now"}
                        </Button>
						<Button variant="text" size="small" onClick={() => navigate(`/vehicles/${v.id}`)}
						  sx={{ textTransform: "none" }}>
						  View Details
						</Button>
                        <Button variant="outlined" startIcon={<StarIcon />}
                          onClick={() => setReviewVehicle(v)}
                          sx={{ borderRadius: 2, textTransform: "none", minWidth: "auto", px: 1.5 }}>
                          Reviews
                        </Button>
                      </Stack>
                    </CardActions>
                  </Card>
                </Grid>
              );
            })}
      </Grid>

      {/* Booking Dialog */}
      {selectedVehicle && (
        <BookingDialog
          open={dialogOpen}
          onClose={() => setDialogOpen(false)}
          vehicleId={selectedVehicle.id}
          dailyRate={Number(selectedVehicle.dailyRate)}
          weeklyRate={selectedVehicle.weeklyRate ? Number(selectedVehicle.weeklyRate) : undefined}
          monthlyRate={selectedVehicle.monthlyRate ? Number(selectedVehicle.monthlyRate) : undefined}
          mileageType={selectedVehicle.mileageType}
          milesPerDay={selectedVehicle.milesPerDay}
          extraMileRate={selectedVehicle.extraMileRate}
          rideshareEligible={selectedVehicle.rideshareEligible}
          onBooked={() => setDialogOpen(false)}
        />
      )}

      {/* Reviews Dialog */}
      <Dialog open={!!reviewVehicle} onClose={() => setReviewVehicle(null)} maxWidth="sm" fullWidth>
        <DialogTitle>
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Typography fontWeight={700}>{reviewVehicle?.make} {reviewVehicle?.model} Reviews</Typography>
            <IconButton onClick={() => setReviewVehicle(null)} size="small"><CloseIcon /></IconButton>
          </Stack>
        </DialogTitle>
        <Divider />
        <DialogContent>
          {reviewVehicle && (
            <VehicleReviews vehicleId={reviewVehicle.id} vehicleName={`${reviewVehicle.make} ${reviewVehicle.model}`} />
          )}
        </DialogContent>
      </Dialog>
    </>
  );
};

export default VehiclesPage;