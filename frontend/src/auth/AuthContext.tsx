import React, { createContext, useContext, useEffect, useState } from "react";
import { parseJwt } from "./jwt";


type AuthContextType = {
  accessToken: string | null;
  setTokens: (accessToken: string | null, refreshToken?: string | null) => void;
  logout: () => void;
  roles: string[];
};


const AuthContext = createContext<AuthContextType | undefined>(undefined);


export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [roles, setRoles] = useState<string[]>([]);

  useEffect(() => {
    const stored = localStorage.getItem("accessToken");
    if (stored) {
      setAccessToken(stored);
      const payload = parseJwt(stored);
      setRoles(payload?.roles ?? []);
    }
  }, []);

  const setTokens = (access: string | null, refresh?: string | null) => {
    if (access) {
      localStorage.setItem("accessToken", access);
      const payload = parseJwt(access);
      const r = payload?.roles ?? [];
      localStorage.setItem("roles", JSON.stringify(r));
      setRoles(r);
    } else {
      localStorage.removeItem("accessToken");
      localStorage.removeItem("roles");
      setRoles([]);
    }
    if (refresh !== undefined) {
      if (refresh) localStorage.setItem("refreshToken", refresh);
      else localStorage.removeItem("refreshToken");
    }
    setAccessToken(access);
  };

  const logout = () => setTokens(null, null);

  return (
    <AuthContext.Provider value={{ accessToken, setTokens, logout, roles }}>
      {children}
    </AuthContext.Provider>
  );
};


export const useAuth = () => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
};
