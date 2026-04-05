import React, { useEffect, useState } from "react";
import {
  Box, Paper, Typography, Stack, Chip, Button,
  CircularProgress, Alert
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import ErrorIcon from "@mui/icons-material/Error";
import { useNavigate, useSearchParams } from "react-router-dom";
import api from "../api/client";

type AcceptResult = {
  email: string;
  roles: string[];
  message: string;
};

const roleColor = (role: string): "primary" | "warning" =>
  role === "DELEGATE_FINANCIAL" ? "warning" : "primary";

const AcceptInvitePage: React.FC = () => {
  const [searchParams]            = useSearchParams();
  const navigate                  = useNavigate();
  const token                     = searchParams.get("token");

  const [loading, setLoading]     = useState(true);
  const [result, setResult]       = useState<AcceptResult | null>(null);
  const [error, setError]         = useState<string | null>(null);

  useEffect(() => {
    if (!token) {
      setError("No invite token found in the link.");
      setLoading(false);
      return;
    }

    api.get(`/api/auth/delegates/accept?token=${token}`)
      .then(res => setResult(res.data))
      .catch(err => setError(err?.response?.data?.error || "Failed to accept invite."))
      .finally(() => setLoading(false));
  }, [token]);

  return (
    <Box
      sx={{
        minHeight: "100vh",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        backgroundColor: "#f5f5f5",
        px: 2,
      }}
    >
      <Paper sx={{ p: 4, maxWidth: 460, width: "100%", borderRadius: 3, textAlign: "center" }}>
        {loading && (
          <Stack spacing={2} alignItems="center">
            <CircularProgress />
            <Typography variant="body2" color="text.secondary">
              Verifying your invite...
            </Typography>
          </Stack>
        )}

        {!loading && error && (
          <Stack spacing={2} alignItems="center">
            <ErrorIcon sx={{ fontSize: 56, color: "error.main" }} />
            <Typography variant="h6" fontWeight={700} color="error.main">
              Invite Invalid
            </Typography>
            <Alert severity="error">{error}</Alert>
            <Button
              variant="outlined"
              onClick={() => navigate("/")}
              sx={{ textTransform: "none" }}
            >
              Go to Home
            </Button>
          </Stack>
        )}

        {!loading && result && (
          <Stack spacing={2} alignItems="center">
            <CheckCircleIcon sx={{ fontSize: 56, color: "success.main" }} />
            <Typography variant="h6" fontWeight={700}>
              Invite Accepted!
            </Typography>
            <Typography variant="body2" color="text.secondary">
              {result.message}
            </Typography>

            <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, width: "100%" }}>
              <Stack spacing={1}>
                <Stack direction="row" justifyContent="space-between">
                  <Typography variant="caption" color="text.secondary">Email</Typography>
                  <Typography variant="caption" fontWeight={600}>{result.email}</Typography>
                </Stack>
                <Stack direction="row" justifyContent="space-between" alignItems="center">
                  <Typography variant="caption" color="text.secondary">Access Granted</Typography>
                  <Stack direction="row" spacing={0.5}>
                    {result.roles.map(r => (
                      <Chip
                        key={r}
                        label={r.replace("DELEGATE_", "")}
                        color={roleColor(r)}
                        size="small"
                        sx={{ fontSize: "0.7rem", fontWeight: 600 }}
                      />
                    ))}
                  </Stack>
                </Stack>
              </Stack>
            </Box>

            <Stack direction="row" spacing={2} width="100%">
              <Button
                fullWidth
                variant="contained"
                onClick={() => navigate("/login")}
                sx={{ textTransform: "none", fontWeight: 600 }}
              >
                Log In
              </Button>
              <Button
                fullWidth
                variant="outlined"
                onClick={() => navigate("/register")}
                sx={{ textTransform: "none" }}
              >
                Register
              </Button>
            </Stack>
          </Stack>
        )}
      </Paper>
    </Box>
  );
};

export default AcceptInvitePage;