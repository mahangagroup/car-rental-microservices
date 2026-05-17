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

  // Tab indices for admin:
  // 0 - Bookings
  // 1 - Trip Audits
  // 2 - Calendar
  // 3 - Users
  // 4 - Vehicle Management
  // 5 - Add Vehicle
  // 6 - Pickup Locations
  // 7 - Delegates
  // 8 - Promo Codes
  // 9 - Payments (financial)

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
          <Tab
            icon={<BookOnlineIcon />}
            iconPosition="start"
            label="Bookings"
            sx={{ textTransform: "none" }}
          />
          {isAdmin && (
            <Tab
              icon={<AssignmentIcon />}
              iconPosition="start"
              label="Trip Audits"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<CalendarMonthIcon />}
              iconPosition="start"
              label="Calendar"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<GroupIcon />}
              iconPosition="start"
              label="Users"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<DirectionsCarIcon />}
              iconPosition="start"
              label="Vehicle Management"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<AddCircleOutlineIcon />}
              iconPosition="start"
              label="Add Vehicle"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<LocationOnIcon />}
              iconPosition="start"
              label="Pickup Locations"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<PeopleIcon />}
              iconPosition="start"
              label="Delegates"
              sx={{ textTransform: "none" }}
            />
          )}
          {isAdmin && (
            <Tab
              icon={<LocalOfferIcon />}
              iconPosition="start"
              label="Promo Codes"
              sx={{ textTransform: "none" }}
            />
          )}
          {isFinancial && (
            <Tab
              icon={<PaymentsIcon />}
              iconPosition="start"
              label="Payments"
              sx={{ textTransform: "none" }}
            />
          )}
        </Tabs>
      </Box>

      {/* Tab 0 — Bookings (everyone) */}
      <TabPanel value={tab} index={0}>
        <AdminBookings />
      </TabPanel>

      {isAdmin && (
        <>
          {/* Tab 1 — Trip Audits */}
          <TabPanel value={tab} index={1}>
            <AdminTripAudit />
          </TabPanel>

          {/* Tab 2 — Calendar */}
          <TabPanel value={tab} index={2}>
            <AdminVehicleCalendar />
          </TabPanel>

          {/* Tab 3 — Users */}
          <TabPanel value={tab} index={3}>
            <AdminUserManagement />
          </TabPanel>

          {/* Tab 4 — Vehicle Management */}
          <TabPanel value={tab} index={4}>
            <AdminVehicleManagement />
          </TabPanel>

          {/* Tab 5 — Add Vehicle */}
          <TabPanel value={tab} index={5}>
            <AdminVehicleEditor mode="create" />
          </TabPanel>

          {/* Tab 6 — Pickup Locations */}
          <TabPanel value={tab} index={6}>
            <AdminPickupLocations />
          </TabPanel>

          {/* Tab 7 — Delegates */}
          <TabPanel value={tab} index={7}>
            <AdminDelegateManager />
          </TabPanel>

          {/* Tab 8 — Promo Codes */}
          <TabPanel value={tab} index={8}>
            <AdminPromoCodes />
          </TabPanel>
        </>
      )}

      {/* Tab 9 (admin) or 1 (delegate) — Payments */}
      {isFinancial && (
        <TabPanel value={tab} index={isAdmin ? 9 : 1}>
          <AdminPayments />
        </TabPanel>
      )}
    </Box>
  );
};

export default AdminPage;
