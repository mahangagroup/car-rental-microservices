import React from "react";
import { AppBar, Toolbar, Typography, Button, Container, Box } from "@mui/material";
import { useAuth } from "../auth/AuthContext";
import { Link as RouterLink } from "react-router-dom";
import { useState, useEffect } from "react";
import api from "../api/client";
import Footer from "../components/Footer";

type Props = {
  children: React.ReactNode;
  onLogout?: () => void;
  isAuthenticated: boolean;
  centered?: boolean;
};

const MainLayout: React.FC<Props> = ({ children, onLogout, isAuthenticated, centered = false }) => {
  const { roles } = useAuth();
  const isAdmin = roles?.includes("ADMIN");
  const [hostStatus, setHostStatus] = useState<string|null>(null);

  useEffect(() => {
    if (!isAuthenticated) { setHostStatus(null); return; }
    api.get("/api/auth/hosts/me")
      .then(r => setHostStatus(r.data?.status || null))
      .catch(() => setHostStatus(null));
  }, [isAuthenticated]);

  return (
    <Box sx={{ display: "flex", flexDirection: "column", minHeight: "100vh" }}>
      <AppBar position="static" color="primary">
        <Toolbar>
          <Typography variant="h6" sx={{ flexGrow: 1 }}>
            MCR Car Rental
          </Typography>
          <Button color="inherit" component={RouterLink} to="/">
            Home
          </Button>
          <Button color="inherit" component={RouterLink} to="/contact">
            Contact
          </Button>
          {hostStatus === "APPROVED" ? (
            <Button color="inherit" component={RouterLink} to="/host/dashboard"
              sx={{ fontWeight: 700, border: "1px solid rgba(255,255,255,0.5)",
                borderRadius: 2, px: 1.5, ml: 1,
                "&:hover": { backgroundColor: "rgba(255,255,255,0.15)" } }}>
              🏠 Host Dashboard
            </Button>
          ) : hostStatus === "PENDING" ? (
            <Button color="inherit" disabled
              sx={{ fontWeight: 600, borderRadius: 2, px: 1.5, ml: 1,
                opacity: 0.7, border: "1px solid rgba(255,255,255,0.3)" }}>
              ⏳ Application Pending
            </Button>
          ) : (
            <Button color="inherit" component={RouterLink} to="/become-a-host"
              sx={{ fontWeight: 700, border: "1px solid rgba(255,255,255,0.5)",
                borderRadius: 2, px: 1.5, ml: 1,
                "&:hover": { backgroundColor: "rgba(255,255,255,0.15)" } }}>
              🚗 Become a Host
            </Button>
          )}
          {isAdmin && (
            <Button color="inherit" component={RouterLink} to="/admin">
              Admin
            </Button>
          )}
          {isAuthenticated && (
            <Button color="inherit" component={RouterLink} to="/profile">
              Profile
            </Button>
          )}
          {!isAuthenticated && (
            <>
              <Button color="inherit" component={RouterLink} to="/login">
                Login
              </Button>
              <Button color="inherit" component={RouterLink} to="/register">
                Register
              </Button>
            </>
          )}
          {isAuthenticated && (
            <Button color="inherit" onClick={onLogout}>
              Logout
            </Button>
          )}
        </Toolbar>
      </AppBar>

      <Box sx={{ flex: 1 }}>
        {centered ? (
          <Box sx={{
            display: "flex",
            justifyContent: "center",
            alignItems: "center",
            minHeight: "calc(100vh - 64px - 100px)",
            px: 2,
            backgroundColor: "#f5f5f5",
          }}>
            {children}
          </Box>
        ) : (
          <Box sx={{ py: 4 }}>
            <Container maxWidth="lg">{children}</Container>
          </Box>
        )}
      </Box>

      <Footer />
    </Box>
  );
};

export default MainLayout;