import React, { createContext, useContext, useEffect, useState } from "react";
import { parseJwt } from "./jwt";

type AuthContextType = {
  accessToken: string | null;
  userId: string | null;
  email: string | null;
  roles: string[];
  riskBucket: string | null;
  depositAmount: number;
  bookingRestricted: boolean;
  setTokens: (accessToken: string | null, refreshToken?: string | null) => void;
  logout: () => void;
};

const AuthContext = createContext<AuthContextType | undefined>(undefined);

function extractClaims(token: string | null) {
  if (!token) return {
    userId: null, email: null, roles: [],
    riskBucket: null, depositAmount: 100, bookingRestricted: false,
  };
  const payload = parseJwt(token);
  return {
    userId:            payload?.userId    ?? payload?.sub ?? null,
    email:             payload?.email     ?? null,
    roles:             payload?.roles     ?? [],
    riskBucket:        payload?.riskBucket        ?? null,
    depositAmount:     payload?.depositAmount      ?? 100,
    bookingRestricted: payload?.bookingRestricted  ?? false,
  };
}

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const stored = localStorage.getItem("accessToken");
  const initial = extractClaims(stored);

  const [accessToken,        setAccessToken]        = useState<string | null>(stored);
  const [userId,             setUserId]             = useState<string | null>(initial.userId);
  const [email,              setEmail]              = useState<string | null>(initial.email);
  const [roles,              setRoles]              = useState<string[]>(initial.roles);
  const [riskBucket,         setRiskBucket]         = useState<string | null>(initial.riskBucket);
  const [depositAmount,      setDepositAmount]      = useState<number>(initial.depositAmount);
  const [bookingRestricted,  setBookingRestricted]  = useState<boolean>(initial.bookingRestricted);

  const setTokens = (access: string | null, refresh?: string | null) => {
    if (access) {
      localStorage.setItem("accessToken", access);
      const claims = extractClaims(access);
      setUserId(claims.userId);
      setEmail(claims.email);
      setRoles(claims.roles);
      setRiskBucket(claims.riskBucket);
      setDepositAmount(claims.depositAmount);
      setBookingRestricted(claims.bookingRestricted);
      localStorage.setItem("roles", JSON.stringify(claims.roles));
    } else {
      localStorage.removeItem("accessToken");
      localStorage.removeItem("roles");
      setUserId(null);
      setEmail(null);
      setRoles([]);
      setRiskBucket(null);
      setDepositAmount(100);
      setBookingRestricted(false);
    }

    if (refresh !== undefined) {
      if (refresh) localStorage.setItem("refreshToken", refresh);
      else localStorage.removeItem("refreshToken");
    }

    setAccessToken(access);
  };

  const logout = () => setTokens(null, null);

  return (
    <AuthContext.Provider value={{
      accessToken, userId, email, roles,
      riskBucket, depositAmount, bookingRestricted,
      setTokens, logout,
    }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
};