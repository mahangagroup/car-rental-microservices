import React, { useState } from "react";
import { Box, Tabs, Tab, Typography } from "@mui/material";
import BookOnlineIcon        from "@mui/icons-material/BookOnline";
import CalendarMonthIcon     from "@mui/icons-material/CalendarMonth";
import DirectionsCarIcon     from "@mui/icons-material/DirectionsCar";
import AddCircleOutlineIcon  from "@mui/icons-material/AddCircleOutline";
import PeopleIcon            from "@mui/icons-material/People";
import PaymentsIcon          from "@mui/icons-material/Payments";
import LocationOnIcon        from "@mui/icons-material/LocationOn";
import GroupIcon             from "@mui/icons-material/Group";
import AssignmentIcon        from "@mui/icons-material/Assignment";
import LocalOfferIcon        from "@mui/icons-material/LocalOffer";
import BarChartIcon          from "@mui/icons-material/BarChart";
import TuneIcon              from "@mui/icons-material/Tune";
import FlagIcon              from "@mui/icons-material/Flag";
import AdminHosts    from "./admin/AdminHosts";
import AdminBookings         from "../components/AdminBookings";
import AdminVehicleCalendar  from "../components/AdminVehicleCalendar";
import AdminVehicleManagement from "../components/AdminVehicleManagement";
import AdminVehicleEditor    from "../components/AdminVehicleEditor";
import AdminDelegateManager  from "../components/AdminDelegateManager";
import AdminPayments         from "../components/AdminPayments";
import AdminPickupLocations  from "../components/AdminPickupLocations";
import AdminUserManagement   from "../components/AdminUserManagement";
import AdminTripAudit        from "../components/AdminTripAudit";
import AdminPromoCodes       from "../components/AdminPromoCodes";
import AdminFinancials       from "../components/AdminFinancials";
import AdminRentalSettings   from "../components/AdminRentalSettings";
import FlaggedUsersPage      from "./admin/FlaggedUsersPage";
import { useAuth }           from "../auth/AuthContext";

const TabPanel: React.FC<{ children?: React.ReactNode; index: number; value: number }> = ({
  children, value, index
}) => (
  <Box role="tabpanel" hidden={value !== index} sx={{ pt: 3 }}>
    {value === index && children}
  </Box>
);

const AdminPage: React.FC = () => {
  const { roles } = useAuth();
  const isAdmin     = roles?.includes("ADMIN");
  const isFinancial = roles?.includes("ADMIN") || roles?.includes("DELEGATE_FINANCIAL");
  const [tab, setTab] = useState(0);

  if (!isAdmin && !isFinancial) return null;

  // Fixed tab indices — no conditional rendering of Tab components
  // ADMIN tabs:     0-Bookings 1-TripAudits 2-Calendar 3-Users 4-Vehicles
  //                 5-AddVehicle 6-Pickup 7-Delegates 8-PromoCodes 9-Settings
  //                 10-Payments 11-Financials 12-FlaggedUsers
  // FINANCIAL only: 0-Bookings 1-Payments 2-Financials

  if (!isAdmin) {
    // Delegate financial view — simple 3 tabs
    return (
      <Box sx={{ px: { xs: 2, md: 3 }, py: 3, maxWidth: 1200, mx: "auto" }}>
        <Typography variant="h5" fontWeight={700} mb={0.5}>Admin Dashboard</Typography>
        <Box sx={{ borderBottom: 1, borderColor: "divider" }}>
          <Tabs value={tab} onChange={(_, v) => setTab(v)}>
            <Tab icon={<BookOnlineIcon />} iconPosition="start" label="Bookings" sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
            <Tab icon={<PaymentsIcon />}   iconPosition="start" label="Payments"   sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
            <Tab icon={<BarChartIcon />}   iconPosition="start" label="Financials" sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          </Tabs>
        </Box>
        <TabPanel value={tab} index={0}><AdminBookings /></TabPanel>
        <TabPanel value={tab} index={1}><AdminPayments /></TabPanel>
        <TabPanel value={tab} index={2}><AdminFinancials /></TabPanel>
      </Box>
    );
  }

  // Full admin view — all tabs with fixed indices
  return (
    <Box sx={{ px: { xs: 2, md: 3 }, py: 3, maxWidth: 1200, mx: "auto" }}>
      <Typography variant="h5" fontWeight={700} mb={0.5}>Admin Dashboard</Typography>
      <Typography variant="body2" color="text.secondary" mb={3}>
        Manage vehicles, users, bookings, trips, delegates and payments.
      </Typography>

      <Box sx={{ borderBottom: 1, borderColor: "divider", overflowX: "auto" }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable"
          scrollButtons="auto" allowScrollButtonsMobile>
          <Tab icon={<BookOnlineIcon />}       iconPosition="start" label="Bookings"          sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<AssignmentIcon />}       iconPosition="start" label="Audits"       sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<CalendarMonthIcon />}    iconPosition="start" label="Calendar"          sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<PeopleIcon />}           iconPosition="start" label="Users"             sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<DirectionsCarIcon />}    iconPosition="start" label="Vehicles"          sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<AddCircleOutlineIcon />} iconPosition="start" label="Add Vehicle"       sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<LocationOnIcon />}       iconPosition="start" label="Locations"  sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<GroupIcon />}            iconPosition="start" label="Delegates"         sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<LocalOfferIcon />}       iconPosition="start" label="Promo Codes"       sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<TuneIcon />}             iconPosition="start" label="Settings"  sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<PaymentsIcon />}         iconPosition="start" label="Payments"          sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<BarChartIcon />}         iconPosition="start" label="Financials"        sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
          <Tab icon={<FlagIcon />}             iconPosition="start" label="Flagged"
            sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem", "& .MuiTab-iconWrapper": { color: "error.main" } }} />
        </Tabs>
      </Box>

      <TabPanel value={tab} index={0}><AdminBookings /></TabPanel>
      <TabPanel value={tab} index={1}><AdminTripAudit /></TabPanel>
      <TabPanel value={tab} index={2}><AdminVehicleCalendar /></TabPanel>
      <TabPanel value={tab} index={3}><AdminUserManagement /></TabPanel>
      <TabPanel value={tab} index={4}><AdminVehicleManagement /></TabPanel>
      <TabPanel value={tab} index={5}><AdminVehicleEditor mode="create" /></TabPanel>
      <TabPanel value={tab} index={6}><AdminPickupLocations /></TabPanel>
      <TabPanel value={tab} index={7}><AdminDelegateManager /></TabPanel>
      <TabPanel value={tab} index={8}><AdminPromoCodes /></TabPanel>
      <TabPanel value={tab} index={9}><AdminRentalSettings /></TabPanel>
      <TabPanel value={tab} index={10}><AdminPayments /></TabPanel>
      <TabPanel value={tab} index={11}><AdminFinancials /></TabPanel>
      <TabPanel value={tab} index={12}><FlaggedUsersPage /></TabPanel>
    </Box>
  );
};

export default AdminPage;
