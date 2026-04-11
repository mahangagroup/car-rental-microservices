import React, { useState } from "react";
import { Box, Tabs, Tab, Typography } from "@mui/material";
import BookOnlineIcon from "@mui/icons-material/BookOnline";
import CalendarMonthIcon from "@mui/icons-material/CalendarMonth";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import AddCircleOutlineIcon from "@mui/icons-material/AddCircleOutline";
import PeopleIcon from "@mui/icons-material/People";
import PaymentsIcon from "@mui/icons-material/Payments";
import LocationOnIcon from "@mui/icons-material/LocationOn";
import GroupIcon from "@mui/icons-material/Group";
import AssignmentIcon from "@mui/icons-material/Assignment";
import AdminBookings from "../components/AdminBookings";
import AdminVehicleCalendar from "../components/AdminVehicleCalendar";
import AdminVehicleManagement from "../components/AdminVehicleManagement";
import AdminVehicleEditor from "../components/AdminVehicleEditor";
import AdminDelegateManager from "../components/AdminDelegateManager";
import AdminPayments from "../components/AdminPayments";
import AdminPickupLocations from "../components/AdminPickupLocations";
import AdminUserManagement from "../components/AdminUserManagement";
import AdminTripAudit from "../components/AdminTripAudit";
import { useAuth } from "../auth/AuthContext";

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

  return (
    <Box>
      <Typography variant="h5" fontWeight={700} mb={1}>
        {isAdmin ? "Admin Dashboard" : "Delegate Dashboard"}
      </Typography>
      <Typography variant="body2" color="text.secondary" mb={3}>
        {isAdmin
          ? "Manage vehicles, users, bookings, trips, delegates and payments."
          : "Manage bookings and view customer information."}
      </Typography>

      <Box sx={{ borderBottom: 1, borderColor: "divider" }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable" scrollButtons="auto">
          <Tab icon={<BookOnlineIcon />}        iconPosition="start" label="Bookings"           sx={{ textTransform: "none" }} />
          {isAdmin && <Tab icon={<AssignmentIcon />}        iconPosition="start" label="Trip Audits"         sx={{ textTransform: "none" }} />}
          {isAdmin && <Tab icon={<CalendarMonthIcon />}     iconPosition="start" label="Calendar"            sx={{ textTransform: "none" }} />}
          {isAdmin && <Tab icon={<GroupIcon />}             iconPosition="start" label="Users"               sx={{ textTransform: "none" }} />}
          {isAdmin && <Tab icon={<DirectionsCarIcon />}     iconPosition="start" label="Vehicle Management"  sx={{ textTransform: "none" }} />}
          {isAdmin && <Tab icon={<AddCircleOutlineIcon />}  iconPosition="start" label="Add Vehicle"         sx={{ textTransform: "none" }} />}
          {isAdmin && <Tab icon={<LocationOnIcon />}        iconPosition="start" label="Pickup Locations"    sx={{ textTransform: "none" }} />}
          {isAdmin && <Tab icon={<PeopleIcon />}            iconPosition="start" label="Delegates"           sx={{ textTransform: "none" }} />}
          {isFinancial && <Tab icon={<PaymentsIcon />}      iconPosition="start" label="Payments"            sx={{ textTransform: "none" }} />}
        </Tabs>
      </Box>

      <TabPanel value={tab} index={0}><AdminBookings /></TabPanel>

      {isAdmin && (
        <>
          <TabPanel value={tab} index={1}><AdminTripAudit /></TabPanel>
          <TabPanel value={tab} index={2}><AdminVehicleCalendar /></TabPanel>
          <TabPanel value={tab} index={3}><AdminUserManagement /></TabPanel>
          <TabPanel value={tab} index={4}><AdminVehicleManagement /></TabPanel>
          <TabPanel value={tab} index={5}><AdminVehicleEditor mode="create" /></TabPanel>
          <TabPanel value={tab} index={6}><AdminPickupLocations /></TabPanel>
          <TabPanel value={tab} index={7}><AdminDelegateManager /></TabPanel>
        </>
      )}

      {isFinancial && (
        <TabPanel value={tab} index={isAdmin ? 8 : 1}>
          <AdminPayments />
        </TabPanel>
      )}
    </Box>
  );
};

export default AdminPage;