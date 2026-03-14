import React from "react";
import { Routes, Route, Navigate, useLocation } from "react-router-dom";
import { ThemeProvider, CssBaseline } from "@mui/material";
import theme from "./theme";
import MainLayout from "./layout/MainLayout";
import { AuthProvider, useAuth } from "./auth/AuthContext";
import LoginPage from "./pages/LoginPage";
import RegisterPage from "./pages/RegisterPage";
import VehiclesPage from "./pages/VehiclesPage";
import AdminPage from "./pages/AdminPage";
import { AdminRoute } from "./auth/AdminRoute";

const AppRoutes: React.FC = () => {
  const { accessToken, logout } = useAuth();
  const isAuth = !!accessToken;
  const location = useLocation();

  const isCentered = ['/login', '/register'].includes(location.pathname);

  return (
    <MainLayout isAuthenticated={isAuth} onLogout={logout} centered={isCentered}>
      <Routes>
        <Route path="/" element={<VehiclesPage />} />
        <Route path="/vehicles" element={<VehiclesPage />} />
        <Route path="/login" element={isAuth ? <Navigate to="/vehicles" /> : <LoginPage />} />
        <Route path="/register" element={isAuth ? <Navigate to="/vehicles" /> : <RegisterPage />} />
        <Route path="/admin" element={<AdminRoute><AdminPage /></AdminRoute>} />
        <Route path="*" element={<Navigate to="/" />} />
      </Routes>
    </MainLayout>
  );
};

const App: React.FC = () => {
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </ThemeProvider>
  );
};

export default App;