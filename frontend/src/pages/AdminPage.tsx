import React, { useState } from "react";
import { Box, Tabs, Tab, Typography } from "@mui/material";
import BookOnlineIcon       from "@mui/icons-material/BookOnline";
import AssignmentIcon       from "@mui/icons-material/Assignment";
import CalendarMonthIcon    from "@mui/icons-material/CalendarMonth";
import PeopleIcon           from "@mui/icons-material/People";
import DirectionsCarIcon    from "@mui/icons-material/DirectionsCar";
import AddCircleOutlineIcon from "@mui/icons-material/AddCircleOutline";
import LocationOnIcon       from "@mui/icons-material/LocationOn";
import GroupIcon            from "@mui/icons-material/Group";
import LocalOfferIcon       from "@mui/icons-material/LocalOffer";
import TuneIcon             from "@mui/icons-material/Tune";
import PaymentsIcon         from "@mui/icons-material/Payments";
import BarChartIcon         from "@mui/icons-material/BarChart";
import FlagIcon             from "@mui/icons-material/Flag";
import BuildIcon            from "@mui/icons-material/Build";
import ReceiptLongIcon       from "@mui/icons-material/ReceiptLong";
import AdminBookings           from "../components/AdminBookings";
import AdminTripAudit          from "../components/AdminTripAudit";
import AdminVehicleCalendar    from "../components/AdminVehicleCalendar";
import AdminUserManagement     from "../components/AdminUserManagement";
import AdminVehicleManagement  from "../components/AdminVehicleManagement";
import AdminVehicleEditor      from "../components/AdminVehicleEditor";
import AdminPickupLocations    from "../components/AdminPickupLocations";
import AdminDelegateManager    from "../components/AdminDelegateManager";
import AdminPromoCodes         from "../components/AdminPromoCodes";
import AdminRentalSettings     from "../components/AdminRentalSettings";
import AdminPayments           from "../components/AdminPayments";
import AdminFinancials         from "../components/AdminFinancials";
import FlaggedUsersPage        from "./admin/FlaggedUsersPage";
import AdminContractorTasks    from "../components/AdminContractorTasks";
import AdminTolls              from "../components/AdminTolls";
import AdminHostPayouts              from "../components/AdminHostPayouts";
import AdminCollections              from "../components/AdminCollections";
import AdminTripCity              from "../components/AdminTripCity";
import { useAuth } from "../auth/AuthContext";

const TabPanel: React.FC<{ children?: React.ReactNode; index: number; value: number }> = ({
  children, value, index
}) => (
  <Box role="tabpanel" hidden={value !== index} sx={{ pt: 3 }}>
    {value === index && children}
  </Box>
);

const AdminPage: React.FC = () => {
  const { roles } = useAuth() as any;
  const [tab, setTab] = useState(0);

  const isDelegate = roles?.includes("DELEGATE_FINANCIAL") && !roles?.includes("ADMIN");

  if (isDelegate) {
    // Delegate financial view — simple 3 tabs
    return (
      <Box sx={{ px: { xs: 1, md: 3 }, py: 2, maxWidth: 1200, mx: "auto" }}>
        <Box sx={{ borderBottom: 1, borderColor: "divider" }}>
          <Tabs value={tab} onChange={(_, v) => setTab(v)}>
            <Tab icon={<BookOnlineIcon />} iconPosition="start" label="Bookings"   sx={{ textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem" }} />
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
    <Box sx={{ px: { xs: 1, md: 3 }, py: 2, maxWidth: 1200, mx: "auto" }}>
      <Box sx={{ borderBottom: 1, borderColor: "divider" }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable"
          scrollButtons="auto" allowScrollButtonsMobile
          sx={{ "& .MuiTab-root": { minWidth: { xs: 48, sm: 80 } } }}>
          {[
            { icon: <BookOnlineIcon />,       label: "Bookings" },
            { icon: <AssignmentIcon />,       label: "Audits" },
            { icon: <CalendarMonthIcon />,    label: "Calendar" },
            { icon: <PeopleIcon />,           label: "Users" },
            { icon: <DirectionsCarIcon />,    label: "Vehicles" },
            { icon: <AddCircleOutlineIcon />, label: "Add Vehicle" },
            { icon: <LocationOnIcon />,       label: "Locations" },
            { icon: <GroupIcon />,            label: "Delegates" },
            { icon: <LocalOfferIcon />,       label: "Promo Codes" },
            { icon: <TuneIcon />,             label: "Settings" },
            { icon: <PaymentsIcon />,         label: "Payments" },
            { icon: <BarChartIcon />,         label: "Financials" },
            { icon: <FlagIcon />,             label: "Flagged",  color: "error.main" },
            { icon: <BuildIcon />,            label: "Tasks" },
            { icon: <ReceiptLongIcon />,     label: "Tolls" },
            { icon: <ReceiptLongIcon />,     label: "Host payouts" },
            { icon: <ReceiptLongIcon />,     label: "Collections" },
            { icon: <ReceiptLongIcon />,     label: "TripCity" },
          ].map(({ icon, label, color }) => (
            <Tab key={label} icon={icon}
              iconPosition="start"
              label={<Box component="span" sx={{ display: { xs: "none", sm: "inline" } }}>{label}</Box>}
              aria-label={label}
              sx={{
                textTransform: "none", minHeight: 40, py: 0.5, fontSize: "0.78rem",
                ...(color ? { "& .MuiTab-iconWrapper": { color } } : {})
              }}
            />
          ))}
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
      <TabPanel value={tab} index={13}><AdminContractorTasks /></TabPanel>
      <TabPanel value={tab} index={14}><AdminTolls /></TabPanel>
      <TabPanel value={tab} index={15}><AdminHostPayouts /></TabPanel>
      <TabPanel value={tab} index={16}><AdminCollections /></TabPanel>
      <TabPanel value={tab} index={17}><AdminTripCity /></TabPanel>
    </Box>
  );
};

export default AdminPage;
