import React, { useEffect, useState, useMemo } from "react";
import api from "../api/client";
import BookingDialog from "../components/BookingDialog";
import VehicleReviews from "../components/VehicleReviews";
import {
  Grid, Card, CardContent, CardMedia, Typography, CardActions,
  Button, Rating, Stack, Box, Chip, Skeleton, Dialog,
  DialogTitle, DialogContent, IconButton, Divider, Slider, Switch,
  FormControlLabel, Select, MenuItem, TextField, InputAdornment, Drawer
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import LocationOnIcon    from "@mui/icons-material/LocationOn";
import StarIcon          from "@mui/icons-material/Star";
import SpeedIcon         from "@mui/icons-material/Speed";
import LocalTaxiIcon     from "@mui/icons-material/LocalTaxi";
import CloseIcon         from "@mui/icons-material/Close";
import CheckCircleOutlineIcon from "@mui/icons-material/CheckCircleOutline";
import VerifiedIcon           from "@mui/icons-material/Verified";
import FavoriteBorderIcon     from "@mui/icons-material/FavoriteBorder";
import FavoriteIcon           from "@mui/icons-material/Favorite";
import FilterListIcon         from "@mui/icons-material/FilterList";
import { useAuth }       from "../auth/AuthContext";
import { useNavigate, useSearchParams } from "react-router-dom";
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
const PAGE_SIZE = 12;

const nameOf = (v: Vehicle) => v.make + " " + v.model;
const weeklyOf = (v: Vehicle) => v.weeklyRate ? Number(v.weeklyRate) : Number(v.dailyRate) * 7;

// Quick category chips
const FILTERS = [
  { label: "All",       match: (_v: Vehicle) => true },
  { label: "SUVs",      match: (v: Vehicle) => /suv|yukon|xt4|explorer|tahoe|suburban|traverse|pilot|cx-5|equinox|escape|cherokee|4runner|highlander|pathfinder/i.test(nameOf(v)) },
  { label: "Luxury",    match: (v: Vehicle) => /cadillac|bmw|mercedes|lexus|audi|infiniti|acura|lincoln|genesis|denali/i.test(nameOf(v)) },
  { label: "Vans",      match: (v: Vehicle) => /odyssey|sienna|caravan|transit|pacifica|van/i.test(nameOf(v)) },
  { label: "Full-Size", match: (v: Vehicle) => /yukon|tahoe|suburban|expedition|sequoia|armada|navigator/i.test(nameOf(v)) },
];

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
  const [searchParams] = useSearchParams();

  // Dates chosen in the hero search (kept in the URL so searches are shareable)
  const appliedFrom = searchParams.get("from") || "";
  const appliedTo   = searchParams.get("to") || "";
  const datesActive = !!appliedFrom && !!appliedTo;

  const [searchLocation, setSearchLocation] = useState(searchParams.get("location") || "Prosper, TX (DFW Area)");
  const [searchFrom,     setSearchFrom]     = useState(appliedFrom || dayjs().add(1, "day").format("YYYY-MM-DD"));
  const [searchTo,       setSearchTo]       = useState(appliedTo || dayjs().add(4, "day").format("YYYY-MM-DD"));

  // Fleet filters
  const [activeFilter, setActiveFilter]   = useState<string>("All");
  const [rideshareOnly, setRideshareOnly] = useState(false);
  const [onlyAvailable, setOnlyAvailable] = useState(true);
  const [priceRange, setPriceRange]       = useState<[number, number] | null>(null);
  const [minYear, setMinYear]             = useState(0);
  const [sortBy, setSortBy]               = useState("recommended");
  const [query, setQuery]                 = useState("");
  const [visible, setVisible]             = useState(PAGE_SIZE);
  const [filtersOpen, setFiltersOpen]     = useState(false);
  const [favs, setFavs] = useState<string[]>(() => {
    try { return JSON.parse(localStorage.getItem("mcr_favs") || "[]"); } catch { return []; }
  });

  const toggleFav = (id: string) => {
    setFavs(prev => {
      const next = prev.includes(id) ? prev.filter(x => x !== id) : [...prev, id];
      try { localStorage.setItem("mcr_favs", JSON.stringify(next)); } catch { /* ignore */ }
      return next;
    });
  };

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

  // Weekly price slider bounds come from the real fleet
  const priceBounds = useMemo<[number, number]>(() => {
    if (vehicles.length === 0) return [0, 1000];
    const prices = vehicles.map(weeklyOf);
    return [Math.floor(Math.min(...prices) / 25) * 25, Math.ceil(Math.max(...prices) / 25) * 25];
  }, [vehicles]);

  const filteredVehicles = useMemo(() => {
    const typeF = FILTERS.find(f => f.label === activeFilter);
    const q = query.trim().toLowerCase();
    const start = datesActive ? dayjs(appliedFrom).startOf("day") : null;
    const end   = datesActive ? dayjs(appliedTo).endOf("day") : null;

    const list = vehicles.filter(v => {
      if (typeF && !typeF.match(v)) return false;
      if (rideshareOnly && !v.rideshareEligible) return false;
      if (q && !`${v.make} ${v.model} ${v.year}`.toLowerCase().includes(q)) return false;
      if (minYear && v.year < minYear) return false;
      if (priceRange) {
        const w = weeklyOf(v);
        if (w < priceRange[0] || w > priceRange[1]) return false;
      }
      if (start && end && onlyAvailable) {
        const ranges = blockedDates[v.id] || [];
        const clash = ranges.some(r => dayjs(r.startDate).isBefore(end) && dayjs(r.endDate).isAfter(start));
        if (clash) return false;
      }
      return true;
    });

    const rating = (v: Vehicle) => v.averageRating ?? 0;
    const sorted = [...list];
    switch (sortBy) {
      case "price-asc":  sorted.sort((a, b) => weeklyOf(a) - weeklyOf(b)); break;
      case "price-desc": sorted.sort((a, b) => weeklyOf(b) - weeklyOf(a)); break;
      case "newest":     sorted.sort((a, b) => b.year - a.year); break;
      case "rating":     sorted.sort((a, b) => rating(b) - rating(a)); break;
      default: // recommended: not-on-trip first, then best rated, then cheapest
        sorted.sort((a, b) =>
          (activeVehicleIds.includes(a.id) ? 1 : 0) - (activeVehicleIds.includes(b.id) ? 1 : 0)
          || rating(b) - rating(a)
          || Number(a.dailyRate) - Number(b.dailyRate));
    }
    return sorted;
  }, [vehicles, activeFilter, rideshareOnly, query, minYear, priceRange, onlyAvailable,
      datesActive, appliedFrom, appliedTo, blockedDates, sortBy, activeVehicleIds]);

  // Back to page 1 whenever the filters change
  useEffect(() => { setVisible(PAGE_SIZE); },
    [activeFilter, rideshareOnly, query, minYear, priceRange, onlyAvailable, appliedFrom, appliedTo, sortBy]);

  const clearAll = () => {
    setActiveFilter("All"); setRideshareOnly(false); setPriceRange(null);
    setMinYear(0); setQuery(""); setOnlyAvailable(true);
    if (datesActive) navigate("/vehicles");
  };

  const activeTags: { key: string; label: string; onDelete: () => void }[] = [];
  if (activeFilter !== "All") activeTags.push({ key: "type", label: activeFilter, onDelete: () => setActiveFilter("All") });
  if (rideshareOnly) activeTags.push({ key: "ride", label: "Rideshare eligible", onDelete: () => setRideshareOnly(false) });
  if (priceRange) activeTags.push({ key: "price", label: `$${priceRange[0]} – $${priceRange[1]} /wk`, onDelete: () => setPriceRange(null) });
  if (minYear) activeTags.push({ key: "year", label: `${minYear} and newer`, onDelete: () => setMinYear(0) });
  if (datesActive) activeTags.push({
    key: "dates",
    label: `${dayjs(appliedFrom).format("MMM D")} – ${dayjs(appliedTo).format("MMM D")}`,
    onDelete: () => navigate("/vehicles"),
  });

  // Hero photo: the highest-priced car in the fleet that has a photo (a real MCR car, not stock)
  const heroImage = (() => {
    const withPhoto = vehicles.filter(v => v.imageUrl);
    if (withPhoto.length === 0) return CAR_FALLBACK.replace("w=800", "w=1800");
    return [...withPhoto].sort((a, b) => Number(b.dailyRate) - Number(a.dailyRate))[0].imageUrl as string;
  })();

  const sectionLabel = { fontSize: "0.72rem", fontWeight: 700, color: "text.secondary", letterSpacing: 0.8, textTransform: "uppercase" as const, mb: 1 };

  const filterPanel = (
    <Stack spacing={3} sx={{ p: 2.5 }}>
      <Stack direction="row" justifyContent="space-between" alignItems="center">
        <Typography variant="h6" fontWeight={700}>Filters</Typography>
        <Button size="small" onClick={clearAll} sx={{ textTransform: "none", fontWeight: 600 }}>Clear all</Button>
      </Stack>

      <Box>
        <Typography sx={sectionLabel}>Weekly price</Typography>
        <Slider
          value={priceRange ?? priceBounds}
          min={priceBounds[0]} max={priceBounds[1]} step={25}
          onChange={(_, val) => setPriceRange(val as [number, number])}
          valueLabelDisplay="auto"
          getAriaLabel={() => "Weekly price range"}
          sx={{ mx: 1, width: "calc(100% - 16px)" }}
        />
        <Stack direction="row" justifyContent="space-between">
          <Typography variant="body2" fontWeight={600}>${(priceRange ?? priceBounds)[0]}</Typography>
          <Typography variant="body2" fontWeight={600}>${(priceRange ?? priceBounds)[1]}</Typography>
        </Stack>
      </Box>

      <Box>
        <Typography sx={sectionLabel}>Good to know</Typography>
        <FormControlLabel
          control={<Switch checked={rideshareOnly} onChange={e => setRideshareOnly(e.target.checked)} />}
          label="Rideshare eligible" />
        {datesActive && (
          <FormControlLabel
            control={<Switch checked={onlyAvailable} onChange={e => setOnlyAvailable(e.target.checked)} />}
            label="Available for my dates" />
        )}
      </Box>

      <Box>
        <Typography sx={sectionLabel}>Year</Typography>
        <Select fullWidth size="small" value={minYear}
          onChange={e => setMinYear(Number(e.target.value))}
          inputProps={{ "aria-label": "Minimum year" }}>
          <MenuItem value={0}>Any year</MenuItem>
          <MenuItem value={2024}>2024 and newer</MenuItem>
          <MenuItem value={2022}>2022 and newer</MenuItem>
          <MenuItem value={2020}>2020 and newer</MenuItem>
        </Select>
      </Box>
    </Stack>
  );

  return (
    <>
      {!accessToken && <>
      {/* ── Hero ── */}
      <Box sx={{
        position: "relative",
        py: { xs: 4, md: 5 },
        backgroundImage: `linear-gradient(135deg, rgba(10,30,80,0.82) 0%, rgba(10,30,80,0.55) 60%, rgba(0,0,0,0.3) 100%),
          url(${heroImage})`,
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
          sx={{ fontSize: { xs: "1.9rem", sm: "2.3rem", md: "2.75rem" },
                lineHeight: 1.15, mb: 1.5, maxWidth: 600 }}>
          Rent a Car in DFW.<br/>
          <Box component="span" sx={{ color: "#64b5f6" }}>No Hidden Fees.</Box>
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
        <Button size="small" variant="text" onClick={() => navigate("/list-your-car?src=site-strip")}
          sx={{ color: "#FFC53D", textTransform: "none", fontWeight: 700, fontSize: "0.8rem", whiteSpace: "nowrap" }}>
          Own a car? See what it could earn →
        </Button>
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
                Cars in Prosper, TX · Serving all DFW · No hidden fees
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

      {/* ── Fleet: header, quick chips, filters, sort, grid ── */}
      <Box mt={accessToken ? 1 : 4} mb={2} id="fleet-section"
        sx={{ width: "100vw", position: "relative", left: "50%", ml: "-50vw", px: { xs: 2, sm: 4, md: 8, lg: 12 } }}>

        <Stack direction="row" justifyContent="space-between" alignItems="flex-end" mb={1.5}>
          <Typography variant="h5" fontWeight={700}>Our Fleet</Typography>
          <Typography variant="body2" color="text.secondary">
            {loading ? "Loading…" : `Showing ${Math.min(visible, filteredVehicles.length)} of ${filteredVehicles.length} vehicle${filteredVehicles.length !== 1 ? "s" : ""}`}
          </Typography>
        </Stack>
        <Box sx={{ width: 48, height: 3, backgroundColor: "primary.main", mb: 2, borderRadius: 2 }} />

        {/* Quick category chips */}
        <Stack direction="row" flexWrap="wrap" sx={{ gap: 1, mb: 2 }}>
          {FILTERS.filter(f => f.label === "All" || vehicles.some(f.match)).map(f => (
            <Chip
              key={f.label}
              label={f.label}
              onClick={() => setActiveFilter(f.label)}
              color={activeFilter === f.label ? "primary" : "default"}
              variant={activeFilter === f.label ? "filled" : "outlined"}
              sx={{ fontWeight: activeFilter === f.label ? 700 : 500, fontSize: "0.85rem", cursor: "pointer", borderRadius: 2, height: 36 }}
            />
          ))}
          <Chip
            label="Rideshare OK"
            icon={<LocalTaxiIcon sx={{ fontSize: "16px !important" }} />}
            onClick={() => setRideshareOnly(r => !r)}
            color={rideshareOnly ? "primary" : "default"}
            variant={rideshareOnly ? "filled" : "outlined"}
            sx={{ fontWeight: rideshareOnly ? 700 : 500, fontSize: "0.85rem", cursor: "pointer", borderRadius: 2, height: 36 }}
          />
        </Stack>

        <Stack direction={{ xs: "column", md: "row" }} spacing={3} alignItems="flex-start">
          {/* Desktop filter sidebar (hidden while the fleet is small) */}
          {vehicles.length > 6 && <Box sx={{
            display: { xs: "none", md: "block" }, width: 280, flexShrink: 0,
            backgroundColor: "background.paper", borderRadius: 3,
            boxShadow: "0 2px 12px rgba(0,0,0,0.08)", position: "sticky", top: 16,
          }}>
            {filterPanel}
          </Box>}

          <Box sx={{ flex: 1, minWidth: 0, width: "100%" }}>
            {/* Search + sort toolbar */}
            <Stack direction="row" spacing={1.5} alignItems="center" mb={1.5} flexWrap="wrap" sx={{ rowGap: 1.5 }}>
              <TextField
                size="small" placeholder="Search make or model" value={query}
                onChange={e => setQuery(e.target.value)}
                sx={{ flex: 1, minWidth: 200 }}
                inputProps={{ "aria-label": "Search make or model" }}
                InputProps={{ startAdornment: <InputAdornment position="start"><SearchIcon fontSize="small" /></InputAdornment> }}
              />
              <Button variant="outlined" startIcon={<FilterListIcon />} onClick={() => setFiltersOpen(true)}
                sx={{ display: { xs: vehicles.length > 6 ? "inline-flex" : "none", md: "none" }, textTransform: "none", fontWeight: 600, borderRadius: 2, height: 40 }}>
                Filters{activeTags.length ? ` (${activeTags.length})` : ""}
              </Button>
              <Select size="small" value={sortBy} onChange={e => setSortBy(String(e.target.value))}
                inputProps={{ "aria-label": "Sort vehicles" }} sx={{ minWidth: 190 }}>
                <MenuItem value="recommended">Sort: Recommended</MenuItem>
                <MenuItem value="price-asc">Price: low to high</MenuItem>
                <MenuItem value="price-desc">Price: high to low</MenuItem>
                <MenuItem value="newest">Newest</MenuItem>
                <MenuItem value="rating">Top rated</MenuItem>
              </Select>
            </Stack>

            {activeTags.length > 0 && (
              <Stack direction="row" flexWrap="wrap" sx={{ gap: 1, mb: 2 }}>
                {activeTags.map(t => (
                  <Chip key={t.key} label={t.label} onDelete={t.onDelete} color="primary" variant="outlined"
                    sx={{ fontWeight: 600, borderRadius: 2 }} />
                ))}
              </Stack>
            )}

            <Grid container spacing={3}>
              {loading
                ? Array.from({ length: 6 }).map((_, i) => (
                    <Grid size={{ xs: 12, sm: 6, lg: 4 }} key={i}>
                      <Skeleton variant="rectangular" height={200} sx={{ borderRadius: 2 }} />
                      <Skeleton height={40} sx={{ mt: 1 }} /><Skeleton width="60%" />
                    </Grid>
                  ))
                : filteredVehicles.slice(0, visible).map(v => {
                    const statusInfo = getStatus(v);
                    const onTrip     = isOnTrip(v.id);
                    const block      = getCurrentBlock(v.id);
                    // Always allow booking — blocked/on-trip dates will be grayed in calendar
                    const canBook    = v.status === "AVAILABLE" || onTrip || !!block;
                    const isFav      = favs.includes(v.id);

                    return (
                      <Grid size={{ xs: 12, sm: 6, lg: vehicles.length > 6 ? 4 : 3 }} key={v.id}>
                        <Card sx={{
                          height: "100%", display: "flex", flexDirection: "column",
                          borderRadius: 3, overflow: "hidden",
                          boxShadow: "0 4px 20px rgba(0,0,0,0.08)",
                          transition: "transform 0.2s, box-shadow 0.2s",
                          "&:hover": { transform: "translateY(-4px)", boxShadow: "0 12px 32px rgba(0,0,0,0.15)" },
                        }}>
                          <Box sx={{ position: "relative" }}>
                            <CardMedia component="img" height="200"
                              image={v.imageUrl || CAR_FALLBACK} alt={`${v.make} ${v.model}`}
                              loading="lazy"
                              sx={{ objectFit: "cover" }}
                            />
                            {v.rideshareEligible && (
                              <Box sx={{ position: "absolute", top: 10, left: 10,
                                backgroundColor: "primary.main", borderRadius: 5, px: 1.25, py: 0.4 }}>
                                <Stack direction="row" alignItems="center" spacing={0.4}>
                                  <LocalTaxiIcon sx={{ fontSize: 13, color: "white" }} />
                                  <Typography variant="caption" color="white" fontWeight={700} sx={{ fontSize: "0.7rem" }}>
                                    Rideshare OK
                                  </Typography>
                                </Stack>
                              </Box>
                            )}
                            <IconButton
                              aria-label={isFav ? `Remove ${nameOf(v)} from saved` : `Save ${nameOf(v)}`}
                              onClick={() => toggleFav(v.id)}
                              sx={{ position: "absolute", top: 6, right: 6, backgroundColor: "rgba(255,255,255,0.92)",
                                "&:hover": { backgroundColor: "#fff" } }}>
                              {isFav ? <FavoriteIcon sx={{ color: "#d32f2f" }} /> : <FavoriteBorderIcon />}
                            </IconButton>
                            {(onTrip || block) && (
                              <Box sx={{ position: "absolute", bottom: 8, left: 8,
                                backgroundColor: "rgba(0,0,0,0.7)", borderRadius: 2, px: 1.5, py: 0.5 }}>
                                <Typography variant="caption" color="rgba(255,255,255,0.95)" fontWeight={700}>
                                  {onTrip ? "🚗 Currently On Trip" : getBlockedLabel(block!.reason)}
                                </Typography>
                              </Box>
                            )}
                          </Box>

                          <CardContent sx={{ pb: 1, flex: 1 }}>
                            <Stack direction="row" justifyContent="space-between" alignItems="flex-start" spacing={1}>
                              <Typography variant="h6" fontWeight={600} sx={{ lineHeight: 1.25 }}>{v.make} {v.model}</Typography>
                              <Chip label={statusInfo.label} size="small" color={statusInfo.color}
                                sx={{ fontSize: "0.7rem", fontWeight: 600, flexShrink: 0 }} />
                            </Stack>
                            <Stack direction="row" alignItems="center" spacing={0.5} mt={0.5}>
                              <DirectionsCarIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                              <Typography variant="body2" color="text.secondary">{v.year}</Typography>
                              {v.location && (
                                <>
                                  <Typography variant="body2" color="text.secondary" mx={0.5}>·</Typography>
                                  <LocationOnIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                                  <Typography variant="body2" color="text.secondary">{v.location}</Typography>
                                </>
                              )}
                            </Stack>
                            <Stack direction="row" alignItems="center" spacing={0.5} mt={0.5}>
                              <SpeedIcon sx={{ fontSize: 14, color: "text.secondary" }} />
                              <Typography variant="caption" color="text.secondary">
                                {v.mileageType === "UNLIMITED"
                                  ? "Unlimited Miles"
                                  : v.milesPerDay ? `${v.milesPerDay} mi/day` : "Unlimited Miles"}
                              </Typography>
                            </Stack>
                            <Stack direction="row" alignItems="center" spacing={1} mt={0.5} sx={{ minHeight: 24 }}>
                              {v.averageRating ? (
                                <>
                                  <Rating value={v.averageRating} precision={0.5} readOnly size="small" />
                                  <Typography variant="body2" color="text.secondary"
                                    sx={{ cursor: "pointer", "&:hover": { color: "primary.main" } }}
                                    onClick={() => setReviewVehicle(v)}>
                                    {v.averageRating.toFixed(1)}
                                  </Typography>
                                </>
                              ) : (
                                <Chip label="New listing" size="small" variant="outlined" sx={{ fontSize: "0.7rem", fontWeight: 600 }} />
                              )}
                            </Stack>
                            <Stack direction="row" spacing={1.5} mt={1} alignItems="baseline" flexWrap="wrap">
                              <Typography variant="h5" fontWeight={700} color="primary.main">
                                ${Number(v.dailyRate).toFixed(0)}
                                <Typography component="span" variant="caption" color="text.secondary">/day</Typography>
                              </Typography>
                              {v.weeklyRate && (
                                <Typography variant="body1" color="success.main" fontWeight={700}>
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
                                sx={{ textTransform: "none", whiteSpace: "nowrap" }}>Details</Button>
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
              {!loading && vehicles.length <= 8 && filteredVehicles.length > 0 && (
                <Grid size={{ xs: 12, sm: 6, lg: vehicles.length > 6 ? 4 : 3 }}>
                  <Card sx={{ height: "100%", minHeight: 280, display: "flex", flexDirection: "column", justifyContent: "center",
                    alignItems: "center", textAlign: "center", p: 3, borderRadius: 3, border: "2px dashed #90caf9",
                    boxShadow: "none", backgroundColor: "#f4f9ff" }}>
                    <Typography variant="h6" fontWeight={700} mb={1}>More cars coming soon</Typography>
                    <Typography variant="body2" color="text.secondary" mb={2}>
                      Own a car in DFW? See what it could earn on MCR.
                    </Typography>
                    <Button variant="contained" onClick={() => navigate("/list-your-car?src=site-tile")}
                      sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
                      List your car
                    </Button>
                  </Card>
                </Grid>
              )}
            </Grid>

            {/* Empty state */}
            {!loading && filteredVehicles.length === 0 && (
              <Box sx={{ textAlign: "center", py: 8 }}>
                <Typography variant="h6" fontWeight={700} mb={1}>No cars match these filters</Typography>
                <Typography variant="body2" color="text.secondary" mb={2}>
                  Try different dates, a wider price range, or clear the filters.
                </Typography>
                <Button variant="contained" onClick={clearAll} sx={{ textTransform: "none", fontWeight: 600, borderRadius: 2 }}>
                  Clear all filters
                </Button>
              </Box>
            )}

            {/* Load more */}
            {!loading && filteredVehicles.length > visible && (
              <Box sx={{ textAlign: "center", mt: 4 }}>
                <Button variant="outlined" size="large" onClick={() => setVisible(n => n + PAGE_SIZE)}
                  sx={{ textTransform: "none", fontWeight: 600, borderRadius: 2, px: 4 }}>
                  Show more ({filteredVehicles.length - visible} remaining)
                </Button>
              </Box>
            )}
          </Box>
        </Stack>
      </Box>

      {/* Mobile filters drawer */}
      <Drawer anchor="left" open={filtersOpen} onClose={() => setFiltersOpen(false)}>
        <Box sx={{ width: 300 }}>
          <Stack direction="row" justifyContent="flex-end" sx={{ px: 1, pt: 1 }}>
            <IconButton aria-label="Close filters" onClick={() => setFiltersOpen(false)}><CloseIcon /></IconButton>
          </Stack>
          {filterPanel}
          <Box sx={{ px: 2.5, pb: 3 }}>
            <Button fullWidth variant="contained" onClick={() => setFiltersOpen(false)}
              sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.2 }}>
              Show {filteredVehicles.length} car{filteredVehicles.length !== 1 ? "s" : ""}
            </Button>
          </Box>
        </Box>
      </Drawer>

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
