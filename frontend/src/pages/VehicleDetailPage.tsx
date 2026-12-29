import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, Grid,
  Divider, CircularProgress, Alert, Rating,
  ImageList, ImageListItem, Dialog, DialogContent, IconButton,
  Snackbar, Tooltip
} from "@mui/material";
import DirectionsCarIcon   from "@mui/icons-material/DirectionsCar";
import LocationOnIcon      from "@mui/icons-material/LocationOn";
import SpeedIcon           from "@mui/icons-material/Speed";
import LocalGasStationIcon from "@mui/icons-material/LocalGasStation";
import PeopleIcon          from "@mui/icons-material/People";
import CheckCircleIcon     from "@mui/icons-material/CheckCircle";
import LocalTaxiIcon       from "@mui/icons-material/LocalTaxi";
import CloseIcon           from "@mui/icons-material/Close";
import ArrowBackIcon       from "@mui/icons-material/ArrowBack";
import ShareIcon           from "@mui/icons-material/Share";
import ContentCopyIcon     from "@mui/icons-material/ContentCopy";
import FacebookIcon        from "@mui/icons-material/Facebook";
import WhatsAppIcon        from "@mui/icons-material/WhatsApp";
import { useParams, useNavigate } from "react-router-dom";
import api                 from "../api/client";
import { useAuth }         from "../auth/AuthContext";
import BookingDialog       from "../components/BookingDialog";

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

  const [vehicle, setVehicle]         = useState<Vehicle | null>(null);
  const [locations, setLocations]     = useState<PickupLocation[]>([]);
  const [loading, setLoading]         = useState(true);
  const [error, setError]             = useState<string | null>(null);
  const [bookingOpen, setBookingOpen] = useState(false);
  const [isCurrentlyBooked, setIsCurrentlyBooked] = useState(false);

  useEffect(() => {
    if (!id) return;
    api.get(`/api/vehicles/${id}/blocked-dates`).then(r => {
      const today = new Date();
      const blocked = Array.isArray(r.data) ? r.data : [];
      const onTrip = blocked.some((range: any) => {
        const start = new Date(range.start);
        const end   = new Date(range.end);
        return today >= start && today <= end;
      });
      setIsCurrentlyBooked(onTrip);
    }).catch(() => {});
  }, [id]);
  const [lightbox, setLightbox]       = useState<string | null>(null);
  const [shareOpen, setShareOpen]     = useState(false);
  const [copied, setCopied]           = useState(false);

  useEffect(() => {
    if (!id) return;
    Promise.all([
      api.get(`/api/vehicles/${id}`),
      api.get("/api/vehicles/pickup-locations").catch(() => ({ data: [] as any[] })),
    ]).then(([vRes, lRes]) => {
      setVehicle(vRes.data);
      const allLocs = Array.isArray(lRes.data) ? lRes.data : [];
      const vehicleLocIds = vRes.data.pickupLocationIds;
      setLocations(vehicleLocIds?.length
        ? allLocs.filter((l: PickupLocation) => vehicleLocIds.includes(l.id))
        : allLocs
      );
    }).catch((e) => { console.error("Vehicle load failed", e?.response?.status, e?.response?.data || e?.message); setError("Failed to load vehicle details."); })
      .finally(() => setLoading(false));
  }, [id]);

  const shareUrl  = `https://drivemcr.com/vehicles/${id}`;
  const shareText = vehicle
    ? `🚗 Check out this ${vehicle.year} ${vehicle.make} ${vehicle.model} available to rent at MCR Car Rental! Starting at $${vehicle.dailyRate}/day. Book now:`
    : "Check out this vehicle at MCR Car Rental!";

  const copyLink = () => {
    navigator.clipboard.writeText(shareUrl);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const shareToFacebook = () =>
    window.open(`https://www.facebook.com/sharer/sharer.php?u=${encodeURIComponent(shareUrl)}`, "_blank");

  const shareToWhatsApp = () =>
    window.open(`https://wa.me/?text=${encodeURIComponent(shareText + " " + shareUrl)}`, "_blank");

  const shareToTwitter = () =>
    window.open(`https://twitter.com/intent/tweet?text=${encodeURIComponent(shareText)}&url=${encodeURIComponent(shareUrl)}`, "_blank");

  const nativeShare = async () => {
    if (navigator.share) {
      await navigator.share({ title: shareText, url: shareUrl });
    } else {
      setShareOpen(true);
    }
  };

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress /></Box>;
  if (error || !vehicle) return <Alert severity="error">{error || "Vehicle not found."}</Alert>;

  const allPhotos       = [vehicle.imageUrl, ...(vehicle.photoUrls ?? [])].filter(Boolean) as string[];
  const activeFeatures  = vehicle.features
    ? FEATURE_GROUPS.flatMap(g =>
        g.keys.filter(([key]) => (vehicle.features as any)[key])
          .map(([, label]) => ({ label, group: g.label, color: g.color })))
    : [];

  return (
    <Box maxWidth={1000} mx="auto">
      {/* Header row */}
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Button startIcon={<ArrowBackIcon />} onClick={() => navigate("/")}
          sx={{ textTransform: "none" }}>
          Back to Vehicles
        </Button>
        <Stack direction="row" spacing={1}>
          <Button variant="outlined" startIcon={<ShareIcon />} onClick={nativeShare}
            sx={{ textTransform: "none", borderRadius: 2 }}>
            Share
          </Button>
          <Button variant="contained" size="large"
            onClick={() => {
              if (!accessToken) { navigate("/login"); return; }
              setBookingOpen(true);
            }}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, px: 3 }}>
            Book Now — ${vehicle.dailyRate}/day
          </Button>
        </Stack>
      </Stack>

      {/* Hero image */}
      <Box sx={{ borderRadius: 3, overflow: "hidden", mb: 3, position: "relative",
        boxShadow: "0 8px 32px rgba(0,0,0,0.12)" }}>
        <img
          src={vehicle.imageUrl || CAR_FALLBACK}
          alt={`${vehicle.year} ${vehicle.make} ${vehicle.model}`}
          style={{ width: "100%", height: 420, objectFit: "cover", display: "block" }}
          onError={e => { (e.target as HTMLImageElement).src = CAR_FALLBACK; }}
        />
        {/* Status badge */}
        <Box sx={{ position: "absolute", top: 16, left: 16 }}>
          <Chip
            label={isCurrentlyBooked ? "🚗 On Trip" : vehicle.status === "AVAILABLE" ? "✅ Available" : vehicle.status}
            color={isCurrentlyBooked ? "warning" : vehicle.status === "AVAILABLE" ? "success" : "default"}
            sx={{ fontWeight: 700, fontSize: "0.85rem", px: 1 }}
          />
        </Box>
        {vehicle.rideshareEligible && (
          <Box sx={{ position: "absolute", top: 16, right: 16 }}>
            <Chip icon={<LocalTaxiIcon />} label="Rideshare OK"
              color="primary" sx={{ fontWeight: 700 }} />
          </Box>
        )}
      </Box>

      {/* Title + price */}
      <Stack direction={{ xs: "column", sm: "row" }} justifyContent="space-between"
        alignItems={{ xs: "flex-start", sm: "center" }} mb={3} gap={2}>
        <Box>
          <Typography variant="h4" fontWeight={800}>
            {vehicle.year} {vehicle.make} {vehicle.model}
          </Typography>
          <Stack direction="row" alignItems="center" spacing={1} mt={0.5}>
            <LocationOnIcon sx={{ fontSize: 16, color: "text.secondary" }} />
            <Typography variant="body2" color="text.secondary">{vehicle.location}</Typography>
            {vehicle.averageRating && (
              <>
                <Typography color="text.secondary">·</Typography>
                <Rating value={vehicle.averageRating} precision={0.5} readOnly size="small" />
                <Typography variant="body2" color="text.secondary">
                  {vehicle.averageRating.toFixed(1)}
                </Typography>
              </>
            )}
          </Stack>
        </Box>
        <Box textAlign={{ xs: "left", sm: "right" }}>
          <Typography variant="h4" fontWeight={800} color="primary.main">
            ${vehicle.dailyRate}
            <Typography component="span" variant="body1" color="text.secondary">/day</Typography>
          </Typography>
          <Stack direction="row" spacing={1} justifyContent={{ xs: "flex-start", sm: "flex-end" }}>
            {vehicle.weeklyRate && (
              <Typography variant="body2" color="success.main" fontWeight={600}>
                ${vehicle.weeklyRate}/wk
              </Typography>
            )}
            {vehicle.monthlyRate && (
              <Typography variant="body2" color="info.main" fontWeight={600}>
                ${vehicle.monthlyRate}/mo
              </Typography>
            )}
          </Stack>
        </Box>
      </Stack>

      <Grid container spacing={3}>
        {/* Left column */}
        <Grid item xs={12} md={8}>

          {/* Quick specs */}
          <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
            <Typography variant="subtitle1" fontWeight={700} mb={2}>Vehicle Details</Typography>
            <Grid container spacing={2}>
              {[
                { icon: <DirectionsCarIcon />,   label: "Transmission", value: vehicle.transmission || "—" },
                { icon: <LocalGasStationIcon />, label: "Fuel Type",    value: vehicle.fuelType || "—" },
                { icon: <SpeedIcon />,           label: "Mileage",      value: vehicle.mileageType === "UNLIMITED" ? "Unlimited" : `${vehicle.milesPerDay} mi/day` },
                { icon: <PeopleIcon />,          label: "Seats",        value: `${vehicle.seats || "—"} passengers` },
                { icon: <DirectionsCarIcon />,   label: "Min Age",      value: `${vehicle.minAge || 21}+` },
                { icon: <LocalGasStationIcon />, label: "MPG",          value: vehicle.mpg ? `${vehicle.mpg} mpg` : "—" },
              ].map(s => (
                <Grid item xs={6} sm={4} key={s.label}>
                  <Stack direction="row" alignItems="center" spacing={1}>
                    <Box sx={{ color: "primary.main", display: "flex" }}>
                      {React.cloneElement(s.icon, { sx: { fontSize: 18 } })}
                    </Box>
                    <Box>
                      <Typography variant="caption" color="text.secondary">{s.label}</Typography>
                      <Typography variant="body2" fontWeight={600}>{s.value}</Typography>
                    </Box>
                  </Stack>
                </Grid>
              ))}
            </Grid>
          </Paper>

          {/* Description */}
          {vehicle.description && (
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="subtitle1" fontWeight={700} mb={1}>About this vehicle</Typography>
              <Typography variant="body2" color="text.secondary" lineHeight={1.8}>
                {vehicle.description}
              </Typography>
            </Paper>
          )}

          {/* Features */}
          {activeFeatures.length > 0 && (
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="subtitle1" fontWeight={700} mb={2}>Features</Typography>
              <Stack direction="row" flexWrap="wrap" gap={1}>
                {activeFeatures.map(f => (
                  <Chip key={f.label} label={f.label} color={f.color} size="small"
                    icon={<CheckCircleIcon />} variant="outlined"
                    sx={{ fontSize: "0.75rem" }} />
                ))}
                {vehicle.features?.customFeatures?.map(f => (
                  <Chip key={f} label={f} size="small" variant="outlined"
                    sx={{ fontSize: "0.75rem" }} />
                ))}
              </Stack>
            </Paper>
          )}

          {/* Rules */}
          <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
            <Typography variant="subtitle1" fontWeight={700} mb={2}>Rules & Policies</Typography>
            <Stack direction="row" flexWrap="wrap" gap={1}>
              {vehicle.noSmoking   && <Chip label="🚭 No Smoking"  size="small" color="error"   variant="outlined" />}
              {vehicle.petFriendly && <Chip label="🐾 Pet Friendly" size="small" color="success" variant="outlined" />}
              {!vehicle.petFriendly && <Chip label="🐾 No Pets"    size="small" color="default" variant="outlined" />}
              {vehicle.noOffRoading && <Chip label="⛰️ No Off-Roading" size="small" color="warning" variant="outlined" />}
              {vehicle.rideshareEligible && <Chip label="🚕 Rideshare OK" size="small" color="primary" variant="outlined" />}
              {vehicle.customRules?.map(r => (
                <Chip key={r} label={r} size="small" variant="outlined" />
              ))}
            </Stack>
          </Paper>

          {/* Photo gallery */}
          {allPhotos.length > 1 && (
            <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
              <Typography variant="subtitle1" fontWeight={700} mb={2}>Photos</Typography>
              <ImageList cols={3} gap={8} sx={{ borderRadius: 2, overflow: "hidden" }}>
                {allPhotos.map((url, i) => (
                  <ImageListItem key={i} sx={{ cursor: "pointer", borderRadius: 1, overflow: "hidden" }}
                    onClick={() => setLightbox(url)}>
                    <img src={url} alt={`Photo ${i + 1}`}
                      style={{ height: 140, objectFit: "cover", borderRadius: 8 }} />
                  </ImageListItem>
                ))}
              </ImageList>
            </Paper>
          )}
        </Grid>

        {/* Right column — sticky booking card */}
        <Grid item xs={12} md={4}>
          <Box sx={{ position: { md: "sticky" }, top: 24 }}>
            <Paper sx={{ p: 3, borderRadius: 3, mb: 2,
              border: "2px solid", borderColor: "primary.main" }}>
              <Typography variant="h5" fontWeight={800} color="primary.main" mb={0.5}>
                ${vehicle.dailyRate}<Typography component="span" variant="body2" color="text.secondary">/day</Typography>
              </Typography>
              {vehicle.weeklyRate && (
                <Typography variant="body2" color="success.main" fontWeight={600} mb={0.5}>
                  ${vehicle.weeklyRate}/week
                </Typography>
              )}
              {vehicle.monthlyRate && (
                <Typography variant="body2" color="info.main" fontWeight={600} mb={1}>
                  ${vehicle.monthlyRate}/month
                </Typography>
              )}
              <Divider sx={{ my: 2 }} />
              <Stack spacing={1} mb={2}>
                <Stack direction="row" justifyContent="space-between">
                  <Typography variant="body2" color="text.secondary">Mileage</Typography>
                  <Typography variant="body2" fontWeight={600}>
                    {vehicle.mileageType === "UNLIMITED" ? "Unlimited" : `${vehicle.milesPerDay} mi/day`}
                  </Typography>
                </Stack>
                <Stack direction="row" justifyContent="space-between">
                  <Typography variant="body2" color="text.secondary">Min Driver Age</Typography>
                  <Typography variant="body2" fontWeight={600}>{vehicle.minAge || 21}+</Typography>
                </Stack>
                <Stack direction="row" justifyContent="space-between">
                  <Typography variant="body2" color="text.secondary">Location</Typography>
                  <Typography variant="body2" fontWeight={600}>{vehicle.location}</Typography>
                </Stack>
              </Stack>
              <Button fullWidth variant="contained" size="large" onClick={() => {
                if (!accessToken) { navigate("/login"); return; }
                setBookingOpen(true);
              }} sx={{ borderRadius: 2, fontWeight: 700, textTransform: "none", py: 1.5, fontSize: "1rem" }}>
                Book Now
              </Button>
              {!accessToken && (
                <Typography variant="caption" color="text.secondary" display="block"
                  textAlign="center" mt={1}>
                  Sign in required to book
                </Typography>
              )}
            </Paper>

            {/* Share card */}
            <Paper sx={{ p: 2.5, borderRadius: 3 }}>
              <Typography variant="subtitle2" fontWeight={700} mb={1.5}>
                Share this vehicle
              </Typography>
              <Stack spacing={1}>
                <Button fullWidth variant="outlined" startIcon={<ContentCopyIcon />}
                  onClick={copyLink} size="small"
                  sx={{ textTransform: "none", justifyContent: "flex-start" }}>
                  {copied ? "✓ Link Copied!" : "Copy Link"}
                </Button>
                <Button fullWidth variant="outlined" startIcon={<WhatsAppIcon />}
                  onClick={shareToWhatsApp} size="small"
                  sx={{ textTransform: "none", justifyContent: "flex-start",
                    borderColor: "#25D366", color: "#25D366",
                    "&:hover": { backgroundColor: "#f0fff4", borderColor: "#25D366" } }}>
                  Share on WhatsApp
                </Button>
                <Button fullWidth variant="outlined" startIcon={<FacebookIcon />}
                  onClick={shareToFacebook} size="small"
                  sx={{ textTransform: "none", justifyContent: "flex-start",
                    borderColor: "#1877F2", color: "#1877F2",
                    "&:hover": { backgroundColor: "#f0f4ff", borderColor: "#1877F2" } }}>
                  Share on Facebook
                </Button>
                <Button fullWidth variant="outlined"
                  onClick={shareToTwitter} size="small"
                  sx={{ textTransform: "none", justifyContent: "flex-start",
                    borderColor: "#000", color: "#000",
                    "&:hover": { backgroundColor: "#f5f5f5" } }}>
                  𝕏 Share on X/Twitter
                </Button>
              </Stack>

              {/* Direct link display */}
              <Box sx={{ mt: 2, p: 1.5, backgroundColor: "grey.50", borderRadius: 1,
                border: "1px solid", borderColor: "divider" }}>
                <Typography variant="caption" color="text.secondary" display="block" mb={0.5}>
                  Direct link
                </Typography>
                <Typography variant="caption" sx={{
                  fontFamily: "monospace", fontSize: "0.7rem", wordBreak: "break-all",
                  color: "primary.main", cursor: "pointer" }}
                  onClick={copyLink}>
                  drivemcr.com/vehicles/{id}
                </Typography>
              </Box>
            </Paper>

            {/* How It Works */}
            <Paper sx={{ p: 2.5, borderRadius: 3 }}>
              <Typography variant="subtitle2" fontWeight={700} mb={2}>
                🗓️ How Booking Works
              </Typography>
              <Stack spacing={2}>
                {[
                  { step: "1", icon: "📅", title: "Pick Your Dates", desc: "Select your pickup and return dates. Same-day bookings are not available — please book at least 1 day in advance." },
                  { step: "2", icon: "🪪", title: "Upload Driver License", desc: "A valid driver's license is required. Upload a clear photo — we'll review and approve within 1 hour." },
                  { step: "3", icon: "🔒", title: "Pay Deposit", desc: "A refundable security deposit is collected at booking. It will be returned after the trip if the vehicle is returned in good condition." },
                  { step: "4", icon: "✅", title: "Get Confirmed", desc: "Once approved, you'll receive a confirmation email and a rental agreement to sign digitally." },
                  { step: "5", icon: "🚗", title: "Pick Up & Drive", desc: "Meet us at the pickup location at your scheduled time. Show your confirmation and you're good to go!" },
                ].map(({ step, icon, title, desc }) => (
                  <Stack key={step} direction="row" spacing={1.5} alignItems="flex-start">
                    <Box sx={{
                      minWidth: 32, height: 32, borderRadius: "50%",
                      backgroundColor: "primary.main", color: "white",
                      display: "flex", alignItems: "center", justifyContent: "center",
                      fontWeight: 700, fontSize: "0.85rem", flexShrink: 0
                    }}>
                      {step}
                    </Box>
                    <Box>
                      <Typography variant="body2" fontWeight={700}>
                        {icon} {title}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {desc}
                      </Typography>
                    </Box>
                  </Stack>
                ))}
              </Stack>
              <Box sx={{ mt: 2, p: 1.5, backgroundColor: "primary.50", borderRadius: 2,
                border: "1px solid", borderColor: "primary.100", bgcolor: "#e3f2fd" }}>
                <Typography variant="caption" color="primary.main" fontWeight={600}>
                  💬 Questions? Contact us at support@drivemcr.com or call before booking.
                </Typography>
              </Box>
            </Paper>

            {/* Pickup locations */}
            {locations.length > 0 && (
              <Paper sx={{ p: 2.5, borderRadius: 3, mt: 2 }}>
                <Typography variant="subtitle2" fontWeight={700} mb={1.5}>
                  📍 Pickup Locations
                </Typography>
                <Stack spacing={1}>
                  {locations.map(loc => (
                    <Box key={loc.id} sx={{ p: 1.5, backgroundColor: "grey.50",
                      borderRadius: 2, border: "1px solid", borderColor: "divider" }}>
                      <Typography variant="body2" fontWeight={600}>{loc.name}</Typography>
                      <Typography variant="caption" color="text.secondary">{loc.address}</Typography>
                      {loc.pickupFee > 0 && (
                        <Typography variant="caption" color="warning.main" display="block">
                          +${loc.pickupFee} pickup fee
                        </Typography>
                      )}
                      {loc.isDelivery && (
                        <Chip label="Delivery Available" size="small" color="success"
                          sx={{ mt: 0.5, fontSize: "0.65rem", height: 20 }} />
                      )}
                    </Box>
                  ))}
                </Stack>
              </Paper>
            )}
          </Box>
        </Grid>
      </Grid>

      {/* Booking Dialog */}
      <BookingDialog
        open={bookingOpen}
        onClose={() => setBookingOpen(false)}
        vehicleId={vehicle.id}
        vehicleName={`${vehicle.year} ${vehicle.make} ${vehicle.model}`}
        dailyRate={vehicle.dailyRate}
        weeklyRate={vehicle.weeklyRate}
        monthlyRate={vehicle.monthlyRate}
        mileageType={vehicle.mileageType}
        milesPerDay={vehicle.milesPerDay}
        extraMileRate={vehicle.extraMileRate}
        rideshareEligible={vehicle.rideshareEligible}
        onBooked={() => setBookingOpen(false)}
      />

      {/* Lightbox */}
      <Dialog open={!!lightbox} onClose={() => setLightbox(null)} maxWidth="lg">
        <DialogContent sx={{ p: 0, position: "relative", backgroundColor: "#000" }}>
          <IconButton onClick={() => setLightbox(null)}
            sx={{ position: "absolute", top: 8, right: 8, color: "white", zIndex: 1 }}>
            <CloseIcon />
          </IconButton>
          {lightbox && <img src={lightbox} alt="Vehicle" style={{ maxWidth: "90vw", maxHeight: "85vh" }} />}
        </DialogContent>
      </Dialog>

      {/* Snackbar for copy confirmation */}
      <Snackbar open={copied} autoHideDuration={2000} onClose={() => setCopied(false)}
        message="✓ Link copied to clipboard!" anchorOrigin={{ vertical: "bottom", horizontal: "center" }} />
    </Box>
  );
};

export default VehicleDetailPage;
