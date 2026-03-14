import React from "react";
import AdminVehicleForm from "../admin/AdminVehicleForm";
import { Box, Typography } from "@mui/material";

const AdminPage: React.FC = () => {
  return (
    <Box>
      <Typography variant="h5" mb={2}>Admin Dashboard</Typography>
      <AdminVehicleForm onCreated={() => window.location.reload()} />
    </Box>
  );
};

export default AdminPage;
