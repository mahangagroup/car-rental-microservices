import React, { useEffect, useState, useMemo } from "react";
import {
  Box, Typography, Paper, Stack, Chip, Button, CircularProgress,
  Alert, Grid, Table, TableBody, TableCell, TableHead, TableRow,
  TableContainer, Divider, Select, MenuItem, FormControl, InputLabel,
  Card, CardContent, Tabs, Tab, Tooltip, IconButton
} from "@mui/material";
import TrendingUpIcon    from "@mui/icons-material/TrendingUp";
import TrendingDownIcon  from "@mui/icons-material/TrendingDown";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import AttachMoneyIcon   from "@mui/icons-material/AttachMoney";
import DownloadIcon      from "@mui/icons-material/Download";
import PictureAsPdfIcon  from "@mui/icons-material/PictureAsPdf";
import TableChartIcon    from "@mui/icons-material/TableChart";
import * as XLSX from "xlsx";
import InfoOutlinedIcon  from "@mui/icons-material/InfoOutlined";
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip as ReTooltip,
  ResponsiveContainer, LineChart, Line, Legend, PieChart, Pie, Cell
} from "recharts";
import api from "../api/client";
import dayjs from "dayjs";

type Booking = {
  id: string; vehicleId: string; userId: string;
  startDate: string; endDate: string; status: string;
  grandTotal: number; dailyRate: number; depositAmount: number;
  rentalDays: number; taxAmount: number;
};

type Vehicle = {
  id: string; make: string; model: string; year: number;
  dailyRate: number; status: string; imageUrl?: string;
  monthlyCost?: number; // car payment + insurance + misc
};

type TuroTrip = {
  reservationId: string;
  vehicleName: string;
  tripStart: string;
  tripEnd: string;
  status: string;
  totalEarnings: number;
  tripDays: number;
};

type VehicleCost = {
  vehicleId: string;
  monthlyPayment: number;   // car loan payment
  monthlyInsurance: number; // insurance premium
  monthlyMisc: number;      // maintenance, registration etc
};

const COLORS = ["#1976d2","#2e7d32","#ed6c02","#9c27b0","#0097a7","#d32f2f"];
const MONTHS = ["Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"];

const fmt = (n: number) => `$${n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

const StatCard: React.FC<{
  title: string; value: string; sub?: string;
  color?: string; icon?: React.ReactNode; trend?: number;
}> = ({ title, value, sub, color = "primary.main", icon, trend }) => (
  <Paper sx={{ p: 2.5, borderRadius: 3, height: "100%",
    boxShadow: "0 2px 12px rgba(0,0,0,0.06)" }}>
    <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
      <Box>
        <Typography variant="caption" color="text.secondary" fontWeight={600}
          textTransform="uppercase" letterSpacing={0.5}>{title}</Typography>
        <Typography variant="h4" fontWeight={800} color={color} mt={0.5}>{value}</Typography>
        {sub && <Typography variant="caption" color="text.secondary">{sub}</Typography>}
        {trend !== undefined && (
          <Stack direction="row" alignItems="center" spacing={0.5} mt={0.5}>
            {trend >= 0
              ? <TrendingUpIcon sx={{ fontSize: 16, color: "success.main" }} />
              : <TrendingDownIcon sx={{ fontSize: 16, color: "error.main" }} />}
            <Typography variant="caption" color={trend >= 0 ? "success.main" : "error.main"} fontWeight={600}>
              {trend >= 0 ? "+" : ""}{trend.toFixed(1)}% vs last month
            </Typography>
          </Stack>
        )}
      </Box>
      {icon && (
        <Box sx={{ p: 1.5, borderRadius: 2, backgroundColor: color + "18" }}>
          {icon}
        </Box>
      )}
    </Stack>
  </Paper>
);

const AdminFinancials: React.FC = () => {
  const [bookings, setBookings]   = useState<Booking[]>([]);
  const [vehicles, setVehicles]   = useState<Vehicle[]>([]);
  const [costs, setCosts]         = useState<Record<string, VehicleCost>>({});
  const [loading, setLoading]     = useState(true);
  const [error, setError]         = useState<string | null>(null);
  const [tab, setTab]             = useState(0);
  const [selectedYear, setSelectedYear] = useState(new Date().getFullYear());
  const [editCosts, setEditCosts]   = useState(false);
  const [turoData, setTuroData]     = useState<TuroTrip[]>([]);
  const [turoFileName, setTuroFileName] = useState<string>("");
  const [draftCosts, setDraftCosts] = useState<Record<string, VehicleCost>>({});

  const years = Array.from({ length: 3 }, (_, i) => new Date().getFullYear() - i);

  useEffect(() => { fetchData(); }, []);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [bookRes, vehRes, turoRes] = await Promise.all([
        api.get("/api/bookings"),
        api.get("/api/vehicles"),
        api.get("/api/turo-earnings").catch(() => ({ data: null })),
      ]);
      setBookings(Array.isArray(bookRes.data) ? bookRes.data : []);
      setVehicles(Array.isArray(vehRes.data) ? vehRes.data : []);

      // Auto-load saved Turo data
      if (turoRes.data?.trips?.length) {
        setTuroData(turoRes.data.trips);
        setTuroFileName(turoRes.data.fileName || "Saved Turo data");
      }
      // Load vehicle costs from server, fall back to localStorage
      if (turoRes.data?.vehicleCosts) {
        setCosts(turoRes.data.vehicleCosts);
      } else {
        const saved = localStorage.getItem("mcr_vehicle_costs");
        if (saved) setCosts(JSON.parse(saved));
      }

      // costs loaded above from server or localStorage
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to load financial data.");
    } finally { setLoading(false); }
  };

  const saveCosts = () => {
    setCosts(draftCosts);
    localStorage.setItem("mcr_vehicle_costs", JSON.stringify(draftCosts));
    // Also save to server
    api.post("/api/turo-earnings/vehicle-costs", { costs: draftCosts })
      .catch(e => console.error("Failed to save costs to server:", e));
    setEditCosts(false);
  };

  const openEditCosts = () => {
    setDraftCosts({ ...costs });
    setEditCosts(true);
  };

  const getCost = (vehicleId: string): VehicleCost =>
    costs[vehicleId] || { vehicleId, monthlyPayment: 0, monthlyInsurance: 0, monthlyMisc: 0 };

  const totalMonthlyCost = (vehicleId: string) => {
    const c = getCost(vehicleId);
    return c.monthlyPayment + c.monthlyInsurance + c.monthlyMisc;
  };

  // ── Computed metrics ─────────────────────────────────────────────────────

  const confirmedBookings = useMemo(() =>
    bookings.filter(b => ["CONFIRMED","COMPLETED"].includes(b.status)), [bookings]);

  const yearBookings = useMemo(() =>
    confirmedBookings.filter(b => dayjs(b.startDate).year() === selectedYear), [confirmedBookings, selectedYear]);

  // Total revenue this year
  const totalRevenue = useMemo(() =>
    yearBookings.reduce((sum, b) => sum + b.grandTotal, 0), [yearBookings]);

  // Total costs this year (12 months × monthly costs per vehicle)
  const totalCosts = useMemo(() =>
    vehicles.reduce((sum, v) => sum + totalMonthlyCost(v.id) * 12, 0), [vehicles, costs]);

  const totalProfit = totalRevenue - totalCosts;

  // Per vehicle stats
  const vehicleStats = useMemo(() => vehicles.map(v => {
    const vBookings  = yearBookings.filter(b => b.vehicleId === v.id);
    const revenue    = vBookings.reduce((sum, b) => sum + b.grandTotal, 0);
    const totalDays  = vBookings.reduce((sum, b) => sum + b.rentalDays, 0);
    const daysInYear = selectedYear === new Date().getFullYear()
      ? dayjs().diff(dayjs().startOf('year'), 'day') + 1 : 365;
    const utilization  = Math.min(100, (totalDays / daysInYear) * 100);
    const annualCost   = totalMonthlyCost(v.id) * 12;
    const profit       = revenue - annualCost;
    const lostRevenue  = (daysInYear - totalDays) * (v.dailyRate || 0);
    const avgPerBooking = vBookings.length > 0 ? revenue / vBookings.length : 0;
    return {
      vehicle: v, revenue, totalDays, utilization, annualCost,
      profit, lostRevenue, avgPerBooking, bookingCount: vBookings.length,
    };
  }).sort((a, b) => b.revenue - a.revenue), [vehicles, yearBookings, costs]);

  // Monthly revenue breakdown
  const monthlyData = useMemo(() => MONTHS.map((month, mi) => {
    const mBookings = yearBookings.filter(b => dayjs(b.startDate).month() === mi);
    const revenue   = mBookings.reduce((sum, b) => sum + b.grandTotal, 0);
    const cost      = vehicles.reduce((sum, v) => sum + totalMonthlyCost(v.id), 0);
    return { month, revenue: +revenue.toFixed(2), cost: +cost.toFixed(2),
             profit: +(revenue - cost).toFixed(2), bookings: mBookings.length };
  }), [yearBookings, vehicles, costs]);

  // This month vs last month
  const thisMonth = dayjs().month();
  const thisMonthRev  = monthlyData[thisMonth]?.revenue || 0;
  const lastMonthRev  = monthlyData[thisMonth - 1]?.revenue || 0;
  const revTrend = lastMonthRev > 0 ? ((thisMonthRev - lastMonthRev) / lastMonthRev) * 100 : 0;

  // P&L Statement generator
  const parseTuroCSV = (file: File) => {
    const reader = new FileReader();
    reader.onload = (e) => {
      const text = e.target?.result as string;
      const lines = text.split("\n").filter(l => l.trim());
      const headers = lines[0].split(",").map(h => h.replace(/"/g, "").trim());

      const getCol = (row: string[], name: string) => {
        const idx = headers.indexOf(name);
        return idx >= 0 ? row[idx]?.replace(/"/g, "").trim() : "";
      };

      const parseAmount = (s: string) =>
        parseFloat(s.replace(/[$,\s-]/g, "").replace("- ", "-")) || 0;

      const trips: TuroTrip[] = [];
      for (let i = 1; i < lines.length; i++) {
        // Handle CSV with quoted fields containing commas
        const row: string[] = [];
        let current = "";
        let inQuotes = false;
        for (const ch of lines[i]) {
          if (ch === '"') { inQuotes = !inQuotes; }
          else if (ch === "," && !inQuotes) { row.push(current); current = ""; }
          else { current += ch; }
        }
        row.push(current);

        const status = getCol(row, "Trip status");
        if (!["Completed", "In-progress", "Booked"].includes(status)) continue;

        const earnings = parseAmount(getCol(row, "Total earnings"));
        trips.push({
          reservationId: getCol(row, "Reservation ID"),
          vehicleName:   getCol(row, "Vehicle name"),
          tripStart:     getCol(row, "Trip start"),
          tripEnd:       getCol(row, "Trip end"),
          status,
          totalEarnings: earnings,
          tripDays:      parseInt(getCol(row, "Trip days")) || 1,
        });
      }
      setTuroData(trips);
      setTuroFileName(file.name);

      // Auto-save to backend
      const totalEarnings = trips.reduce((s, t) => s + t.totalEarnings, 0);
      api.post("/api/turo-earnings", {
        fileName:      file.name,
        tripCount:     trips.length,
        totalEarnings,
        trips,
      }).then(() => {
        console.log("Turo data saved to server");
      }).catch(e => {
        console.error("Failed to save Turo data:", e.message);
      });
    };
    reader.readAsText(file);
  };

  const turoVehicleStats = useMemo(() => {
    if (!turoData.length) return [];
    const map: Record<string, { name: string; revenue: number; trips: number; days: number }> = {};
    turoData.forEach(t => {
      if (!map[t.vehicleName]) map[t.vehicleName] = { name: t.vehicleName, revenue: 0, trips: 0, days: 0 };
      map[t.vehicleName].revenue += t.totalEarnings;
      map[t.vehicleName].trips   += 1;
      map[t.vehicleName].days    += t.tripDays;
    });
    return Object.values(map).sort((a, b) => b.revenue - a.revenue);
  }, [turoData]);

  const turoMonthlyData = useMemo(() => MONTHS.map((month, mi) => {
    const mTrips = turoData.filter(t => {
      const d = new Date(t.tripStart);
      return d.getMonth() === mi && d.getFullYear() === selectedYear;
    });
    return {
      month,
      revenue: mTrips.reduce((s, t) => s + t.totalEarnings, 0),
      trips:   mTrips.length,
    };
  }), [turoData, selectedYear]);

  const totalTuroRevenue = useMemo(() =>
    turoData.filter(t => {
      const d = new Date(t.tripStart);
      return d.getFullYear() === selectedYear;
    }).reduce((s, t) => s + t.totalEarnings, 0),
  [turoData, selectedYear]);

  const combinedRevenue = totalRevenue + totalTuroRevenue;
  const combinedProfit  = combinedRevenue - totalCosts;

    const downloadExcel = () => {
    const wb = XLSX.utils.book_new();

    // ── Sheet 1: P&L Summary ──
    const plRows: any[][] = [
      ["MCR CAR RENTAL — PROFIT & LOSS STATEMENT"],
      [`Period: January 1, ${selectedYear} — December 31, ${selectedYear}`],
      [`Generated: ${new Date().toLocaleDateString()}`],
      [],
      ["REVENUE"],
      ["Vehicle", "Bookings", "Days Booked", "Utilization %", "Revenue"],
    ];
    vehicleStats.forEach(s => {
      plRows.push([
        `${s.vehicle.year} ${s.vehicle.make} ${s.vehicle.model}`,
        s.bookingCount,
        s.totalDays,
        `${s.utilization.toFixed(1)}%`,
        s.revenue,
      ]);
    });
    plRows.push(["TOTAL GROSS REVENUE", yearBookings.length, "", "", totalRevenue]);
    plRows.push([]);
    plRows.push(["EXPENSES"]);
    plRows.push(["Vehicle", "Car Payment/mo", "Insurance/mo", "Maintenance/mo", "Annual Cost"]);
    vehicleStats.forEach(s => {
      const c = getCost(s.vehicle.id);
      plRows.push([
        `${s.vehicle.year} ${s.vehicle.make} ${s.vehicle.model}`,
        c.monthlyPayment,
        c.monthlyInsurance,
        c.monthlyMisc,
        s.annualCost,
      ]);
    });
    plRows.push(["TOTAL EXPENSES", "", "", "", totalCosts]);
    plRows.push([]);
    plRows.push([`NET ${totalProfit >= 0 ? "PROFIT" : "LOSS"}`, "", "", "", Math.abs(totalProfit)]);
    plRows.push([]);
    plRows.push(["Profit Margin", `${totalRevenue > 0 ? ((totalProfit/totalRevenue)*100).toFixed(1) : 0}%`]);
    plRows.push(["Total Bookings", yearBookings.length]);
    plRows.push(["Avg Booking Value", yearBookings.length > 0 ? totalRevenue / yearBookings.length : 0]);

    const plSheet = XLSX.utils.aoa_to_sheet(plRows);
    plSheet["!cols"] = [{ wch: 35 }, { wch: 14 }, { wch: 14 }, { wch: 16 }, { wch: 16 }];
    XLSX.utils.book_append_sheet(wb, plSheet, "P&L Summary");

    // ── Sheet 2: Monthly Breakdown ──
    const monthRows: any[][] = [
      ["MCR CAR RENTAL — Monthly Breakdown", selectedYear],
      [],
      ["Month", "Bookings", "Revenue", "Expenses", "Net Profit", "Margin %"],
    ];
    monthlyData.forEach(m => {
      monthRows.push([
        `${m.month} ${selectedYear}`,
        m.bookings,
        m.revenue,
        m.cost,
        m.profit,
        m.revenue > 0 ? +((m.profit / m.revenue) * 100).toFixed(1) : 0,
      ]);
    });
    monthRows.push(["TOTAL", yearBookings.length, totalRevenue, totalCosts, totalProfit,
      totalRevenue > 0 ? +((totalProfit/totalRevenue)*100).toFixed(1) : 0]);
    const monthSheet = XLSX.utils.aoa_to_sheet(monthRows);
    monthSheet["!cols"] = [{ wch: 14 }, { wch: 10 }, { wch: 14 }, { wch: 14 }, { wch: 14 }, { wch: 10 }];
    XLSX.utils.book_append_sheet(wb, monthSheet, "Monthly Breakdown");

    // ── Sheet 3: Per Vehicle ──
    const vehRows: any[][] = [
      ["MCR CAR RENTAL — Vehicle Performance", selectedYear],
      [],
      ["Vehicle", "Revenue", "Annual Cost", "Net Profit", "Margin %",
       "Days Booked", "Utilization %", "Revenue Lost (Idle)", "Bookings"],
    ];
    vehicleStats.forEach(s => {
      vehRows.push([
        `${s.vehicle.year} ${s.vehicle.make} ${s.vehicle.model}`,
        s.revenue,
        s.annualCost,
        s.profit,
        s.revenue > 0 ? +((s.profit/s.revenue)*100).toFixed(1) : 0,
        s.totalDays,
        +s.utilization.toFixed(1),
        s.lostRevenue,
        s.bookingCount,
      ]);
    });
    const vehSheet = XLSX.utils.aoa_to_sheet(vehRows);
    vehSheet["!cols"] = [{ wch: 28 }, { wch: 12 }, { wch: 14 }, { wch: 12 }, { wch: 10 },
                         { wch: 12 }, { wch: 14 }, { wch: 20 }, { wch: 10 }];
    XLSX.utils.book_append_sheet(wb, vehSheet, "Vehicle Performance");

    XLSX.writeFile(wb, `MCR_Financial_Report_${selectedYear}.xlsx`);
  };

  const downloadPDF = () => {
    // Build HTML for print-to-PDF
    const now = new Date().toLocaleDateString();
    const vehicleRows = vehicleStats.map(s => `
      <tr>
        <td>${s.vehicle.year} ${s.vehicle.make} ${s.vehicle.model}</td>
        <td align="right">${s.bookingCount}</td>
        <td align="right">${s.totalDays}</td>
        <td align="right">${s.utilization.toFixed(1)}%</td>
        <td align="right" style="color:#1565C0;font-weight:bold">${fmt(s.revenue)}</td>
        <td align="right" style="color:#c62828">${fmt(s.annualCost)}</td>
        <td align="right" style="color:${s.profit >= 0 ? '#2e7d32' : '#c62828'};font-weight:bold">${fmt(s.profit)}</td>
      </tr>`).join("");

    const monthRows2 = monthlyData.filter(m => m.revenue > 0 || m.cost > 0).map(m => `
      <tr>
        <td>${m.month} ${selectedYear}</td>
        <td align="right">${m.bookings}</td>
        <td align="right" style="color:#1565C0">${fmt(m.revenue)}</td>
        <td align="right" style="color:#c62828">${fmt(m.cost)}</td>
        <td align="right" style="color:${m.profit >= 0 ? '#2e7d32' : '#c62828'};font-weight:bold">${fmt(m.profit)}</td>
      </tr>`).join("");

    const html = `<!DOCTYPE html><html><head>
      <title>MCR Car Rental — P&L ${selectedYear}</title>
      <style>
        body { font-family: Arial, sans-serif; font-size: 12px; color: #222; margin: 40px; }
        h1 { color: #1565C0; font-size: 22px; margin-bottom: 4px; }
        h2 { color: #333; font-size: 15px; margin: 20px 0 8px; border-bottom: 2px solid #1565C0; padding-bottom: 4px; }
        table { width: 100%; border-collapse: collapse; margin-bottom: 20px; }
        th { background: #1565C0; color: white; padding: 8px 10px; text-align: left; font-size: 11px; }
        td { padding: 7px 10px; border-bottom: 1px solid #eee; }
        tr:nth-child(even) { background: #f5f5f5; }
        .total-row { background: #e3f2fd !important; font-weight: bold; }
        .summary { display: flex; gap: 20px; margin: 20px 0; flex-wrap: wrap; }
        .kpi { background: #f5f5f5; border-left: 4px solid #1565C0; padding: 12px 16px; border-radius: 4px; min-width: 150px; }
        .kpi-value { font-size: 20px; font-weight: 800; color: #1565C0; }
        .kpi-label { font-size: 11px; color: #666; margin-top: 2px; }
        .profit { color: #2e7d32 !important; }
        .loss { color: #c62828 !important; }
        .footer { margin-top: 30px; padding-top: 16px; border-top: 1px solid #ddd;
                  font-size: 11px; color: #888; text-align: center; }
        @media print { body { margin: 20px; } }
      </style>
    </head><body>
      <h1>MCR Car Rental</h1>
      <p style="color:#666;margin:0">Profit &amp; Loss Statement — January 1, ${selectedYear} to December 31, ${selectedYear}</p>
      <p style="color:#999;font-size:11px;margin:4px 0">Generated: ${now}</p>

      <div class="summary">
        <div class="kpi"><div class="kpi-value">${fmt(totalRevenue)}</div><div class="kpi-label">Gross Revenue</div></div>
        <div class="kpi"><div class="kpi-value" style="color:#c62828">${fmt(totalCosts)}</div><div class="kpi-label">Total Expenses</div></div>
        <div class="kpi"><div class="kpi-value ${totalProfit >= 0 ? 'profit' : 'loss'}">${fmt(Math.abs(totalProfit))}</div><div class="kpi-label">Net ${totalProfit >= 0 ? 'Profit' : 'Loss'}</div></div>
        <div class="kpi"><div class="kpi-value">${yearBookings.length}</div><div class="kpi-label">Total Bookings</div></div>
        <div class="kpi"><div class="kpi-value">${totalRevenue > 0 ? ((totalProfit/totalRevenue)*100).toFixed(1) : 0}%</div><div class="kpi-label">Profit Margin</div></div>
      </div>

      <h2>Vehicle Performance</h2>
      <table>
        <thead><tr>
          <th>Vehicle</th><th>Bookings</th><th>Days</th><th>Utilization</th>
          <th>Revenue</th><th>Annual Cost</th><th>Net Profit</th>
        </tr></thead>
        <tbody>${vehicleRows}
          <tr class="total-row">
            <td><strong>TOTAL</strong></td>
            <td align="right">${yearBookings.length}</td><td></td><td></td>
            <td align="right" style="color:#1565C0">${fmt(totalRevenue)}</td>
            <td align="right" style="color:#c62828">${fmt(totalCosts)}</td>
            <td align="right" style="${totalProfit >= 0 ? 'color:#2e7d32' : 'color:#c62828'}">${fmt(totalProfit)}</td>
          </tr>
        </tbody>
      </table>

      <h2>Monthly Breakdown</h2>
      <table>
        <thead><tr><th>Month</th><th>Bookings</th><th>Revenue</th><th>Expenses</th><th>Net</th></tr></thead>
        <tbody>${monthRows2}
          <tr class="total-row">
            <td><strong>TOTAL</strong></td>
            <td align="right">${yearBookings.length}</td>
            <td align="right" style="color:#1565C0">${fmt(totalRevenue)}</td>
            <td align="right" style="color:#c62828">${fmt(totalCosts)}</td>
            <td align="right" style="${totalProfit >= 0 ? 'color:#2e7d32' : 'color:#c62828'}">${fmt(totalProfit)}</td>
          </tr>
        </tbody>
      </table>

      <div class="footer">
        MCR Car Rental &nbsp;|&nbsp; drivemcr.com &nbsp;|&nbsp; Prosper, TX<br/>
        This statement is prepared for business purposes. Verify with your accountant.
      </div>
    </body></html>`;

    const win = window.open("", "_blank");
    if (win) {
      win.document.write(html);
      win.document.close();
      win.focus();
      setTimeout(() => win.print(), 500); // triggers Save as PDF dialog
    }
  };

  const generatePL = downloadPDF; // keep existing button working


  if (loading) return <Box display="flex" justifyContent="center" p={6}><CircularProgress /></Box>;

  return (
    <Box>
      {/* Header */}
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3} flexWrap="wrap" gap={2}>
        <Box>
          <Typography variant="h6" fontWeight={700}>Financial Dashboard</Typography>
          <Typography variant="body2" color="text.secondary">
            Revenue, profit/loss and vehicle performance
          </Typography>
        </Box>
        <Stack direction="row" spacing={2} alignItems="center">
          <FormControl size="small" sx={{ minWidth: 100 }}>
            <InputLabel>Year</InputLabel>
            <Select value={selectedYear} label="Year"
              onChange={e => setSelectedYear(Number(e.target.value))}>
              {years.map(y => <MenuItem key={y} value={y}>{y}</MenuItem>)}
            </Select>
          </FormControl>
          <Button variant="outlined" size="small" onClick={openEditCosts}
            sx={{ textTransform: "none" }}>
            Set Vehicle Costs
          </Button>
          <Button variant="outlined" size="small" startIcon={<TableChartIcon />}
            onClick={downloadExcel}
            sx={{ textTransform: "none", borderColor: "#2e7d32", color: "#2e7d32",
              "&:hover": { backgroundColor: "#e8f5e9", borderColor: "#2e7d32" } }}>
            Excel
          </Button>
          <Button variant="contained" size="small" startIcon={<PictureAsPdfIcon />}
            onClick={downloadPDF}
            sx={{ textTransform: "none", backgroundColor: "#d32f2f",
              "&:hover": { backgroundColor: "#b71c1c" } }}>
            PDF
          </Button>
          <Button size="small" onClick={fetchData} sx={{ textTransform: "none" }}>Refresh</Button>
        </Stack>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      {/* KPI Cards */}
      <Grid container spacing={2} mb={3}>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard title={`MCR Revenue ${selectedYear}`} value={fmt(totalRevenue)}
            sub={`${yearBookings.length} bookings`}
            color="primary.main" trend={revTrend}
            icon={<AttachMoneyIcon sx={{ color: "primary.main" }} />} />
        </Grid>
        {totalTuroRevenue > 0 && (
          <Grid item xs={12} sm={6} md={3}>
            <StatCard title={`Turo Revenue ${selectedYear}`} value={fmt(totalTuroRevenue)}
              sub={`${turoData.filter(t => new Date(t.tripStart).getFullYear() === selectedYear).length} trips`}
              color="#00c1ff"
              icon={<DirectionsCarIcon sx={{ color: "#00c1ff" }} />} />
          </Grid>
        )}
        <Grid item xs={12} sm={6} md={3}>
          <StatCard title={`${selectedYear} Expenses`} value={fmt(totalCosts)}
            sub="Vehicle costs (annual)"
            color="error.main"
            icon={<TrendingDownIcon sx={{ color: "error.main" }} />} />
        </Grid>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard title={totalTuroRevenue > 0 ? "Combined Net Profit/Loss" : "Net Profit / Loss"} value={fmt(Math.abs(totalTuroRevenue > 0 ? combinedProfit : totalProfit))}
            sub={totalProfit >= 0 ? "Net Profit" : "Net Loss"}
            color={(totalTuroRevenue > 0 ? combinedProfit : totalProfit) >= 0 ? "success.main" : "error.main"}
            icon={<TrendingUpIcon sx={{ color: totalProfit >= 0 ? "success.main" : "error.main" }} />} />
        </Grid>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard title="This Month" value={fmt(thisMonthRev)}
            sub={`${monthlyData[dayjs().month()]?.bookings || 0} bookings`}
            color="warning.main" trend={revTrend}
            icon={<DirectionsCarIcon sx={{ color: "warning.main" }} />} />
        </Grid>
      </Grid>

      {/* Tabs */}
      <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 3 }}>
        <Tab label="Revenue Overview"   sx={{ textTransform: "none" }} />
        <Tab label="Per Vehicle"        sx={{ textTransform: "none" }} />
        <Tab label="Monthly Breakdown"  sx={{ textTransform: "none" }} />
        <Tab label="P&L Statement"      sx={{ textTransform: "none" }} />
      </Tabs>

      {/* ── Tab 0: Revenue Overview ── */}
      {tab === 0 && (
        <Grid container spacing={3}>
          {/* Monthly revenue vs cost chart */}
          <Grid item xs={12} md={8}>
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="subtitle1" fontWeight={700} mb={2}>
                Monthly Revenue vs Expenses {selectedYear}
              </Typography>
              <ResponsiveContainer width="100%" height={280}>
                <BarChart data={monthlyData} margin={{ top: 5, right: 20, left: 0, bottom: 5 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
                  <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} tickFormatter={v => `$${(v/1000).toFixed(0)}k`} />
                  <ReTooltip formatter={(v: number) => fmt(v)} />
                  <Legend />
                  <Bar dataKey="revenue" name="Revenue" fill="#1976d2" radius={[4,4,0,0]} />
                  <Bar dataKey="cost"    name="Expenses" fill="#ef9a9a" radius={[4,4,0,0]} />
                  <Bar dataKey="profit"  name="Net"      fill="#66bb6a" radius={[4,4,0,0]} />
                </BarChart>
              </ResponsiveContainer>
            </Paper>
          </Grid>

          {/* Revenue by vehicle pie */}
          <Grid item xs={12} md={4}>
            <Paper sx={{ p: 3, borderRadius: 3, height: "100%" }}>
              <Typography variant="subtitle1" fontWeight={700} mb={2}>
                Revenue by Vehicle
              </Typography>
              <ResponsiveContainer width="100%" height={200}>
                <PieChart>
                  <Pie data={vehicleStats.filter(s => s.revenue > 0)}
                    dataKey="revenue" nameKey="vehicle.model"
                    cx="50%" cy="50%" outerRadius={80} label={({ name, percent }) =>
                      `${name} ${(percent * 100).toFixed(0)}%`}>
                    {vehicleStats.map((_, i) => (
                      <Cell key={i} fill={COLORS[i % COLORS.length]} />
                    ))}
                  </Pie>
                  <ReTooltip formatter={(v: number) => fmt(v)} />
                </PieChart>
              </ResponsiveContainer>
              <Stack spacing={1} mt={1}>
                {vehicleStats.filter(s => s.revenue > 0).map((s, i) => (
                  <Stack key={s.vehicle.id} direction="row" justifyContent="space-between" alignItems="center">
                    <Stack direction="row" alignItems="center" spacing={1}>
                      <Box sx={{ width: 10, height: 10, borderRadius: "50%",
                        backgroundColor: COLORS[i % COLORS.length] }} />
                      <Typography variant="caption">{s.vehicle.make} {s.vehicle.model}</Typography>
                    </Stack>
                    <Typography variant="caption" fontWeight={700}>{fmt(s.revenue)}</Typography>
                  </Stack>
                ))}
              </Stack>
            </Paper>
          </Grid>

          {/* Revenue trend line */}
          <Grid item xs={12}>
            <Paper sx={{ p: 3, borderRadius: 3 }}>
              <Typography variant="subtitle1" fontWeight={700} mb={2}>
                Profit Trend {selectedYear}
              </Typography>
              <ResponsiveContainer width="100%" height={200}>
                <LineChart data={monthlyData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
                  <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} tickFormatter={v => `$${(v/1000).toFixed(0)}k`} />
                  <ReTooltip formatter={(v: number) => fmt(v)} />
                  <Legend />
                  <Line type="monotone" dataKey="revenue" name="Revenue"
                    stroke="#1976d2" strokeWidth={2} dot={{ r: 4 }} />
                  <Line type="monotone" dataKey="profit"  name="Net Profit"
                    stroke="#2e7d32" strokeWidth={2} dot={{ r: 4 }} />
                </LineChart>
              </ResponsiveContainer>
            </Paper>
          </Grid>
        </Grid>
      )}

      {/* ── Tab 1: Per Vehicle ── */}
      {tab === 1 && (
        <Stack spacing={3}>
          {vehicleStats.map((s, i) => {
            const c          = getCost(s.vehicle.id);
            const margin     = s.revenue > 0 ? ((s.profit / s.revenue) * 100) : 0;
            const dailyLost  = s.vehicle.dailyRate || 0;
            const unutilized = Math.max(0, 365 - s.totalDays);

            return (
              <Paper key={s.vehicle.id} sx={{ p: 3, borderRadius: 3 }}>
                <Stack direction={{ xs: "column", md: "row" }} spacing={3}>
                  {/* Vehicle info */}
                  <Box sx={{ minWidth: 200 }}>
                    <Stack direction="row" alignItems="center" spacing={1.5} mb={1}>
                      <Box sx={{ width: 40, height: 40, borderRadius: 2,
                        backgroundColor: COLORS[i % COLORS.length] + "20",
                        display: "flex", alignItems: "center", justifyContent: "center" }}>
                        <DirectionsCarIcon sx={{ color: COLORS[i % COLORS.length] }} />
                      </Box>
                      <Box>
                        <Typography fontWeight={700}>
                          {s.vehicle.year} {s.vehicle.make} {s.vehicle.model}
                        </Typography>
                        <Typography variant="caption" color="text.secondary">
                          ${s.vehicle.dailyRate}/day
                        </Typography>
                      </Box>
                    </Stack>
                    <Chip
                      label={`#${i + 1} Top Earner`}
                      size="small"
                      sx={{ backgroundColor: COLORS[i % COLORS.length], color: "white",
                            fontSize: "0.65rem", fontWeight: 700 }}
                    />
                  </Box>

                  <Divider orientation="vertical" flexItem />

                  {/* Metrics grid */}
                  <Grid container spacing={2} flex={1}>
                    <Grid item xs={6} sm={4} md={2}>
                      <Typography variant="caption" color="text.secondary">Revenue</Typography>
                      <Typography fontWeight={700} color="primary.main">{fmt(s.revenue)}</Typography>
                    </Grid>
                    <Grid item xs={6} sm={4} md={2}>
                      <Typography variant="caption" color="text.secondary">Annual Cost</Typography>
                      <Typography fontWeight={700} color="error.main">{fmt(s.annualCost)}</Typography>
                    </Grid>
                    <Grid item xs={6} sm={4} md={2}>
                      <Typography variant="caption" color="text.secondary">Net Profit</Typography>
                      <Typography fontWeight={700} color={s.profit >= 0 ? "success.main" : "error.main"}>
                        {fmt(s.profit)}
                      </Typography>
                    </Grid>
                    <Grid item xs={6} sm={4} md={2}>
                      <Typography variant="caption" color="text.secondary">Utilization</Typography>
                      <Typography fontWeight={700}>{s.utilization.toFixed(0)}%</Typography>
                      <Typography variant="caption" color="text.secondary">
                        {s.totalDays} days booked
                      </Typography>
                    </Grid>
                    <Grid item xs={6} sm={4} md={2}>
                      <Typography variant="caption" color="text.secondary">
                        Revenue Lost
                        <Tooltip title="Potential revenue from unbooked days">
                          <InfoOutlinedIcon sx={{ fontSize: 12, ml: 0.5, verticalAlign: "middle" }} />
                        </Tooltip>
                      </Typography>
                      <Typography fontWeight={700} color="warning.main">{fmt(s.lostRevenue)}</Typography>
                      <Typography variant="caption" color="text.secondary">
                        {unutilized} idle days
                      </Typography>
                    </Grid>
                    <Grid item xs={6} sm={4} md={2}>
                      <Typography variant="caption" color="text.secondary">Margin</Typography>
                      <Typography fontWeight={700} color={margin >= 0 ? "success.main" : "error.main"}>
                        {margin.toFixed(1)}%
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {s.bookingCount} bookings
                      </Typography>
                    </Grid>
                  </Grid>
                </Stack>

                {/* Monthly bar for this vehicle */}
                {s.revenue > 0 && (
                  <>
                    <Divider sx={{ my: 2 }} />
                    <Typography variant="caption" color="text.secondary" fontWeight={600}>
                      MONTHLY REVENUE
                    </Typography>
                    <ResponsiveContainer width="100%" height={80}>
                      <BarChart data={MONTHS.map((month, mi) => ({
                        month,
                        revenue: yearBookings
                          .filter(b => b.vehicleId === s.vehicle.id && dayjs(b.startDate).month() === mi)
                          .reduce((sum, b) => sum + b.grandTotal, 0)
                      }))}>
                        <XAxis dataKey="month" tick={{ fontSize: 10 }} />
                        <ReTooltip formatter={(v: number) => fmt(v)} />
                        <Bar dataKey="revenue" fill={COLORS[i % COLORS.length]}
                          radius={[3,3,0,0]} />
                      </BarChart>
                    </ResponsiveContainer>
                  </>
                )}
              </Paper>
            );
          })}
        </Stack>
      )}

      {/* ── Tab 2: Monthly Breakdown ── */}
      {tab === 2 && (
        <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Month</strong></TableCell>
                  <TableCell align="right"><strong>Bookings</strong></TableCell>
                  <TableCell align="right"><strong>Revenue</strong></TableCell>
                  <TableCell align="right"><strong>Expenses</strong></TableCell>
                  <TableCell align="right"><strong>Net</strong></TableCell>
                  <TableCell align="right"><strong>Margin</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {monthlyData.map((m, i) => {
                  const margin = m.revenue > 0 ? ((m.profit / m.revenue) * 100) : 0;
                  const isCurrent = i === dayjs().month() && selectedYear === dayjs().year();
                  return (
                    <TableRow key={m.month} hover
                      sx={{ backgroundColor: isCurrent ? "primary.50" : "transparent" }}>
                      <TableCell>
                        <Stack direction="row" alignItems="center" spacing={1}>
                          <Typography variant="body2" fontWeight={isCurrent ? 700 : 400}>
                            {m.month} {selectedYear}
                          </Typography>
                          {isCurrent && <Chip label="Current" size="small" color="primary"
                            sx={{ fontSize: "0.6rem", height: 18 }} />}
                        </Stack>
                      </TableCell>
                      <TableCell align="right">
                        <Typography variant="body2">{m.bookings}</Typography>
                      </TableCell>
                      <TableCell align="right">
                        <Typography variant="body2" fontWeight={600} color="primary.main">
                          {fmt(m.revenue)}
                        </Typography>
                      </TableCell>
                      <TableCell align="right">
                        <Typography variant="body2" color="error.main">{fmt(m.cost)}</Typography>
                      </TableCell>
                      <TableCell align="right">
                        <Typography variant="body2" fontWeight={700}
                          color={m.profit >= 0 ? "success.main" : "error.main"}>
                          {fmt(m.profit)}
                        </Typography>
                      </TableCell>
                      <TableCell align="right">
                        <Chip label={`${margin.toFixed(0)}%`} size="small"
                          color={margin >= 30 ? "success" : margin >= 0 ? "warning" : "error"}
                          sx={{ fontSize: "0.65rem" }} />
                      </TableCell>
                    </TableRow>
                  );
                })}
                {/* Totals row */}
                <TableRow sx={{ backgroundColor: "grey.100" }}>
                  <TableCell><Typography fontWeight={800}>TOTAL {selectedYear}</Typography></TableCell>
                  <TableCell align="right"><Typography fontWeight={800}>{yearBookings.length}</Typography></TableCell>
                  <TableCell align="right"><Typography fontWeight={800} color="primary.main">{fmt(totalRevenue)}</Typography></TableCell>
                  <TableCell align="right"><Typography fontWeight={800} color="error.main">{fmt(totalCosts)}</Typography></TableCell>
                  <TableCell align="right">
                    <Typography fontWeight={800} color={totalProfit >= 0 ? "success.main" : "error.main"}>
                      {fmt(totalProfit)}
                    </Typography>
                  </TableCell>
                  <TableCell align="right">
                    <Chip label={`${totalRevenue > 0 ? ((totalProfit/totalRevenue)*100).toFixed(0) : 0}%`}
                      size="small" color={totalProfit >= 0 ? "success" : "error"}
                      sx={{ fontWeight: 800 }} />
                  </TableCell>
                </TableRow>
              </TableBody>
            </Table>
          </TableContainer>
        </Paper>
      )}

      {/* ── Tab 3: P&L Statement Preview ── */}
      {tab === 3 && (
        <Paper sx={{ p: 3, borderRadius: 3 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
            <Box>
              <Typography variant="h6" fontWeight={700}>Profit & Loss Statement</Typography>
              <Typography variant="body2" color="text.secondary">
                {selectedYear} — For business loan qualification and financial reporting
              </Typography>
            </Box>
            <Stack direction="row" spacing={1}>
              <Button variant="outlined" startIcon={<TableChartIcon />}
                onClick={downloadExcel}
                sx={{ textTransform: "none", borderColor: "#2e7d32", color: "#2e7d32",
                  "&:hover": { backgroundColor: "#e8f5e9" } }}>
                Download Excel
              </Button>
              <Button variant="contained" startIcon={<PictureAsPdfIcon />}
                onClick={downloadPDF}
                sx={{ textTransform: "none", backgroundColor: "#d32f2f",
                  "&:hover": { backgroundColor: "#b71c1c" } }}>
                Download PDF
              </Button>
            </Stack>
          </Stack>

          <Box sx={{ fontFamily: "monospace", fontSize: 13, backgroundColor: "grey.50",
            p: 3, borderRadius: 2, border: "1px solid", borderColor: "divider",
            whiteSpace: "pre", overflowX: "auto" }}>
{`MCR CAR RENTAL — PROFIT & LOSS STATEMENT
Period: January 1, ${selectedYear} — December 31, ${selectedYear}
${"=".repeat(52)}

REVENUE
${"─".repeat(52)}`}
{vehicleStats.map(s =>
  `\n  ${s.vehicle.year} ${s.vehicle.make} ${s.vehicle.model}`.padEnd(42) +
  fmt(s.revenue).padStart(12)
).join("")}
{`\n${"─".repeat(52)}
  TOTAL GROSS REVENUE`.padEnd(42) + fmt(totalRevenue).padStart(12)}

{`EXPENSES
${"─".repeat(52)}`}
{vehicleStats.map(s => {
  const c = getCost(s.vehicle.id);
  if (s.annualCost === 0) return "";
  return `\n  ${s.vehicle.year} ${s.vehicle.make} ${s.vehicle.model}` +
    (c.monthlyPayment > 0   ? `\n    Vehicle Payment`.padEnd(40) + fmt(c.monthlyPayment * 12).padStart(14) : "") +
    (c.monthlyInsurance > 0 ? `\n    Insurance`.padEnd(40)        + fmt(c.monthlyInsurance * 12).padStart(14) : "") +
    (c.monthlyMisc > 0      ? `\n    Maintenance/Other`.padEnd(40) + fmt(c.monthlyMisc * 12).padStart(14) : "");
}).join("")}
{`\n${"─".repeat(52)}
  TOTAL EXPENSES`.padEnd(42) + fmt(totalCosts).padStart(12)}

{`${"=".repeat(52)}
  NET ${totalProfit >= 0 ? "PROFIT" : "LOSS"}`.padEnd(42) + fmt(Math.abs(totalProfit)).padStart(12)}
{`${"=".repeat(52)}

  Profit Margin: ${totalRevenue > 0 ? ((totalProfit/totalRevenue)*100).toFixed(1) : 0}%
  Total Bookings: ${yearBookings.length}
  Fleet Utilization: ${vehicleStats.length > 0 ? (vehicleStats.reduce((s,v) => s + v.utilization, 0) / vehicleStats.length).toFixed(1) : 0}%
  Avg Booking Value: ${fmt(yearBookings.length > 0 ? totalRevenue / yearBookings.length : 0)}
${"=".repeat(52)}`}
          </Box>

          <Alert severity="info" sx={{ mt: 2 }}>
            Download as <strong>PDF</strong> (print-ready for banks) or <strong>Excel</strong> (editable spreadsheet with 3 sheets).
            Add vehicle costs via <strong>Set Vehicle Costs</strong> for accurate P&L figures.
          </Alert>
        </Paper>
      )}

      {/* ── Turo Import Section ── */}
      <Paper sx={{ mt: 3, p: 3, borderRadius: 3, border: "1px solid", borderColor: "divider" }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2} flexWrap="wrap" gap={2}>
          <Box>
            <Stack direction="row" alignItems="center" spacing={1.5}>
              <Box sx={{ width: 36, height: 36, borderRadius: 2,
                background: "linear-gradient(135deg, #00c1ff, #0090ff)",
                display: "flex", alignItems: "center", justifyContent: "center" }}>
                <Typography fontWeight={900} color="white" fontSize={18}>T</Typography>
              </Box>
              <Box>
                <Typography variant="subtitle1" fontWeight={700}>Turo Earnings Import</Typography>
                <Typography variant="caption" color="text.secondary">
                  Upload your Turo earnings CSV to combine with MCR revenue
                </Typography>
              </Box>
            </Stack>
          </Box>
          <Button variant="outlined" component="label" size="small"
            sx={{ textTransform: "none", borderColor: "#00c1ff", color: "#00c1ff",
              "&:hover": { backgroundColor: "#e3f9ff", borderColor: "#00c1ff" } }}>
            {turoFileName ? `↺ Re-upload Turo CSV (${turoFileName})` : "Upload Turo CSV"}
            <input type="file" accept=".csv" hidden
              onClick={e => { (e.target as HTMLInputElement).value = ""; }}
              onChange={e => e.target.files?.[0] && parseTuroCSV(e.target.files[0])} />
          </Button>
        </Stack>

        {turoData.length > 0 ? (
          <>
            <Alert severity="success" sx={{ mb: 2 }}>
              Loaded {turoData.length} Turo trips — Total {selectedYear} earnings: <strong>{fmt(totalTuroRevenue)}</strong>
            </Alert>
            <Grid container spacing={2} mb={2}>
              <Grid item xs={12} md={6}>
                <Typography variant="caption" color="text.secondary" fontWeight={600} display="block" mb={1}>
                  TURO REVENUE BY VEHICLE
                </Typography>
                <TableContainer>
                  <Table size="small">
                    <TableHead sx={{ backgroundColor: "grey.50" }}>
                      <TableRow>
                        <TableCell><strong>Vehicle</strong></TableCell>
                        <TableCell align="right"><strong>Trips</strong></TableCell>
                        <TableCell align="right"><strong>Days</strong></TableCell>
                        <TableCell align="right"><strong>Earnings</strong></TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {turoVehicleStats.map(v => (
                        <TableRow key={v.name}>
                          <TableCell><Typography variant="body2">{v.name}</Typography></TableCell>
                          <TableCell align="right"><Typography variant="body2">{v.trips}</Typography></TableCell>
                          <TableCell align="right"><Typography variant="body2">{v.days}</Typography></TableCell>
                          <TableCell align="right">
                            <Typography variant="body2" fontWeight={700} color="#0090ff">{fmt(v.revenue)}</Typography>
                          </TableCell>
                        </TableRow>
                      ))}
                      <TableRow sx={{ backgroundColor: "grey.50" }}>
                        <TableCell><strong>Total Turo</strong></TableCell>
                        <TableCell align="right"><strong>{turoData.length}</strong></TableCell>
                        <TableCell align="right"><strong>{turoData.reduce((s,t) => s+t.tripDays,0)}</strong></TableCell>
                        <TableCell align="right">
                          <Typography fontWeight={800} color="#0090ff">{fmt(totalTuroRevenue)}</Typography>
                        </TableCell>
                      </TableRow>
                    </TableBody>
                  </Table>
                </TableContainer>
              </Grid>
              <Grid item xs={12} md={6}>
                <Typography variant="caption" color="text.secondary" fontWeight={600} display="block" mb={1}>
                  COMBINED REVENUE SUMMARY ({selectedYear})
                </Typography>
                <TableContainer>
                  <Table size="small">
                    <TableBody>
                      <TableRow>
                        <TableCell>MCR Direct Bookings</TableCell>
                        <TableCell align="right" sx={{ color: "primary.main", fontWeight: 700 }}>{fmt(totalRevenue)}</TableCell>
                      </TableRow>
                      <TableRow sx={{ backgroundColor: "#e3f9ff" }}>
                        <TableCell>Turo Platform</TableCell>
                        <TableCell align="right" sx={{ color: "#0090ff", fontWeight: 700 }}>{fmt(totalTuroRevenue)}</TableCell>
                      </TableRow>
                      <TableRow sx={{ backgroundColor: "grey.100" }}>
                        <TableCell><strong>Combined Revenue</strong></TableCell>
                        <TableCell align="right"><Typography fontWeight={800} color="primary.main">{fmt(combinedRevenue)}</Typography></TableCell>
                      </TableRow>
                      <TableRow>
                        <TableCell>Total Expenses</TableCell>
                        <TableCell align="right" sx={{ color: "error.main", fontWeight: 700 }}>{fmt(totalCosts)}</TableCell>
                      </TableRow>
                      <TableRow sx={{ backgroundColor: combinedProfit >= 0 ? "#e8f5e9" : "#ffebee" }}>
                        <TableCell><strong>Net {combinedProfit >= 0 ? "Profit" : "Loss"}</strong></TableCell>
                        <TableCell align="right">
                          <Typography fontWeight={800} color={combinedProfit >= 0 ? "success.main" : "error.main"}>
                            {fmt(Math.abs(combinedProfit))}
                          </Typography>
                        </TableCell>
                      </TableRow>
                    </TableBody>
                  </Table>
                </TableContainer>
              </Grid>
            </Grid>
          </>
        ) : (
          <Box sx={{ p: 3, textAlign: "center", backgroundColor: "grey.50", borderRadius: 2 }}>
            <Typography variant="body2" color="text.secondary">
              Go to Turo → Host menu → Earnings → Download CSV, then upload here to combine earnings.
            </Typography>
          </Box>
        )}
      </Paper>

      {/* ── Cost Editor Dialog ── */}
      {editCosts && (
        <Paper sx={{ mt: 3, p: 3, borderRadius: 3, border: "2px solid", borderColor: "primary.main" }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
            <Box>
              <Typography variant="h6" fontWeight={700}>Set Monthly Vehicle Costs</Typography>
              <Typography variant="body2" color="text.secondary">
                Enter monthly expenses per vehicle for accurate P&L calculations
              </Typography>
            </Box>
            <Stack direction="row" spacing={1}>
              <Button onClick={() => setEditCosts(false)} sx={{ textTransform: "none" }}>Cancel</Button>
              <Button variant="contained" onClick={saveCosts} sx={{ textTransform: "none" }}>Save</Button>
            </Stack>
          </Stack>
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Vehicle</strong></TableCell>
                  <TableCell align="right"><strong>Car Payment/mo</strong></TableCell>
                  <TableCell align="right"><strong>Insurance/mo</strong></TableCell>
                  <TableCell align="right"><strong>Maintenance/mo</strong></TableCell>
                  <TableCell align="right"><strong>Total/mo</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {vehicles.map(v => {
                  const c = draftCosts[v.id] || { vehicleId: v.id, monthlyPayment: 0, monthlyInsurance: 0, monthlyMisc: 0 };
                  const total = c.monthlyPayment + c.monthlyInsurance + c.monthlyMisc;
                  const update = (field: string, val: number) =>
                    setDraftCosts(prev => ({ ...prev, [v.id]: { ...c, [field]: val } }));
                  return (
                    <TableRow key={v.id}>
                      <TableCell>
                        <Typography variant="body2" fontWeight={600}>
                          {v.year} {v.make} {v.model}
                        </Typography>
                      </TableCell>
                      {[
                        { field: "monthlyPayment",   val: c.monthlyPayment },
                        { field: "monthlyInsurance", val: c.monthlyInsurance },
                        { field: "monthlyMisc",      val: c.monthlyMisc },
                      ].map(({ field, val }) => (
                        <TableCell key={field} align="right">
                          <Box sx={{ display: "flex", alignItems: "center", justifyContent: "flex-end", gap: 0.5 }}>
                            <Typography variant="caption" color="text.secondary">$</Typography>
                            <input
                              type="number" min="0" step="0.01" value={val || ""}
                              onChange={e => update(field, parseFloat(e.target.value) || 0)}
                              style={{ width: 80, padding: "4px 8px", border: "1px solid #ddd",
                                borderRadius: 4, fontSize: 13, textAlign: "right" }}
                            />
                          </Box>
                        </TableCell>
                      ))}
                      <TableCell align="right">
                        <Typography fontWeight={700} color="error.main">{fmt(total)}</Typography>
                        <Typography variant="caption" color="text.secondary">
                          {fmt(total * 12)}/yr
                        </Typography>
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </TableContainer>
        </Paper>
      )}
    </Box>
  );
};

export default AdminFinancials;
