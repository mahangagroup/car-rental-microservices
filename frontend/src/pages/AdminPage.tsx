import React, { useState } from "react";
import { Box, Tabs, Tab, Typography } from "@mui/material";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import BookOnlineIcon from "@mui/icons-material/BookOnline";
import PeopleIcon from "@mui/icons-material/People";
import PaymentsIcon from "@mui/icons-material/Payments";
import AddCircleOutlineIcon from "@mui/icons-material/AddCircleOutline";
import CalendarMonthIcon from "@mui/icons-material/CalendarMonth";
import AdminVehicleForm from "../components/AdminVehicleForm";
import AdminVehicleManagement from "../components/AdminVehicleManagement";
import AdminVehicleCalendar from "../components/AdminVehicleCalendar";
import AdminDelegateManager from "../components/AdminDelegateManager";
import AdminPayments from "../components/AdminPayments";
import AdminBookings from "../components/AdminBookings";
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
          ? "Manage vehicles, bookings, delegates and payments."
          : "Manage bookings and view customer information."}
      </Typography>

      <Box sx={{ borderBottom: 1, borderColor: "divider" }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable" scrollButtons="auto">
          <Tab icon={<BookOnlineIcon />}        iconPosition="start" label="Bookings" />
          {isAdmin && <Tab icon={<CalendarMonthIcon />}    iconPosition="start" label="Calendar" />}
          {isAdmin && <Tab icon={<DirectionsCarIcon />}    iconPosition="start" label="Vehicle Management" />}
          {isAdmin && <Tab icon={<AddCircleOutlineIcon />} iconPosition="start" label="Add Vehicle" />}
          {isAdmin && <Tab icon={<PeopleIcon />}           iconPosition="start" label="Delegates" />}
          {isFinancial && <Tab icon={<PaymentsIcon />}     iconPosition="start" label="Payments" />}
        </Tabs>
      </Box>

      <TabPanel value={tab} index={0}><AdminBookings /></TabPanel>

      {isAdmin && (
        <>
          <TabPanel value={tab} index={1}><AdminVehicleCalendar /></TabPanel>
          <TabPanel value={tab} index={2}><AdminVehicleManagement /></TabPanel>
          <TabPanel value={tab} index={3}><AdminVehicleForm /></TabPanel>
          <TabPanel value={tab} index={4}><AdminDelegateManager /></TabPanel>
        </>
      )}

      {isFinancial && (
        <TabPanel value={tab} index={isAdmin ? 5 : 1}>
          <AdminPayments />
        </TabPanel>
      )}
    </Box>
  );
};

export default AdminPage;