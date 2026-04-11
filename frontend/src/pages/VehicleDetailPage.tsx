import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, Grid,
  Divider, CircularProgress, Alert, Avatar, Rating,
  ImageList, ImageListItem, Dialog, DialogContent, IconButton
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import LocationOnIcon from "@mui/icons-material/LocationOn";
import SpeedIcon from "@mui/icons-material/Speed";
import LocalGasStationIcon from "@mui/icons-material/LocalGasStation";
import PeopleIcon from "@mui/icons-material/People";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import LocalTaxiIcon from "@mui/icons-material/LocalTaxi";
import CloseIcon from "@mui/icons-material/Close";
import ArrowBackIcon from "@mui/icons-material/ArrowBack";
import { useParams, useNavigate } from "react-router-dom";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import BookingDialog from "../components/BookingDialog";

type Vehicle = {
  id: string; make: string; model: string; year: number;
  plate: string; status: string; location: string; description: string;
  transmission: string; fuelType: string; mpg: number; seats: number;
  minAge: number; imageUrl: string; photoUrls: string[];
  dailyRate: number; weeklyRate?: number; monthlyRate?: number;
  mileageType: string; milesPerDay?: number; extraMileRate?: number;
  rideshareEligible: boolean; averageRating?: number;
  noSmoking: boolean; petFriendly: boolean; noOffRoading: boolean;
  customRules?: string[];
  features?: {
    adaptiveCruiseControl: boolean; allWheelDrive: boolean; backupCamera: boolean;
    blindSpotWarning: boolean; brakeAssist: boolean; laneDepartureWarning: boolean;
    laneKeepingAssist: boolean; androidAuto: boolean; appleCarPlay: boolean;
    bluetooth: boolean; usbCharger: boolean; usbInput: boolean;
    gps: boolean; keylessEntry: boolean; tollPass: boolean;
    heatedSeats: boolean; sunroof: boolean; customFeatures?: string[];
  };
  pickupLocationIds?: string[];
};

type PickupLocation = {
  id: string; name: string; address: string; pickupFee: number;
  isHomeBase: boolean; isDelivery: boolean; deliveryRadius: number;
};

const CAR_FALLBACK = "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

const FEATURE_GROUPS = [
  { label: "Safety", color: "error" as const, keys: [
    ["adaptiveCruiseControl", "Adaptive Cruise Control"],
    ["allWheelDrive", "All-Wheel Drive"],
    ["backupCamera", "Backup Camera"],
    ["blindSpotWarning", "Blind Spot Warning"],
    ["brakeAssist", "Brake Assist"],
    ["laneDepartureWarning", "Lane Departure Warning"],
    ["laneKeepingAssist", "Lane Keeping Assist"],
  ]},
  { label: "Device Connectivity", color: "primary" as const, keys: [
    ["androidAuto", "Android Auto"],
    ["appleCarPlay", "Apple CarPlay"],
    ["bluetooth", "Bluetooth"],
    ["usbCharger", "USB Charger"],
    ["usbInput", "USB Input"],
  ]},
  { label: "Convenience", color: "success" as const, keys: [
    ["gps", "GPS"],
    ["keylessEntry", "Keyless Entry"],
    ["tollPass", "Toll Pass"],
    ["heatedSeats", "Heated Seats"],
    ["sunroof", "Sunroof"],
  ]},
];

const VehicleDetailPage: React.FC = () => {
  const { id }   = useParams<{ id: string }>();
  const navigate  = useNavigate();
  const { accessToken } = useAuth();

  const [vehicle, setVehicle]             = useState<Vehicle | null>(null);
  const [locations, setLocations]         = useState<PickupLocation[]>([]);
  const [loading, setLoading]             = useState(true);
  const [error, setError]                 = useState<string | null>(null);
  const [bookingOpen, setBookingOpen]     = useState(false);
  const [lightbox, setLightbox]           = useState<string | null>(null);

  useEffect(() => {
    if (!id) return;
    Promise.all([
      api.get(`/api/vehicles/${id}`),
      api.get("/api/vehicles/pickup-locations"),
    ]).then(([vRes, lRes]) => {
      setVehicle(vRes.data);
      const allLocs = Array.isArray(lRes.data) ? lRes.data : [];
      // Filter to only this vehicle's locations if specified
      const vehicleLocIds = vRes.data.pickupLocationIds;
      setLocations(vehicleLocIds?.length
        ? allLocs.filter((l: PickupLocation) => vehicleLocIds.includes(l.id))
        : allLocs
      );
    }).catch(() => setError("Failed to load vehicle details."))
      .finally(() => setLoading(false));
  }, [id]);

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress /></Box>;
  if (error || !vehicle) return <Alert severity="error">{error || "Vehicle not found."}</Alert>;

  const allPhotos = [vehicle.imageUrl, ...(vehicle.photoUrls ?? [])].filter(Boolean) as string[];
  const activeFeatures = vehicle.features
    ? FEATURE_GROUPS.flatMap(g => g.keys.filter(([key]) => (vehicle.features as any)[key]).map(([, label]) => ({ label, group: g.label, color: g.color })))
    : [];

  return (
    <Box maxWidth={1000} mx="auto">
      {/* Back */}
      <Button startIcon={<ArrowBackIcon />} onClick={() => navigate("/")}
        sx={{ textTransform: "none", mb: 2 }}>
        Back to Vehicles
      </Button>

      {/* Hero image */}
      <Box sx={{ position: "relative", borderRadius: 3, overflow: "hidden", mb: 3 }}>
        <Box
          component="img"
          src={vehicle.imageUrl || CAR_FALLBACK}
          alt={`${vehicle.make} ${vehicle.model}`}
          onError={(e: any) => { e.target.src = CAR_FALLBACK; }}
          sx={{ width: "100%", height: { xs: 220, md: 380 }, objectFit: "cover" }}
        />
        <Box sx={{
          position: "absolute", bottom: 0, left: 0, right: 0,
          background: "linear-gradient(to top, rgba(0,0,0,0.7), transparent)",
          p: 3,
        }}>
          <Typography variant="h4" fontWeight={700} color="white">
            {vehicle.make} {vehicle.model}
          </Typography>
          <Stack direction="row" spacing={1} alignItems="center">
            <Typography variant="h6" color="white" fontWeight={300}>{vehicle.year}</Typography>
            <Chip label={vehicle.status} size="small"
              color={vehicle.status === "AVAILABLE" ? "success" : "default"}
              sx={{ fontWeight: 700 }} />
            {vehicle.rideshareEligible && (
              <Chip icon={<LocalTaxiIcon />} label="Rideshare OK" size="small" color="primary" />
            )}
          </Stack>
        </Box>
      </Box>

      <Grid container spacing={3}>
        {/* Left column */}
        <Grid item xs={12} md={7}>

          {/* Quick specs */}
          <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
            <Typography variant="h6" fontWeight={700} mb={2}>Vehicle Specs</Typography>
            <Grid container spacing={2}>
              {[
                { icon: <DirectionsCarIcon />, label: "Transmission", value: vehicle.transmission || "Automatic" },
                { icon: <LocalGasStationIcon />, label: "Fuel", value: `${vehicle.fuelType || "Regular"}${vehicle.mpg ? ` · ${vehicle.mpg} MPG` : ""}` },
                { icon: <PeopleIcon />, label: "Seats", value: `${vehicle.seats || 5} passengers` },
                { icon: <SpeedIcon />, label: "Mileage", value: vehicle.mileageType === "UNLIMITED" ? "Unlimited" : `${vehicle.milesPerDay} mi/day` },
                { icon: <LocationOnIcon />, label: "Location", value: vehicle.location },
                { icon: <PeopleIcon />, label: "Min. Age", value: `${vehicle.minAge || 21}+` },
              ].map(spec => (
                <Grid item xs={6} sm={4} key={spec.label}>
                  <Stack direction="row" spacing={1} alignItems="flex-start">
                    <Box sx={{ color: "primary.main", mt: 0.25, "& svg": { fontSize: 18 } }}>{spec.icon}</Box>
                    <Box>
                      <Typography variant="caption" color="text.secondary">{spec.label}</Typography>
                      <Typography variant="body2" fontWeight={600}>{spec.value}</Typography>
                    </Box>
                  </Stack>
                </Grid>
              ))}
            </Grid>
          </Paper>

          {/* Description */}
          {vehicle.description && (
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="h6" fontWeight={700} mb={1}>About This Vehicle</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ lineHeight: 1.8 }}>
                {vehicle.description}
              </Typography>
            </Paper>
          )}

          {/* Features */}
          {activeFeatures.length > 0 && (
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="h6" fontWeight={700} mb={2}>Vehicle Features</Typography>
              {FEATURE_GROUPS.map(group => {
                const groupFeatures = group.keys.filter(([key]) => (vehicle.features as any)?.[key]);
                if (groupFeatures.length === 0) return null;
                return (
                  <Box key={group.label} mb={2}>
                    <Chip label={group.label} color={group.color} size="small"
                      sx={{ mb: 1, fontWeight: 700 }} />
                    <Stack direction="row" spacing={1} flexWrap="wrap">
                      {groupFeatures.map(([, label]) => (
                        <Stack key={label} direction="row" alignItems="center" spacing={0.5} sx={{ mb: 0.5 }}>
                          <CheckCircleIcon sx={{ fontSize: 14, color: "success.main" }} />
                          <Typography variant="body2">{label}</Typography>
                        </Stack>
                      ))}
                    </Stack>
                  </Box>
                );
              })}
              {vehicle.features?.customFeatures?.length ? (
                <Box>
                  <Chip label="Additional" color="info" size="small" sx={{ mb: 1, fontWeight: 700 }} />
                  <Stack direction="row" spacing={1} flexWrap="wrap">
                    {vehicle.features.customFeatures.map(f => (
                      <Stack key={f} direction="row" alignItems="center" spacing={0.5} sx={{ mb: 0.5 }}>
                        <CheckCircleIcon sx={{ fontSize: 14, color: "info.main" }} />
                        <Typography variant="body2">{f}</Typography>
                      </Stack>
                    ))}
                  </Stack>
                </Box>
              ) : null}
            </Paper>
          )}

          {/* Rules */}
          <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
            <Typography variant="h6" fontWeight={700} mb={2}>Rules of the Road</Typography>
            <Stack spacing={0.75}>
              {vehicle.noSmoking && (
                <Stack direction="row" spacing={1} alignItems="center">
                  <Typography variant="body2">🚭</Typography>
                  <Typography variant="body2">No smoking — $150 fine</Typography>
                </Stack>
              )}
              {!vehicle.petFriendly && (
                <Stack direction="row" spacing={1} alignItems="center">
                  <Typography variant="body2">🐾</Typography>
                  <Typography variant="body2">No pets allowed</Typography>
                </Stack>
              )}
              {vehicle.petFriendly && (
                <Stack direction="row" spacing={1} alignItems="center">
                  <CheckCircleIcon sx={{ fontSize: 16, color: "success.main" }} />
                  <Typography variant="body2">Pet friendly</Typography>
                </Stack>
              )}
              {vehicle.noOffRoading && (
                <Stack direction="row" spacing={1} alignItems="center">
                  <Typography variant="body2">⛰️</Typography>
                  <Typography variant="body2">No off-roading</Typography>
                </Stack>
              )}
              {vehicle.customRules?.map(r => (
                <Stack key={r} direction="row" spacing={1} alignItems="center">
                  <Typography variant="body2">•</Typography>
                  <Typography variant="body2">{r}</Typography>
                </Stack>
              ))}
            </Stack>

            <Divider sx={{ my: 2 }} />
            <Typography variant="subtitle2" fontWeight={700} mb={1}>Included in the Price</Typography>
            {[
              "Skip the rental counter — use the app for pickup and return",
              "Add additional drivers for free",
              "30-minute return grace period",
              "Free 24/7 roadside assistance",
              "24/7 customer support",
            ].map(item => (
              <Stack key={item} direction="row" spacing={1} alignItems="center" mb={0.5}>
                <CheckCircleIcon sx={{ fontSize: 14, color: "success.main" }} />
                <Typography variant="body2" color="text.secondary">{item}</Typography>
              </Stack>
            ))}
          </Paper>

          {/* Photo gallery */}
          {allPhotos.length > 1 && (
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="h6" fontWeight={700} mb={2}>
                Photos ({allPhotos.length})
              </Typography>
              <ImageList cols={3} gap={8} sx={{ borderRadius: 2, overflow: "hidden" }}>
                {allPhotos.map((src, i) => (
                  <ImageListItem key={i} sx={{ cursor: "pointer" }} onClick={() => setLightbox(src)}>
                    <img src={src} alt={`Photo ${i + 1}`}
                      style={{ height: 120, objectFit: "cover", borderRadius: 4 }}
                      onError={(e: any) => { e.target.src = CAR_FALLBACK; }} />
                  </ImageListItem>
                ))}
              </ImageList>
            </Paper>
          )}
        </Grid>

        {/* Right column — pricing + booking + locations */}
        <Grid item xs={12} md={5}>
          <Box sx={{ position: { md: "sticky" }, top: 24 }}>
            {/* Pricing card */}
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3, border: "2px solid", borderColor: "primary.main" }}>
              <Stack spacing={1.5}>
                <Stack direction="row" justifyContent="space-between" alignItems="center">
                  <Typography variant="h4" fontWeight={700} color="primary.main">
                    ${Number(vehicle.dailyRate).toFixed(0)}
                  </Typography>
                  <Typography variant="body2" color="text.secondary">/day</Typography>
                </Stack>
                {vehicle.weeklyRate && (
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Weekly rate</Typography>
                    <Typography variant="body2" fontWeight={600} color="success.main">
                      ${Number(vehicle.weeklyRate).toFixed(0)}/wk
                    </Typography>
                  </Stack>
                )}
                {vehicle.monthlyRate && (
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Monthly rate</Typography>
                    <Typography variant="body2" fontWeight={600} color="info.main">
                      ${Number(vehicle.monthlyRate).toFixed(0)}/mo
                    </Typography>
                  </Stack>
                )}

                <Divider />

                <Stack direction="row" alignItems="center" spacing={1}>
                  <Rating value={vehicle.averageRating ?? 0} precision={0.5} readOnly size="small" />
                  <Typography variant="body2" color="text.secondary">
                    {vehicle.averageRating ? vehicle.averageRating.toFixed(1) : "No reviews yet"}
                  </Typography>
                </Stack>

                <Button
                  fullWidth
                  variant="contained"
                  size="large"
                  disabled={vehicle.status !== "AVAILABLE"}
                  onClick={() => {
                    if (!accessToken) { navigate("/login"); return; }
                    setBookingOpen(true);
                  }}
                  sx={{ borderRadius: 2, fontWeight: 700, textTransform: "none", py: 1.5, fontSize: "1rem" }}
                >
                  {vehicle.status === "AVAILABLE"
                    ? accessToken ? "Book Now" : "Sign In to Book"
                    : "Currently Unavailable"}
                </Button>

                {!accessToken && (
                  <Typography variant="caption" color="text.secondary" textAlign="center">
                    <Button size="small" onClick={() => navigate("/register")} sx={{ textTransform: "none", p: 0, minWidth: 0 }}>
                      Create an account
                    </Button>{" "}
                    to book this vehicle
                  </Typography>
                )}
              </Stack>
            </Paper>

            {/* Pickup Locations */}
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="h6" fontWeight={700} mb={2}>
                <LocationOnIcon sx={{ fontSize: 20, mr: 0.5, verticalAlign: "middle" }} />
                Pickup Locations
              </Typography>
              <Stack spacing={1.5}>
                {locations.map(loc => (
                  <Box key={loc.id} sx={{
                    p: 1.5, borderRadius: 2, border: "1px solid",
                    borderColor: loc.isHomeBase ? "success.main" : "divider",
                    backgroundColor: loc.isHomeBase ? "success.50" : "grey.50",
                  }}>
                    <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                      <Box flex={1}>
                        <Stack direction="row" spacing={0.5} alignItems="center" mb={0.25}>
                          <Typography variant="body2" fontWeight={600}>{loc.name}</Typography>
                          {loc.isHomeBase && (
                            <Chip label="Free" size="small" color="success" sx={{ fontSize: "0.6rem", height: 16 }} />
                          )}
                          {loc.isDelivery && (
                            <Chip label={`Delivery ≤${loc.deliveryRadius}mi`} size="small" color="info" sx={{ fontSize: "0.6rem", height: 16 }} />
                          )}
                        </Stack>
                        <Typography variant="caption" color="text.secondary">{loc.address}</Typography>
                      </Box>
                      {!loc.isHomeBase && (
                        <Chip
                          label={`+$${loc.pickupFee.toFixed(0)}`}
                          size="small"
                          color="warning"
                          sx={{ fontWeight: 700, fontSize: "0.7rem", ml: 1 }}
                        />
                      )}
                    </Stack>
                  </Box>
                ))}
              </Stack>
            </Paper>
          </Box>
        </Grid>
      </Grid>

      {/* Booking Dialog */}
      {bookingOpen && (
        <BookingDialog
          open={bookingOpen}
          onClose={() => setBookingOpen(false)}
          vehicleId={vehicle.id}
          dailyRate={Number(vehicle.dailyRate)}
          weeklyRate={vehicle.weeklyRate ? Number(vehicle.weeklyRate) : undefined}
          monthlyRate={vehicle.monthlyRate ? Number(vehicle.monthlyRate) : undefined}
          mileageType={vehicle.mileageType}
          milesPerDay={vehicle.milesPerDay}
          extraMileRate={vehicle.extraMileRate}
          rideshareEligible={vehicle.rideshareEligible}
          onBooked={() => setBookingOpen(false)}
        />
      )}

      {/* Photo lightbox */}
      <Dialog open={!!lightbox} onClose={() => setLightbox(null)} maxWidth="lg">
        <DialogContent sx={{ p: 0, position: "relative" }}>
          <IconButton onClick={() => setLightbox(null)}
            sx={{ position: "absolute", top: 8, right: 8, backgroundColor: "rgba(0,0,0,0.5)", color: "white", zIndex: 1 }}>
            <CloseIcon />
          </IconButton>
          <img src={lightbox!} alt="Vehicle" style={{ maxWidth: "90vw", maxHeight: "80vh", display: "block" }} />
        </DialogContent>
      </Dialog>
    </Box>
  );
};

export default VehicleDetailPage;