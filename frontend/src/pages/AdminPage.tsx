import React, { useState } from "react";
import { Box, Tabs, Tab, Typography, Stack, Button } from "@mui/material";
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
import { useAuth }           from "../auth/AuthContext";
import { useNavigate }       from "react-router-dom";
import { useNavigate }       from "react-router-dom";
import { useNavigate }       from "react-router-dom";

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
  const navigate = useNavigate();
  const navigate = useNavigate();

  // Tab indices:
  // ADMIN:            0-Bookings 1-TripAudits 2-Calendar 3-Users 4-VehicleMgmt
  //                   5-AddVehicle 6-Pickup 7-Delegates 8-PromoCodes 9-Payments 10-Financials
  // DELEGATE_FINANCIAL: 0-Bookings 1-Payments 2-Financials

  return (
    <Box sx={{ px: { xs: 2, md: 3 }, py: 3, maxWidth: 1200, mx: "auto" }}>
      <Typography variant="h5" fontWeight={700} mb={0.5}>Admin Dashboard</Typography>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Typography variant="body2" color="text.secondary">
          Manage vehicles, users, bookings, trips, delegates and payments.
        </Typography>
        {isFinancial && (
          <Button variant="outlined" size="small" startIcon={<BarChartIcon />}
            onClick={() => navigate("/admin/financials")}
            sx={{ textTransform: "none" }}>
            Financial Dashboard
          </Button>
        )}
      </Stack>

      <Box sx={{ borderBottom: 1, borderColor: "divider", overflowX: "auto" }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable"
          scrollButtons="auto" allowScrollButtonsMobile>

          <Tab icon={<BookOnlineIcon />} iconPosition="start" label="Bookings"
            sx={{ textTransform: "none" }} />

          {isAdmin && (
            <Tab icon={<AssignmentIcon />} iconPosition="start" label="Trip Audits"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<CalendarMonthIcon />} iconPosition="start" label="Calendar"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<PeopleIcon />} iconPosition="start" label="Users"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<DirectionsCarIcon />} iconPosition="start" label="Vehicle Management"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<AddCircleOutlineIcon />} iconPosition="start" label="Add Vehicle"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<LocationOnIcon />} iconPosition="start" label="Pickup Locations"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<GroupIcon />} iconPosition="start" label="Delegates"
              sx={{ textTransform: "none" }} />
          )}
          {isAdmin && (
            <Tab icon={<LocalOfferIcon />} iconPosition="start" label="Promo Codes"
              sx={{ textTransform: "none" }} />
          )}
          {isFinancial && (
            <Tab icon={<PaymentsIcon />} iconPosition="start" label="Payments"
              sx={{ textTransform: "none" }} />
          )}
          {isFinancial && (
            <Tab icon={<BarChartIcon />} iconPosition="start" label="Financials"
              sx={{ textTransform: "none" }} />
          )}
        </Tabs>
      </Box>

      {/* Tab 0 — Bookings */}
      <TabPanel value={tab} index={0}>
        <AdminBookings />
      </TabPanel>

      {isAdmin && (
        <>
          <TabPanel value={tab} index={1}><AdminTripAudit /></TabPanel>
          <TabPanel value={tab} index={2}><AdminVehicleCalendar /></TabPanel>
          <TabPanel value={tab} index={3}><AdminUserManagement /></TabPanel>
          <TabPanel value={tab} index={4}><AdminVehicleManagement /></TabPanel>
          <TabPanel value={tab} index={5}><AdminVehicleEditor mode="create" /></TabPanel>
          <TabPanel value={tab} index={6}><AdminPickupLocations /></TabPanel>
          <TabPanel value={tab} index={7}><AdminDelegateManager /></TabPanel>
          <TabPanel value={tab} index={8}><AdminPromoCodes /></TabPanel>
        </>
      )}

      {/* Payments — tab 9 for admin, tab 1 for delegate */}
      {isFinancial && (
        <TabPanel value={tab} index={isAdmin ? 9 : 1}>
          <AdminPayments />
        </TabPanel>
      )}

      {/* Financials — tab 10 for admin, tab 2 for delegate */}
      {isFinancial && (
        <TabPanel value={tab} index={isAdmin ? 10 : 2}>
          <AdminFinancials />
        </TabPanel>
      )}
    </Box>
  );
};

export default AdminPage;
