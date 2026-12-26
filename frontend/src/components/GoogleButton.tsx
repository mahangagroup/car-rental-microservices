import React from "react";
import { Box, Divider, Typography } from "@mui/material";
import { GoogleOAuthProvider, GoogleLogin } from "@react-oauth/google";
import { useNavigate } from "react-router-dom";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";

const CLIENT_ID: string = (import.meta as any).env?.VITE_GOOGLE_CLIENT_ID || "";

const Inner: React.FC<{ host?: boolean; redirectTo?: string }> = ({ host, redirectTo }) => {
  const { setTokens } = useAuth();
  const navigate = useNavigate();
  const [err, setErr] = React.useState<string | null>(null);

  const onSuccess = async (cred: any) => {
    setErr(null);
    try {
      const res = await api.post("/api/auth/google", { idToken: cred.credential });
      try {
        localStorage.setItem("mcr_prefill", JSON.stringify({ name: res.data.name, email: res.data.email, phone: "" }));
      } catch { /* ignore */ }
      setTokens(res.data.accessToken, res.data.refreshToken);
      if (host) {
        try {
          const h = await api.get("/api/auth/hosts/me");
          const st = h.data?.status;
          navigate(st === "APPROVED" ? "/host/dashboard" : st === "SUSPENDED" ? "/dashboard" : "/become-a-host");
        } catch {
          navigate("/become-a-host");
        }
        return;
      }
      navigate(redirectTo || "/dashboard");
    } catch (e: any) {
      setErr(e?.response?.data?.error || "Google sign-in failed. Please try again.");
    }
  };

  return (
    <Box sx={{ my: 2 }}>
      <Divider sx={{ mb: 2 }}><Typography variant="caption" color="text.secondary">or</Typography></Divider>
      <Box sx={{ display: "flex", justifyContent: "center" }}>
        <GoogleLogin onSuccess={onSuccess} onError={() => setErr("Google sign-in failed. Please try again.")}
          text="continue_with" shape="rectangular" width="320" />
      </Box>
      {err && <Typography variant="caption" color="error" display="block" textAlign="center" mt={1}>{err}</Typography>}
      <Typography variant="caption" color="text.secondary" display="block" textAlign="center" mt={1}>
        By continuing you agree to our <a href="/terms" target="_blank" rel="noreferrer">Terms</a> and{" "}
        <a href="/privacy-policy" target="_blank" rel="noreferrer">Privacy Policy</a>.
      </Typography>
    </Box>
  );
};

const GoogleButton: React.FC<{ host?: boolean; redirectTo?: string }> = (props) => {
  if (!CLIENT_ID) return null; // hidden until VITE_GOOGLE_CLIENT_ID is set
  return (
    <GoogleOAuthProvider clientId={CLIENT_ID}>
      <Inner {...props} />
    </GoogleOAuthProvider>
  );
};

export default GoogleButton;
