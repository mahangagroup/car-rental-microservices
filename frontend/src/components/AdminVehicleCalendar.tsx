import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, CircularProgress,
  Select, MenuItem, FormControl, InputLabel, Alert, Divider
} from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import EventBusyIcon from "@mui/icons-material/EventBusy";
import api from "../api/client";
import dayjs from "dayjs";

type Vehicle = {
  id: string;
  make: string;
  model: string;
  year: number;
  status: string;
  dailyRate: number;
};

type Booking = {
  id: string;
  userId: string;
  startDate: string;
  endDate: string;
  status: string;
  totalPrice: number;
  rentalDays: number;
};

const STATUS_COLORS: Record<string, string> = {
  CONFIRMED: "#4caf50",
  REQUESTED: "#ff9800",
  CANCELLED: "#9e9e9e",
  REJECTED:  "#9e9e9e",
};

const DAYS_IN_VIEW = 35; // 5 weeks

const AdminVehicleCalendar: React.FC = () => {
  const [vehicles, setVehicles]   = useState<Vehicle[]>([]);
  const [selected, setSelected]   = useState<string>("");
  const [bookings, setBookings]   = useState<Booking[]>([]);
  const [loading, setLoading]     = useState(false);
  const [startDate]               = useState(dayjs().startOf("month"));

  useEffect(() => {
    api.get("/api/vehicles").then(res => {
      const data = res.data;
      const list = Array.isArray(data) ? data : (data.content ?? []);
      setVehicles(list);
      if (list.length > 0) setSelected(list[0].id);
    });
  }, []);

  useEffect(() => {
    if (!selected) return;
    setLoading(true);
    api.get(`/api/bookings/vehicle/${selected}`)
      .then(res => setBookings(Array.isArray(res.data) ? res.data : []))
      .finally(() => setLoading(false));
  }, [selected]);

  const selectedVehicle = vehicles.find(v => v.id === selected);

  // Check if a given day is within any booking range
  const getBookingForDay = (day: dayjs.Dayjs): Booking | null => {
    return bookings.find(b => {
      const start = dayjs(b.startDate);
      const end   = dayjs(b.endDate);
      return (day.isAfter(start) || day.isSame(start, "day")) &&
             day.isBefore(end);
    }) ?? null;
  };

  // Generate calendar days
  const calendarStart = startDate.startOf("week");
  const days = Array.from({ length: DAYS_IN_VIEW }, (_, i) => calendarStart.add(i, "day"));

  const activeBookings = bookings.filter(
    b => b.status !== "CANCELLED" && b.status !== "REJECTED"
  );

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h6" fontWeight={700}>Booking Calendar</Typography>
          <Typography variant="body2" color="text.secondary">
            View booked dates for each vehicle
          </Typography>
        </Box>
        <FormControl size="small" sx={{ minWidth: 220 }}>
          <InputLabel>Select Vehicle</InputLabel>
          <Select
            value={selected}
            label="Select Vehicle"
            onChange={e => setSelected(e.target.value)}
          >
            {vehicles.map(v => (
              <MenuItem key={v.id} value={v.id}>
                {v.make} {v.model} ({v.year})
              </MenuItem>
            ))}
          </Select>
        </FormControl>
      </Stack>

      {selectedVehicle && (
        <Stack direction="row" spacing={1} alignItems="center" mb={2}>
          <DirectionsCarIcon color="primary" />
          <Typography variant="subtitle1" fontWeight={600}>
            {selectedVehicle.make} {selectedVehicle.model} {selectedVehicle.year}
          </Typography>
          <Chip
            label={selectedVehicle.status}
            size="small"
            color={selectedVehicle.status === "AVAILABLE" ? "success" : "default"}
          />
          <Typography variant="body2" color="text.secondary" ml={1}>
            {activeBookings.length} active booking{activeBookings.length !== 1 ? "s" : ""}
          </Typography>
        </Stack>
      )}

      {loading ? (
        <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
      ) : (
        <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
          {/* Calendar header */}
          <Box sx={{ backgroundColor: "primary.main", p: 2 }}>
            <Typography variant="subtitle1" fontWeight={700} color="white">
              {startDate.format("MMMM YYYY")}
            </Typography>
          </Box>

          {/* Day labels */}
          <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, 1fr)", backgroundColor: "grey.100" }}>
            {["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"].map(d => (
              <Box key={d} sx={{ p: 1, textAlign: "center" }}>
                <Typography variant="caption" fontWeight={600} color="text.secondary">{d}</Typography>
              </Box>
            ))}
          </Box>

          {/* Calendar grid */}
          <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, 1fr)", gap: "1px", backgroundColor: "divider" }}>
            {days.map((day, i) => {
              const booking    = getBookingForDay(day);
              const isToday    = day.isSame(dayjs(), "day");
              const isThisMonth = day.month() === startDate.month();
              const isBooked   = booking !== null;

              return (
                <Box
                  key={i}
                  sx={{
                    minHeight: 72,
                    p: 0.75,
                    backgroundColor: isBooked
                      ? `${STATUS_COLORS[booking!.status]}22`
                      : "white",
                    opacity: isThisMonth ? 1 : 0.4,
                    position: "relative",
                    borderLeft: isBooked ? `3px solid ${STATUS_COLORS[booking!.status]}` : "3px solid transparent",
                  }}
                >
                  <Typography
                    variant="caption"
                    fontWeight={isToday ? 800 : 400}
                    sx={{
                      display: "inline-flex",
                      alignItems: "center",
                      justifyContent: "center",
                      width: 24,
                      height: 24,
                      borderRadius: "50%",
                      backgroundColor: isToday ? "primary.main" : "transparent",
                      color: isToday ? "white" : "text.primary",
                    }}
                  >
                    {day.date()}
                  </Typography>

                  {isBooked && (
                    <Box mt={0.25}>
                      <Typography
                        variant="caption"
                        sx={{
                          display: "block",
                          fontSize: "0.6rem",
                          color: STATUS_COLORS[booking!.status],
                          fontWeight: 700,
                          lineHeight: 1.2,
                        }}
                      >
                        {booking!.status}
                      </Typography>
                      <Typography
                        variant="caption"
                        sx={{ display: "block", fontSize: "0.6rem", color: "text.secondary" }}
                      >
                        #{booking!.id.slice(-6).toUpperCase()}
                      </Typography>
                    </Box>
                  )}
                </Box>
              );
            })}
          </Box>

          {/* Legend */}
          <Box sx={{ p: 2, backgroundColor: "grey.50" }}>
            <Stack direction="row" spacing={2} flexWrap="wrap">
              {Object.entries(STATUS_COLORS).slice(0, 2).map(([status, color]) => (
                <Stack key={status} direction="row" alignItems="center" spacing={0.5}>
                  <Box sx={{ width: 12, height: 12, borderRadius: 1, backgroundColor: color }} />
                  <Typography variant="caption" color="text.secondary">{status}</Typography>
                </Stack>
              ))}
            </Stack>
          </Box>
        </Paper>
      )}

      {/* Active bookings list */}
      {activeBookings.length > 0 && (
        <Paper sx={{ mt: 3, borderRadius: 3, overflow: "hidden" }}>
          <Box sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider" }}>
            <Typography variant="subtitle2" fontWeight={600}>Active Bookings</Typography>
          </Box>
          <Stack divider={<Divider />}>
            {activeBookings.map(b => (
              <Stack key={b.id} direction="row" justifyContent="space-between" alignItems="center" sx={{ p: 2 }}>
                <Box>
                  <Typography variant="body2" fontWeight={600}>
                    #{b.id.slice(-8).toUpperCase()}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D, YYYY")}
                    · {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""}
                  </Typography>
                </Box>
                <Stack alignItems="flex-end" spacing={0.5}>
                  <Chip
                    label={b.status}
                    size="small"
                    sx={{ backgroundColor: STATUS_COLORS[b.status], color: "white", fontWeight: 700, fontSize: "0.7rem" }}
                  />
                  <Typography variant="caption" fontWeight={700} color="primary.main">
                    ${b.totalPrice?.toFixed(2)}
                  </Typography>
                </Stack>
              </Stack>
            ))}
          </Stack>
        </Paper>
      )}
    </Box>
  );
};

export default AdminVehicleCalendar;