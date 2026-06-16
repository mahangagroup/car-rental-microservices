import React, { useEffect, useState, useMemo } from "react";
import api from "../api/client";
import BookingDialog from "../components/BookingDialog";
import VehicleReviews from "../components/VehicleReviews";
import TuroBanner from "../components/TuroBanner";
import {
  Grid, Card, CardContent, CardMedia, Typography, CardActions,
  Button, Rating, Stack, Box, Chip, Skeleton, Dialog,
  DialogTitle, DialogContent, IconButton, Divider
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import LocationOnIcon    from "@mui/icons-material/LocationOn";
import StarIcon          from "@mui/icons-material/Star";
import SpeedIcon         from "@mui/icons-material/Speed";
import LocalTaxiIcon     from "@mui/icons-material/LocalTaxi";
import CloseIcon         from "@mui/icons-material/Close";
import CheckCircleOutlineIcon from "@mui/icons-material/CheckCircleOutline";
import VerifiedIcon           from "@mui/icons-material/Verified";
import { useAuth }       from "../auth/AuthContext";
import { useNavigate }   from "react-router-dom";
import dayjs             from "dayjs";
import SearchIcon        from "@mui/icons-material/Search";

type Vehicle = {
  id: string; make: string; model: string; year: number; status: string;
  dailyRate: number; weeklyRate?: number; monthlyRate?: number;
  location: string; averageRating?: number | null; imageUrl?: string;
  mileageType?: string; milesPerDay?: number; extraMileRate?: number;
  rideshareEligible?: boolean;
};

type BlockedRange = { startDate: string; endDate: string; reason: string; };

const CAR_FALLBACK = "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

const VehiclesPage: React.FC = () => {
  const [vehicles, setVehicles]                 = useState<Vehicle[]>([]);
  const [activeVehicleIds, setActiveVehicleIds] = useState<string[]>([]);
  const [blockedDates, setBlockedDates]         = useState<Record<string, BlockedRange[]>>({});
  const [loading, setLoading]                   = useState(true);
  const [selectedVehicle, setSelectedVehicle]   = useState<Vehicle | null>(null);
  const [dialogOpen, setDialogOpen]             = useState(false);
  const [reviewVehicle, setReviewVehicle]       = useState<Vehicle | null>(null);
  const { accessToken } = useAuth();
  const navigate = useNavigate();
  const [activeFilter, setActiveFilter] = useState<string>("All");
  const [searchLocation, setSearchLocation] = useState("Prosper, TX (DFW Area)");
  const [searchFrom,     setSearchFrom]     = useState("");
  const [searchTo,       setSearchTo]       = useState("");

  const FILTERS = [
    { label: "All",          match: (_v: Vehicle) => true },
    { label: "SUVs",         match: (v: Vehicle) => /suv|yukon|xt4|explorer|tahoe|suburban|traverse|pilot|cx-5|equinox|escape|cherokee|4runner|highlander|pathfinder/i.test(v.make + " " + v.model) },
    { label: "Luxury",       match: (v: Vehicle) => /cadillac|bmw|mercedes|lexus|audi|infiniti|acura|lincoln|genesis|denali/i.test(v.make + " " + v.model) },
    { label: "Vans",         match: (v: Vehicle) => /odyssey|sienna|caravan|transit|pacifica|van/i.test(v.make + " " + v.model) },
    { label: "Rideshare OK", match: (v: Vehicle) => !!v.rideshareEligible },
    { label: "Full-Size",    match: (v: Vehicle) => /yukon|tahoe|suburban|expedition|sequoia|armada|navigator/i.test(v.make + " " + v.model) },
  ];

  const filteredVehicles = useMemo(() => {
    const f = FILTERS.find(f => f.label === activeFilter);
    return f ? vehicles.filter(f.match) : vehicles;
  }, [vehicles, activeFilter]);

  useEffect(() => {
    (async () => {
      try {
        const res  = await api.get("/api/vehicles");
        const list: Vehicle[] = Array.isArray(res.data)
          ? res.data : (res.data.content ?? res.data.vehicles ?? res.data.data ?? []);
        setVehicles(list);

        // Active trip IDs — public
        try {
          const r = await api.get("/api/bookings/active-vehicle-ids");
          setActiveVehicleIds(Array.isArray(r.data) ? r.data : []);
        } catch { /* ignore */ }

        // Blocked dates per vehicle — public
        const blockedMap: Record<string, BlockedRange[]> = {};
        await Promise.all(list.map(async (v) => {
          try {
            const r = await api.get(`/api/vehicles/${v.id}/blocked-dates`);
            if (Array.isArray(r.data) && r.data.length > 0) blockedMap[v.id] = r.data;
          } catch { /* ignore */ }
        }));
        setBlockedDates(blockedMap);
      } finally { setLoading(false); }
    })();
  }, []);

  const isOnTrip = (vehicleId: string) => activeVehicleIds.includes(vehicleId);

  // Only show blocked badge if blocked RIGHT NOW — but still allow future bookings
  const getCurrentBlock = (vehicleId: string): BlockedRange | null => {
    const ranges = blockedDates[vehicleId];
    if (!ranges) return null;
    const now = dayjs();
    return ranges.find(r =>
      dayjs(r.startDate).isBefore(now.add(1, "day")) && dayjs(r.endDate).isAfter(now)
    ) ?? null;
  };

  const getBlockedLabel = (reason: string) => {
    if (reason === "MAINTENANCE") return "In for Service";
    if (reason === "RESERVED")    return "Reserved";
    return "On Trip";  // TURO_TRIP or any other block shows same as On Trip
  };

  const getStatus = (v: Vehicle) => {
    const block = getCurrentBlock(v.id);
    if (isOnTrip(v.id))          return { label: "On Trip",                            color: "warning" as const };
    if (block) {
      const label = getBlockedLabel(block.reason);
      const color = label === "In for Service" ? "default" as const : "warning" as const;
      return { label, color };
    }
    if (v.status === "AVAILABLE") return { label: "Available",                          color: "success" as const };
    return { label: v.status, color: "default" as const };
  };

  return (
    <>
      {!accessToken && <>
      {/* ── Hero ── */}
      <Box sx={{
        position: "relative",
        height: { xs: 320, sm: 420, md: 520 },
        backgroundImage: `linear-gradient(135deg, rgba(10,30,80,0.82) 0%, rgba(10,30,80,0.55) 60%, rgba(0,0,0,0.3) 100%),
          url(https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=1800&q=85)`,
        backgroundSize: "cover", backgroundPosition: "center 40%",
        display: "flex", flexDirection: "column", alignItems: "flex-start", justifyContent: "center",
        px: { xs: 3, md: 8 }, width: "100vw", left: "50%", right: "50%", ml: "-50vw", mr: "-50vw", mt: -4,
      }}>
        {/* Location pill */}
        <Box sx={{ display: "inline-flex", alignItems: "center", gap: 0.75,
          backgroundColor: "rgba(255,255,255,0.15)", backdropFilter: "blur(8px)",
          borderRadius: 10, px: 1.5, py: 0.5, mb: 2,
          border: "1px solid rgba(255,255,255,0.25)" }}>
          <Box sx={{ width: 8, height: 8, borderRadius: "50%", backgroundColor: "#4caf50" }} />
          <Typography variant="caption" color="white" fontWeight={600} letterSpacing={0.5}>
            Prosper, TX — Serving all DFW
          </Typography>
        </Box>

        <Typography variant="h2" fontWeight={800} color="white"
          sx={{ fontSize: { xs: "2rem", sm: "2.75rem", md: "3.5rem" },
                lineHeight: 1.15, mb: 1.5, maxWidth: 600 }}>
          Rent Premium Cars.<br/>
          <Box component="span" sx={{ color: "#64b5f6" }}>No Platform Fees.</Box>
        </Typography>

        <Typography variant="h6" color="rgba(255,255,255,0.85)" fontWeight={400}
          sx={{ mb: 3, maxWidth: 480, fontSize: { xs: "1rem", md: "1.1rem" } }}>
          Luxury SUVs, vans &amp; rideshare-ready vehicles from&nbsp;
          <Box component="span" sx={{ color: "#fff", fontWeight: 700 }}>$52/day.</Box>
        </Typography>

        {/* ── Search Bar ── */}
        <Box sx={{
          display: "flex", flexDirection: { xs: "column", md: "row" },
          backgroundColor: "white", borderRadius: 3,
          boxShadow: "0 8px 32px rgba(0,0,0,0.25)",
          overflow: "hidden", maxWidth: 860, width: "100%",
        }}>
          <Box sx={{ flex: 1.3, px: 2.5, py: 1.5, borderRight: { md: "1px solid #e0e0e0" }, borderBottom: { xs: "1px solid #e0e0e0", md: "none" } }}>
            <Typography sx={{ fontSize: "0.65rem", fontWeight: 700, color: "#666", letterSpacing: 0.8, textTransform: "uppercase", mb: 0.5 }}>Where</Typography>
            <select value={searchLocation} onChange={e => setSearchLocation(e.target.value)}
              style={{ width: "100%", border: "none", outline: "none", fontSize: "0.95rem", fontWeight: 600, color: "#1a1a2e", background: "transparent", cursor: "pointer" }}>
              <option>Prosper, TX (DFW Area)</option>
              <option>DFW Airport</option>
              <option>Dallas Love Field (DAL)</option>
              <option>Downtown Dallas</option>
              <option>Frisco, TX</option>
              <option>McKinney, TX</option>
              <option>Plano, TX</option>
              <option>Allen, TX</option>
              <option>The Colony, TX</option>
            </select>
          </Box>
          <Box sx={{ flex: 1, px: 2.5, py: 1.5, borderRight: { md: "1px solid #e0e0e0" }, borderBottom: { xs: "1px solid #e0e0e0", md: "none" } }}>
            <Typography sx={{ fontSize: "0.65rem", fontWeight: 700, color: "#666", letterSpacing: 0.8, textTransform: "uppercase", mb: 0.5 }}>From</Typography>
            <input type="date" value={searchFrom} onChange={e => setSearchFrom(e.target.value)}
              min={dayjs().format("YYYY-MM-DD")}
              style={{ width: "100%", border: "none", outline: "none", fontSize: "0.95rem", fontWeight: 600, color: searchFrom ? "#1a1a2e" : "#aaa", background: "transparent", cursor: "pointer" }}/>
          </Box>
          <Box sx={{ flex: 1, px: 2.5, py: 1.5, borderRight: { md: "1px solid #e0e0e0" }, borderBottom: { xs: "1px solid #e0e0e0", md: "none" } }}>
            <Typography sx={{ fontSize: "0.65rem", fontWeight: 700, color: "#666", letterSpacing: 0.8, textTransform: "uppercase", mb: 0.5 }}>Until</Typography>
            <input type="date" value={searchTo} onChange={e => setSearchTo(e.target.value)}
              min={searchFrom || dayjs().format("YYYY-MM-DD")}
              style={{ width: "100%", border: "none", outline: "none", fontSize: "0.95rem", fontWeight: 600, color: searchTo ? "#1a1a2e" : "#aaa", background: "transparent", cursor: "pointer" }}/>
          </Box>
          <Box sx={{ display: "flex", alignItems: "center", p: 1 }}>
            <Button variant="contained" size="large" startIcon={<SearchIcon/>}
              onClick={() => {
                const params = new URLSearchParams();
                if (searchLocation) params.set("location", searchLocation);
                if (searchFrom) params.set("from", searchFrom);
                if (searchTo) params.set("to", searchTo);
                navigate(`/vehicles?${params.toString()}`);
                setTimeout(() => document.getElementById("fleet-section")?.scrollIntoView({ behavior: "smooth" }), 300);
              }}
              sx={{ borderRadius: 2, fontWeight: 700, textTransform: "none",
                px: { xs: 4, md: 2.5 }, py: 1.5, minWidth: { xs: "100%", md: "auto" },
                backgroundColor: "#1976d2", "&:hover": { backgroundColor: "#1565C0" } }}>
              Search
            </Button>
          </Box>
        </Box>

        <Stack direction="row" spacing={2} mt={1.5}>
          <Button variant="text" size="small"
            onClick={() => document.getElementById("fleet-section")?.scrollIntoView({ behavior: "smooth" })}
            sx={{ color: "rgba(255,255,255,0.8)", textTransform: "none", fontWeight: 600, fontSize: "0.85rem" }}>
            Browse Fleet ↓
          </Button>
          {!accessToken && (
            <Button variant="text" size="small" onClick={() => navigate("/register")}
              sx={{ color: "rgba(255,255,255,0.8)", textTransform: "none", fontWeight: 600, fontSize: "0.85rem" }}>
              Create Account →
            </Button>
          )}
        </Stack>
      </Box>

      {/* ── Trust badges ── */}
      <Box sx={{
        width: "100vw", position: "relative", left: "50%", right: "50%", ml: "-50vw", mr: "-50vw", px: { xs: 2, md: 6 }, py: 2,
        backgroundColor: "#0d2b6b",
        display: "flex", flexWrap: "wrap", gap: { xs: 1.5, md: 3 },
        justifyContent: "center", alignItems: "center",
      }}>
        {[
          "No hidden fees",
          "Rideshare eligible",
          "Serving DFW",
          "Instant booking",
          "Refundable deposit",
          "Daily · Weekly · Monthly",
        ].map(badge => (
          <Stack key={badge} direction="row" alignItems="center" spacing={0.75}>
            <CheckCircleOutlineIcon sx={{ fontSize: 15, color: "#4caf50" }} />
            <Typography variant="caption" color="rgba(255,255,255,0.9)"
              fontWeight={500} sx={{ whiteSpace: "nowrap" }}>
              {badge}
            </Typography>
          </Stack>
        ))}
      </Box>
      </>}

      {accessToken && (
        <Box sx={{
          background: "linear-gradient(135deg, #0d2b6b 0%, #1565C0 60%, #1976d2 100%)",
          px: { xs: 2, md: 6 }, py: { xs: 2.5, md: 3 }, mb: 2,
          width: "100vw", position: "relative", left: "50%", ml: "-50vw",
        }}>
          <Stack direction={{ xs: "column", sm: "row" }} justifyContent="space-between" alignItems={{ xs: "flex-start", sm: "center" }} spacing={2}>
            <Box>
              <Typography variant="h5" fontWeight={800} color="white" mb={0.5}>
                🚗 Ready to hit the road?
              </Typography>
              <Typography variant="body2" color="rgba(255,255,255,0.8)">
                Premium vehicles in Prosper, TX · Serving all DFW · No platform fees
              </Typography>
            </Box>
            <Stack direction="row" spacing={2} flexWrap="wrap">
              {[
                { icon: "✅", label: "Instant booking" },
                { icon: "💰", label: "No hidden fees" },
                { icon: "🔄", label: "Free cancellation" },
              ].map(b => (
                <Stack key={b.label} direction="row" alignItems="center" spacing={0.5}>
                  <Typography fontSize={14}>{b.icon}</Typography>
                  <Typography variant="caption" color="rgba(255,255,255,0.9)" fontWeight={600}>{b.label}</Typography>
                </Stack>
              ))}
            </Stack>
          </Stack>
        </Box>
      )}

      <Box mt={accessToken ? 1 : 4} mb={2} id="fleet-section" sx={{ width: "100vw", position: "relative", left: "50%", ml: "-50vw", px: { xs: 2, sm: 4, md: 8, lg: 12 } }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1.5}>
          <Typography variant="h5" fontWeight={600}>Our Fleet</Typography>
          <Typography variant="caption" color="text.secondary">
            {filteredVehicles.length} vehicle{filteredVehicles.length !== 1 ? "s" : ""}
          </Typography>
        </Stack>
        <Box sx={{ width: 48, height: 3, backgroundColor: "primary.main", mb: 2, borderRadius: 2 }} />
        {/* Filter chips */}
        <Stack direction="row" spacing={1} flexWrap="wrap" sx={{ gap: 1 }}>
          {FILTERS.filter(f => f.label === "All" || vehicles.some(f.match)).map(f => (
            <Chip
              key={f.label}
              label={f.label}
              onClick={() => setActiveFilter(f.label)}
              color={activeFilter === f.label ? "primary" : "default"}
              variant={activeFilter === f.label ? "filled" : "outlined"}
              icon={f.label === "Rideshare OK" ? <LocalTaxiIcon sx={{ fontSize: "14px !important" }} /> : undefined}
              sx={{
                fontWeight: activeFilter === f.label ? 700 : 500,
                fontSize: "0.8rem",
                cursor: "pointer",
                borderRadius: 2,
                "&:hover": { backgroundColor: activeFilter === f.label ? "primary.dark" : "grey.100" }
              }}
            />
          ))}
        </Stack>
      </Box>

      <Grid container spacing={3}>
        {loading
          ? Array.from({ length: 6 }).map((_, i) => (
              <Grid size={{ xs: 12, sm: 6, md: 4 }} key={i}>
                <Skeleton variant="rectangular" height={200} sx={{ borderRadius: 2 }} />
                <Skeleton height={40} sx={{ mt: 1 }} /><Skeleton width="60%" />
              </Grid>
            ))
          : filteredVehicles.map(v => {
              const statusInfo = getStatus(v);
              const onTrip     = isOnTrip(v.id);
              const block      = getCurrentBlock(v.id);
              // Always allow booking — blocked/on-trip dates will be grayed in calendar
              const canBook    = v.status === "AVAILABLE" || onTrip || !!block;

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
                        image={v.imageUrl || CAR_FALLBACK} alt={`${v.make} ${v.model}`}
                        sx={{ objectFit: "cover" }}
                      />
                      {onTrip && (
                        <Box sx={{ position: "absolute", top: 8, left: 8,
                          backgroundColor: "rgba(0,0,0,0.65)", borderRadius: 2, px: 1.5, py: 0.5 }}>
                          <Typography variant="caption" color="warning.light" fontWeight={700}>
                            🚗 Currently On Trip
                          </Typography>
                        </Box>
                      )}
                      {block && !onTrip && (
                        <Box sx={{
                          position: "absolute", top: 8, left: 8,
                          backgroundColor: "rgba(0,0,0,0.65)", borderRadius: 2, px: 1.5, py: 0.5,
                        }}>
                          <Typography variant="caption" color="rgba(255,255,255,0.9)" fontWeight={700}>
                            {getBlockedLabel(block.reason)}
                          </Typography>
                        </Box>
                      )}
                      {v.rideshareEligible && (
                        <Box sx={{ position: "absolute", top: 8, right: 8,
                          backgroundColor: "primary.main", borderRadius: 2, px: 1, py: 0.25 }}>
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
                      </Stack>
                      {(onTrip || block) && (
                        <Typography variant="caption" color="text.secondary" display="block" mt={0.5}>
                          Available for future dates — select dates to see availability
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
                            navigate(`/book/${v.id}`);
                          }}
                          sx={{ borderRadius: 2, fontWeight: 600, textTransform: "none", py: 1 }}>
                          {v.status !== "AVAILABLE" && !onTrip && !block ? "Unavailable" : "Book Now"}
                        </Button>
                        <Button variant="text" size="small" onClick={() => navigate(`/vehicles/${v.id}`)}
                          sx={{ textTransform: "none" }}>View Details</Button>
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

      {selectedVehicle && (
        <BookingDialog
          open={dialogOpen} onClose={() => setDialogOpen(false)}
          vehicleId={selectedVehicle.id}
          vehicleName={`${selectedVehicle.make} ${selectedVehicle.model}`}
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
            <VehicleReviews vehicleId={reviewVehicle.id}
              vehicleName={`${reviewVehicle.make} ${reviewVehicle.model}`} />
          )}
        </DialogContent>
      </Dialog>

      {/* Turo option */}
      <Box sx={{ mt: 4, p: 2.5, borderRadius: 3, backgroundColor: "#0f2d5e",
        display: "flex", alignItems: "center", justifyContent: "space-between",
        flexWrap: "wrap", gap: 2 }}>
        <Stack direction="row" alignItems="center" spacing={2}>
          <Box sx={{ width: 40, height: 40, borderRadius: "50%", backgroundColor: "#1a3f7a",
            display: "flex", alignItems: "center", justifyContent: "center" }}>
            <Typography fontWeight={900} color="white" fontSize={18}>T</Typography>
          </Box>
          <Box>
            <Stack direction="row" alignItems="center" spacing={0.75} mb={0.25}>
              <Typography variant="body2" color="white" fontWeight={700}>
                Also available on Turo
              </Typography>
              <Box sx={{ display: "flex", alignItems: "center", gap: 0.4,
                backgroundColor: "rgba(255,255,255,0.15)", borderRadius: 10,
                px: 0.75, py: 0.25 }}>
                <VerifiedIcon sx={{ fontSize: 12, color: "#4caf50" }} />
                <Typography variant="caption" color="#4caf50" fontWeight={700} fontSize={10}>
                  Verified Host
                </Typography>
              </Box>
            </Stack>
            <Typography variant="caption" color="rgba(255,255,255,0.65)">
              Prefer Turo? Find our vehicles on the platform
            </Typography>
          </Box>
        </Stack>
        <Button variant="contained" size="small"
          href="https://turo.com/us/en/host/31865739"
          target="_blank"
          sx={{ textTransform: "none", fontWeight: 700, backgroundColor: "#00a0e3",
            "&:hover": { backgroundColor: "#0088c2" }, borderRadius: 2 }}>
          Book on Turo ↗
        </Button>
      </Box>
    </>
  );
};

export default VehiclesPage;
