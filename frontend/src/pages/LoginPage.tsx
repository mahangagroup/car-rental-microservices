import React, { useState } from "react";
import { Paper, TextField, Button, Typography, Stack } from "@mui/material";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useNavigate } from "react-router-dom";

const LoginPage: React.FC = () => {
  const { setTokens } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError("");
    try {
      const res = await api.post("/api/auth/login", { email, password });
      setTokens(res.data.accessToken, res.data.refreshToken);
      navigate("/vehicles");
    } catch (err: any) {
      setError(err.response?.data?.error || "Login failed");
    }
  };

  return (
    <Paper sx={{ width: "100%", maxWidth: 400, p: 4 }}>
      <Typography variant="h5" mb={2}>Sign in</Typography>
      <form onSubmit={handleSubmit}>
        <Stack spacing={2}>
          <TextField label="Email" fullWidth value={email} onChange={e => setEmail(e.target.value)} />
          <TextField label="Password" type="password" fullWidth value={password} onChange={e => setPassword(e.target.value)} />
          {error && <Typography color="error">{error}</Typography>}
          <Button type="submit" variant="contained" fullWidth>Login</Button>
        </Stack>
      </form>
    </Paper>
  );
};

export default LoginPage;