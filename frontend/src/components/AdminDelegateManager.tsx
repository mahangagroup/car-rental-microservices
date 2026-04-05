import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField, Chip,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Dialog, DialogTitle, DialogContent, DialogActions, Alert,
  FormControlLabel, Checkbox, CircularProgress, Divider, IconButton, Tooltip
} from "@mui/material";
import PersonAddIcon from "@mui/icons-material/PersonAdd";
import BlockIcon from "@mui/icons-material/Block";
import EmailIcon from "@mui/icons-material/Email";
import api from "../api/client";

type Delegate = {
  id: string;
  email: string;
  grantedRoles: string[];
  status: string;
  createdAt: string;
  acceptedAt?: string;
};

const roleColor = (role: string): "primary" | "warning" => {
  return role === "DELEGATE_FINANCIAL" ? "warning" : "primary";
};

const statusColor = (status: string): "success" | "warning" | "error" | "default" => {
  switch (status) {
    case "ACCEPTED": return "success";
    case "PENDING":  return "warning";
    case "REVOKED":  return "error";
    default:         return "default";
  }
};

const AdminDelegateManager: React.FC = () => {
  const [delegates, setDelegates]   = useState<Delegate[]>([]);
  const [loading, setLoading]       = useState(true);
  const [inviteOpen, setInviteOpen] = useState(false);
  const [email, setEmail]           = useState("");
  const [isManager, setIsManager]   = useState(true);
  const [isFinancial, setIsFinancial] = useState(false);
  const [inviting, setInviting]     = useState(false);
  const [inviteError, setInviteError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    fetchDelegates();
  }, []);

  const fetchDelegates = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/auth/delegates");
      setDelegates(Array.isArray(res.data) ? res.data : []);
    } finally {
      setLoading(false);
    }
  };

  const sendInvite = async () => {
    if (!email.trim()) {
      setInviteError("Email is required.");
      return;
    }
    const roles: string[] = [];
    if (isManager)  roles.push("DELEGATE_MANAGER");
    if (isFinancial) roles.push("DELEGATE_FINANCIAL");
    if (roles.length === 0) {
      setInviteError("Select at least one role.");
      return;
    }

    setInviting(true);
    setInviteError(null);
    try {
      await api.post("/api/auth/delegates/invite", { email, roles });
      setInviteOpen(false);
      setEmail("");
      setIsManager(true);
      setIsFinancial(false);
      setSuccessMsg(`Invite sent to ${email}`);
      fetchDelegates();
    } catch (err: any) {
      setInviteError(err?.response?.data?.error || "Failed to send invite.");
    } finally {
      setInviting(false);
    }
  };

  const revokeDelegate = async (id: string, delegateEmail: string) => {
    if (!window.confirm(`Revoke access for ${delegateEmail}?`)) return;
    try {
      await api.delete(`/api/auth/delegates/${id}/revoke`);
      setSuccessMsg(`Access revoked for ${delegateEmail}`);
      fetchDelegates();
    } catch {
      setSuccessMsg("Failed to revoke access.");
    }
  };

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h6" fontWeight={700}>Delegate Manager</Typography>
          <Typography variant="body2" color="text.secondary">
            Invite team members to manage bookings. Control what they can access.
          </Typography>
        </Box>
        <Button
          variant="contained"
          startIcon={<PersonAddIcon />}
          onClick={() => { setInviteOpen(true); setInviteError(null); }}
          sx={{ textTransform: "none", fontWeight: 600 }}
        >
          Invite Delegate
        </Button>
      </Stack>

      {successMsg && (
        <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMsg(null)}>
          {successMsg}
        </Alert>
      )}

      {/* Role permissions summary */}
      <Paper sx={{ p: 2, mb: 3, borderRadius: 3, backgroundColor: "grey.50" }}>
        <Typography variant="subtitle2" fontWeight={600} mb={1}>Role Permissions</Typography>
        <Stack direction={{ xs: "column", sm: "row" }} spacing={3}>
          <Box>
            <Chip label="DELEGATE_MANAGER" color="primary" size="small" sx={{ mb: 0.5 }} />
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ View all bookings
            </Typography>
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ Approve / reject bookings
            </Typography>
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ Cancel bookings
            </Typography>
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ View customer risk profiles
            </Typography>
            <Typography variant="caption" display="block" color="error.main">
              ✗ No access to financials or payouts
            </Typography>
          </Box>
          <Divider orientation="vertical" flexItem />
          <Box>
            <Chip label="DELEGATE_FINANCIAL" color="warning" size="small" sx={{ mb: 0.5 }} />
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ Everything in Delegate Manager
            </Typography>
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ View revenue and financials
            </Typography>
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ Approve Stripe payouts
            </Typography>
            <Typography variant="caption" display="block" color="text.secondary">
              ✓ View payout history
            </Typography>
          </Box>
        </Stack>
      </Paper>

      {/* Delegates table */}
      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}>
            <CircularProgress />
          </Box>
        ) : delegates.length === 0 ? (
          <Box p={4} textAlign="center">
            <Typography variant="body2" color="text.secondary">
              No delegates yet. Invite a team member to get started.
            </Typography>
          </Box>
        ) : (
          <TableContainer>
            <Table>
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Email</strong></TableCell>
                  <TableCell><strong>Roles</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell><strong>Invited</strong></TableCell>
                  <TableCell><strong>Accepted</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {delegates.map(d => (
                  <TableRow key={d.id} hover>
                    <TableCell>
                      <Stack direction="row" alignItems="center" spacing={1}>
                        <EmailIcon sx={{ fontSize: 16, color: "text.secondary" }} />
                        <Typography variant="body2">{d.email}</Typography>
                      </Stack>
                    </TableCell>
                    <TableCell>
                      <Stack direction="row" spacing={0.5} flexWrap="wrap">
                        {d.grantedRoles.map(r => (
                          <Chip
                            key={r}
                            label={r.replace("DELEGATE_", "")}
                            color={roleColor(r)}
                            size="small"
                            sx={{ fontSize: "0.7rem", fontWeight: 600 }}
                          />
                        ))}
                      </Stack>
                    </TableCell>
                    <TableCell>
                      <Chip
                        label={d.status}
                        color={statusColor(d.status)}
                        size="small"
                        sx={{ fontWeight: 600 }}
                      />
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption">
                        {new Date(d.createdAt).toLocaleDateString()}
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption">
                        {d.acceptedAt ? new Date(d.acceptedAt).toLocaleDateString() : "—"}
                      </Typography>
                    </TableCell>
                    <TableCell align="right">
                      {d.status !== "REVOKED" && (
                        <Tooltip title="Revoke access">
                          <IconButton
                            size="small"
                            color="error"
                            onClick={() => revokeDelegate(d.id, d.email)}
                          >
                            <BlockIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      )}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      {/* Invite Dialog */}
      <Dialog open={inviteOpen} onClose={() => setInviteOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Invite Delegate</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <TextField
              label="Email Address"
              type="email"
              value={email}
              onChange={e => setEmail(e.target.value)}
              fullWidth
              autoFocus
            />
            <Box>
              <Typography variant="subtitle2" mb={1}>Grant Roles</Typography>
              <FormControlLabel
                control={
                  <Checkbox
                    checked={isManager}
                    onChange={e => setIsManager(e.target.checked)}
                  />
                }
                label={
                  <Box>
                    <Typography variant="body2" fontWeight={600}>Delegate Manager</Typography>
                    <Typography variant="caption" color="text.secondary">
                      View & manage bookings, view risk profiles
                    </Typography>
                  </Box>
                }
              />
              <FormControlLabel
                control={
                  <Checkbox
                    checked={isFinancial}
                    onChange={e => setIsFinancial(e.target.checked)}
                  />
                }
                label={
                  <Box>
                    <Typography variant="body2" fontWeight={600}>Financial Access</Typography>
                    <Typography variant="caption" color="text.secondary">
                      View financials, approve Stripe payouts
                    </Typography>
                  </Box>
                }
              />
            </Box>
            {inviteError && <Alert severity="error">{inviteError}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setInviteOpen(false)} sx={{ textTransform: "none" }}>
            Cancel
          </Button>
          <Button
            variant="contained"
            onClick={sendInvite}
            disabled={inviting}
            sx={{ textTransform: "none", fontWeight: 600 }}
          >
            {inviting ? <CircularProgress size={20} color="inherit" /> : "Send Invite"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminDelegateManager;