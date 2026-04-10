import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Chip, CircularProgress,
  Select, MenuItem, FormControl, InputLabel, Divider,
  IconButton, Tooltip, Avatar
} from "@mui/material";
import ChevronLeftIcon from "@mui/icons-material/ChevronLeft";
import ChevronRightIcon from "@mui/icons-material/ChevronRight";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import api from "../api/client";
import dayjs from "dayjs";

type Vehicle = {
  id: string; make: string; model: string; year: number;
  status: string; dailyRate: number; imageUrl?: string;
};

type Booking = {
  id: string; userId: string; vehicleId: string;
  startDate: string; endDate: string; status: string;
  totalPrice: number; rentalDays: number;
};

const STATUS_COLORS: Record<string, { bg: string; text: string; border: string }> = {
  CONFIRMED: { bg: "#e8f5e9", text: "#2e7d32", border: "#4caf50" },
  REQUESTED: { bg: "#fff8e1", text: "#e65100", border: "#ff9800" },
  CANCELLED: { bg: "#f5f5f5", text: "#9e9e9e", border: "#bdbdbd" },
  REJECTED:  { bg: "#f5f5f5", text: "#9e9e9e", border: "#bdbdbd" },
};

const AdminVehicleCalendar: React.FC = () => {
  const [vehicles, setVehicles]     = useState<Vehicle[]>([]);
  const [allBookings, setAllBookings] = useState<Booking[]>([]);
  const [selectedId, setSelectedId] = useState<string>("ALL");
  const [loading, setLoading]       = useState(true);
  const [currentMonth, setCurrentMonth] = useState(dayjs().startOf("month"));

  useEffect(() => {
    Promise.all([
      api.get("/api/vehicles"),
      api.get("/api/bookings"),
    ]).then(([vRes, bRes]) => {
      const vData = vRes.data;
      setVehicles(Array.isArray(vData) ? vData : (vData.content ?? []));
      setAllBookings(Array.isArray(bRes.data) ? bRes.data : []);
    }).finally(() => setLoading(false));
  }, []);

  const activeBookings = allBookings.filter(
    b => b.status !== "CANCELLED" && b.status !== "REJECTED"
  );

  const filteredBookings = selectedId === "ALL"
    ? activeBookings
    : activeBookings.filter(b => b.vehicleId === selectedId);

  // Get booking for a specific vehicle+day
  const getBookingForDay = (vehicleId: string, day: dayjs.Dayjs): Booking | null => {
    return filteredBookings.find(b => {
      if (selectedId !== "ALL" && b.vehicleId !== vehicleId) return false;
      const start = dayjs(b.startDate);
      const end   = dayjs(b.endDate);
      return (day.isSame(start, "day") || day.isAfter(start)) &&
             (day.isSame(end, "day") || day.isBefore(end));
    }) ?? null;
  };

  const isStartDay = (booking: Booking, day: dayjs.Dayjs) =>
    day.isSame(dayjs(booking.startDate), "day");

  const isEndDay = (booking: Booking, day: dayjs.Dayjs) =>
    day.isSame(dayjs(booking.endDate), "day");

  // Calendar days for current month view (full weeks)
  const calStart = currentMonth.startOf("week");
  const calEnd   = currentMonth.endOf("month").endOf("week");
  const days: dayjs.Dayjs[] = [];
  let d = calStart;
  while (d.isBefore(calEnd) || d.isSame(calEnd, "day")) {
    days.push(d);
    d = d.add(1, "day");
  }

  const displayVehicles = selectedId === "ALL" ? vehicles : vehicles.filter(v => v.id === selectedId);

  // Count bookings per day for the mini stats
  const bookedDaysThisMonth = days
    .filter(day => day.month() === currentMonth.month())
    .filter(day => filteredBookings.some(b => {
      const start = dayjs(b.startDate);
      const end   = dayjs(b.endDate);
      return (day.isSame(start, "day") || day.isAfter(start)) &&
             (day.isSame(end, "day") || day.isBefore(end));
    })).length;

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h6" fontWeight={700}>Booking Calendar</Typography>
          <Typography variant="body2" color="text.secondary">
            Visual overview of booked days per vehicle
          </Typography>
        </Box>
        <FormControl size="small" sx={{ minWidth: 220 }}>
          <InputLabel>Vehicle</InputLabel>
          <Select value={selectedId} label="Vehicle" onChange={e => setSelectedId(e.target.value)}>
            <MenuItem value="ALL">All Vehicles</MenuItem>
            {vehicles.map(v => (
              <MenuItem key={v.id} value={v.id}>{v.make} {v.model} ({v.year})</MenuItem>
            ))}
          </Select>
        </FormControl>
      </Stack>

      {/* Stats row */}
      <Stack direction="row" spacing={2} mb={3} flexWrap="wrap">
        {[
          { label: "Total Bookings",   value: filteredBookings.length, color: "primary.main" },
          { label: "Days Booked",      value: bookedDaysThisMonth,     color: "success.main" },
          { label: "Confirmed",        value: filteredBookings.filter(b => b.status === "CONFIRMED").length, color: "success.main" },
          { label: "Pending Approval", value: filteredBookings.filter(b => b.status === "REQUESTED").length, color: "warning.main" },
        ].map(s => (
          <Paper key={s.label} sx={{ px: 2.5, py: 1.5, borderRadius: 2, minWidth: 110 }}>
            <Typography variant="h5" fontWeight={700} color={s.color}>{s.value}</Typography>
            <Typography variant="caption" color="text.secondary">{s.label}</Typography>
          </Paper>
        ))}
      </Stack>

      {loading ? (
        <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
      ) : (
        <>
          {/* Month navigation */}
          <Paper sx={{ borderRadius: 3, overflow: "hidden", mb: 3 }}>
            {/* Header */}
            <Stack direction="row" justifyContent="space-between" alignItems="center"
              sx={{ px: 3, py: 2, backgroundColor: "primary.main" }}>
              <IconButton onClick={() => setCurrentMonth(m => m.subtract(1, "month"))} sx={{ color: "white" }}>
                <ChevronLeftIcon />
              </IconButton>
              <Typography variant="h6" fontWeight={700} color="white">
                {currentMonth.format("MMMM YYYY")}
              </Typography>
              <IconButton onClick={() => setCurrentMonth(m => m.add(1, "month"))} sx={{ color: "white" }}>
                <ChevronRightIcon />
              </IconButton>
            </Stack>

            {/* Day headers */}
            <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, 1fr)", backgroundColor: "grey.100" }}>
              {["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"].map(day => (
                <Box key={day} sx={{ p: 1, textAlign: "center" }}>
                  <Typography variant="caption" fontWeight={700} color="text.secondary">{day}</Typography>
                </Box>
              ))}
            </Box>

            {/* ALL vehicles view — one row per vehicle per week */}
            {selectedId === "ALL" ? (
              <Box>
                {/* Simple combined calendar */}
                <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, 1fr)", gap: "1px", backgroundColor: "divider" }}>
                  {days.map((day, i) => {
                    const bookingsOnDay = activeBookings.filter(b => {
                      const start = dayjs(b.startDate);
                      const end   = dayjs(b.endDate);
                      return (day.isSame(start, "day") || day.isAfter(start)) &&
                             (day.isSame(end, "day") || day.isBefore(end));
                    });
                    const isThisMonth = day.month() === currentMonth.month();
                    const isToday = day.isSame(dayjs(), "day");
                    const count = bookingsOnDay.length;

                    return (
                      <Box key={i} sx={{
                        minHeight: 70, p: 0.75, backgroundColor: "white",
                        opacity: isThisMonth ? 1 : 0.4,
                      }}>
                        <Typography variant="caption" sx={{
                          display: "inline-flex", alignItems: "center", justifyContent: "center",
                          width: 24, height: 24, borderRadius: "50%",
                          backgroundColor: isToday ? "primary.main" : "transparent",
                          color: isToday ? "white" : "text.primary",
                          fontWeight: isToday ? 800 : 400,
                        }}>
                          {day.date()}
                        </Typography>
                        {count > 0 && isThisMonth && (
                          <Stack spacing={0.25} mt={0.25}>
                            {bookingsOnDay.slice(0, 2).map(b => {
                              const v = vehicles.find(x => x.id === b.vehicleId);
                              const colors = STATUS_COLORS[b.status] || STATUS_COLORS.CONFIRMED;
                              return (
                                <Tooltip key={b.id} title={`${v?.make} ${v?.model} · ${b.status} · #${b.id.slice(-6).toUpperCase()}`}>
                                  <Box sx={{
                                    px: 0.5, py: 0.1, borderRadius: 0.5,
                                    backgroundColor: colors.bg,
                                    borderLeft: `3px solid ${colors.border}`,
                                    cursor: "pointer",
                                  }}>
                                    <Typography sx={{ fontSize: "0.58rem", color: colors.text, lineHeight: 1.3, fontWeight: 600 }}>
                                      {v?.make} {v?.model}
                                    </Typography>
                                  </Box>
                                </Tooltip>
                              );
                            })}
                            {count > 2 && (
                              <Typography sx={{ fontSize: "0.6rem", color: "text.secondary", pl: 0.5 }}>
                                +{count - 2} more
                              </Typography>
                            )}
                          </Stack>
                        )}
                      </Box>
                    );
                  })}
                </Box>
              </Box>
            ) : (
              /* Single vehicle calendar */
              <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, 1fr)", gap: "1px", backgroundColor: "divider" }}>
                {days.map((day, i) => {
                  const booking    = getBookingForDay(selectedId, day);
                  const isThisMonth = day.month() === currentMonth.month();
                  const isToday    = day.isSame(dayjs(), "day");
                  const colors     = booking ? (STATUS_COLORS[booking.status] || STATUS_COLORS.CONFIRMED) : null;
                  const startDay   = booking ? isStartDay(booking, day) : false;
                  const endDay     = booking ? isEndDay(booking, day) : false;

                  return (
                    <Box key={i} sx={{
                      minHeight: 80, p: 0.75,
                      backgroundColor: colors ? colors.bg : "white",
                      opacity: isThisMonth ? 1 : 0.4,
                      borderLeft: colors ? `3px solid ${colors.border}` : "3px solid transparent",
                      position: "relative",
                    }}>
                      <Typography variant="caption" sx={{
                        display: "inline-flex", alignItems: "center", justifyContent: "center",
                        width: 24, height: 24, borderRadius: "50%",
                        backgroundColor: isToday ? "primary.main" : "transparent",
                        color: isToday ? "white" : "text.primary",
                        fontWeight: isToday ? 800 : 400,
                      }}>
                        {day.date()}
                      </Typography>

                      {booking && isThisMonth && (
                        <Box mt={0.25}>
                          {startDay && (
                            <Typography sx={{ fontSize: "0.6rem", color: colors!.text, fontWeight: 700 }}>
                              ▶ START
                            </Typography>
                          )}
                          <Typography sx={{ fontSize: "0.6rem", color: colors!.text, fontWeight: 600 }}>
                            {booking.status}
                          </Typography>
                          <Typography sx={{ fontSize: "0.58rem", color: "text.secondary" }}>
                            #{booking.id.slice(-6).toUpperCase()}
                          </Typography>
                          {endDay && (
                            <Typography sx={{ fontSize: "0.6rem", color: colors!.text, fontWeight: 700 }}>
                              ◀ END
                            </Typography>
                          )}
                        </Box>
                      )}
                    </Box>
                  );
                })}
              </Box>
            )}
          </Paper>

          {/* Upcoming bookings list */}
          {filteredBookings.length > 0 && (
            <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
              <Box sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider" }}>
                <Typography variant="subtitle2" fontWeight={700}>
                  Active Bookings — {currentMonth.format("MMMM YYYY")}
                </Typography>
              </Box>
              <Stack divider={<Divider />}>
                {filteredBookings
                  .filter(b => {
                    const end = dayjs(b.endDate);
                    return end.month() >= currentMonth.month() &&
                           end.year() >= currentMonth.year();
                  })
                  .sort((a, b) => dayjs(a.startDate).diff(dayjs(b.startDate)))
                  .slice(0, 10)
                  .map(b => {
                    const v = vehicles.find(x => x.id === b.vehicleId);
                    const colors = STATUS_COLORS[b.status] || STATUS_COLORS.CONFIRMED;
                    return (
                      <Stack key={b.id} direction="row" justifyContent="space-between"
                        alignItems="center" sx={{ p: 2 }}>
                        <Stack direction="row" spacing={1.5} alignItems="center">
                          <Avatar src={v?.imageUrl} sx={{ width: 36, height: 36, borderRadius: 1 }}>
                            <DirectionsCarIcon fontSize="small" />
                          </Avatar>
                          <Box>
                            <Typography variant="body2" fontWeight={600}>
                              {v?.make} {v?.model} ({v?.year})
                            </Typography>
                            <Typography variant="caption" color="text.secondary">
                              {dayjs(b.startDate).format("MMM D")} → {dayjs(b.endDate).format("MMM D, YYYY")}
                              · {b.rentalDays} day{b.rentalDays !== 1 ? "s" : ""}
                              · #{b.id.slice(-8).toUpperCase()}
                            </Typography>
                          </Box>
                        </Stack>
                        <Stack alignItems="flex-end" spacing={0.5}>
                          <Chip label={b.status} size="small"
                            sx={{ backgroundColor: colors.bg, color: colors.text,
                              border: `1px solid ${colors.border}`, fontWeight: 700, fontSize: "0.65rem" }} />
                          <Typography variant="caption" fontWeight={700} color="primary.main">
                            ${b.totalPrice?.toFixed(2)}
                          </Typography>
                        </Stack>
                      </Stack>
                    );
                  })}
              </Stack>
            </Paper>
          )}
        </>
      )}

      {/* Legend */}
      <Stack direction="row" spacing={2} mt={2} flexWrap="wrap">
        {Object.entries(STATUS_COLORS).slice(0, 2).map(([status, colors]) => (
          <Stack key={status} direction="row" alignItems="center" spacing={0.5}>
            <Box sx={{ width: 12, height: 12, borderRadius: 0.5, backgroundColor: colors.bg, border: `2px solid ${colors.border}` }} />
            <Typography variant="caption" color="text.secondary">{status}</Typography>
          </Stack>
        ))}
      </Stack>
    </Box>
  );
};

export default AdminVehicleCalendar;