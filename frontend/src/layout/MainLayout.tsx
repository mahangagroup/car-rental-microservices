import React from "react";
import { AppBar, Toolbar, Typography, Button, Container, Box } from "@mui/material";
import { useAuth } from "../auth/AuthContext";
import { Link as RouterLink } from "react-router-dom";

type Props = {
  children: React.ReactNode;
  onLogout?: () => void;
  isAuthenticated: boolean;
  centered?: boolean;
};

const MainLayout: React.FC<Props> = ({ children, onLogout, isAuthenticated, centered = false }) => {
  const { roles } = useAuth();
  const isAdmin = roles?.includes("ADMIN");

  return (
    <>
      <AppBar position="static" color="primary">
        <Toolbar>
          <Typography variant="h6" sx={{ flexGrow: 1 }}>
            MCR Car Rental
          </Typography>
          <Button color="inherit" component={RouterLink} to="/">
            Home
          </Button>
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
      {centered ? (
        <Box sx={{
          display: 'flex',
          justifyContent: 'center',
          alignItems: 'center',
          minHeight: 'calc(100vh - 64px)',
          px: 2,
          backgroundColor: '#f5f5f5',
        }}>
          {children}
        </Box>
      ) : (
        <Box sx={{ py: 4 }}>
          <Container maxWidth="lg">{children}</Container>
        </Box>
      )}
    </>
  );
};

export default MainLayout;