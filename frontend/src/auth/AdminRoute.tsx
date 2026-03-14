import React from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "./AuthContext";

export const AdminRoute: React.FC<{ children: JSX.Element }> = ({ children }) => {
  const { accessToken, roles } = useAuth();
  const isAdmin = !!accessToken && roles?.includes("ADMIN");
  return isAdmin ? children : <Navigate to="/login" replace />;
};

export default AdminRoute;
