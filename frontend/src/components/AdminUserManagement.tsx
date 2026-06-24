import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField, Chip,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Dialog, DialogTitle, DialogContent, DialogActions, Alert,
  CircularProgress, IconButton, Tooltip, FormControlLabel,
  Checkbox, Avatar, InputAdornment
} from "@mui/material";
import SearchIcon        from "@mui/icons-material/Search";
import DeleteIcon        from "@mui/icons-material/Delete";
import ManageAccountsIcon from "@mui/icons-material/ManageAccounts";
import ShieldIcon        from "@mui/icons-material/Shield";
import CheckCircleIcon   from "@mui/icons-material/CheckCircle";
import api from "../api/client";

type User = {
  id: string;
  email: string;
  name: string;
  phone: string;
  roles: string[];
  riskBucket: string;
  depositAmount: number;
  bookingRestricted: boolean;
  flagged: boolean;
  emailVerified: boolean;
  createdAt: string;
};

const ALL_ROLES = [
  { key: "CUSTOMER",           label: "Customer",           color: "default"   as const, desc: "Standard rental customer" },
  { key: "ADMIN",              label: "Admin",              color: "warning"   as const, desc: "Full platform access" },
  { key: "DELEGATE_MANAGER",   label: "Delegate Manager",   color: "primary"   as const, desc: "Manage bookings, view risk profiles" },
  { key: "DELEGATE_FINANCIAL", label: "Delegate Financial", color: "secondary" as const, desc: "Manage bookings + financials and payouts" },
];

const riskColor = (b: string): "success" | "warning" | "error" => {
  if (b === "LOW")    return "success";
  if (b === "MEDIUM") return "warning";
  return "error";
};

const AdminUserManagement: React.FC = () => {
  const [users, setUsers]           = useState<User[]>([]);
  const [filtered, setFiltered]     = useState<User[]>([]);
  const [search, setSearch]         = useState("");
  const [loading, setLoading]       = useState(true);
  const [error, setError]           = useState<string | null>(null);
  const [success, setSuccess]       = useState<string | null>(null);

  // Role edit
  const [roleUser, setRoleUser]     = useState<User | null>(null);
  const [roleOpen, setRoleOpen]     = useState(false);
  const [editRoles, setEditRoles]   = useState<string[]>([]);
  const [roleSaving, setRoleSaving] = useState(false);

  // Delete
  const [deleteUser, setDeleteUser] = useState<User | null>(null);
  const [deleting, setDeleting]     = useState(false);

  useEffect(() => { fetchUsers(); }, []);

  useEffect(() => {
    const q = search.toLowerCase();
    setFiltered(
      q ? users.filter(u =>
        u.email?.toLowerCase().includes(q) ||
        u.name?.toLowerCase().includes(q) ||
        u.roles?.some(r => r.toLowerCase().includes(q))
      ) : users
    );
  }, [search, users]);

  const fetchUsers = async () => {
    setLoading(true);
    try {
      const res = await api.get("/api/auth/admin/users");
      setUsers(Array.isArray(res.data) ? res.data : []);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to load users.");
    } finally { setLoading(false); }
  };

  const openRoles = (u: User) => {
    setRoleUser(u);
    setEditRoles([...(u.roles ?? [])]);
    setRoleOpen(true);
  };

  const toggleRole = (role: string) => {
    setEditRoles(prev =>
      prev.includes(role) ? prev.filter(r => r !== role) : [...prev, role]
    );
  };

  const saveRoles = async () => {
    if (!roleUser) return;
    setRoleSaving(true);
    try {
      await api.put(`/api/auth/admin/users/${roleUser.id}/roles`, { roles: editRoles });
      setUsers(prev => prev.map(u => u.id === roleUser.id ? { ...u, roles: editRoles } : u));
      setRoleOpen(false);
      setSuccess(`Roles updated for ${roleUser.email}`);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to update roles.");
    } finally { setRoleSaving(false); }
  };

  const handleDelete = async () => {
    if (!deleteUser) return;
    setDeleting(true);
    try {
      await api.delete(`/api/auth/admin/users/${deleteUser.id}`);
      setUsers(prev => prev.filter(u => u.id !== deleteUser.id));
      setDeleteUser(null);
      setSuccess(`User ${deleteUser.email} deleted.`);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to delete user.");
    } finally { setDeleting(false); }
  };

  const toggleRestriction = async (u: User) => {
    try {
      await api.patch(`/api/auth/admin/users/${u.id}/restriction`, {
        bookingRestricted: !u.bookingRestricted
      });
      setUsers(prev => prev.map(x =>
        x.id === u.id ? { ...x, bookingRestricted: !x.bookingRestricted } : x
      ));
      setSuccess(`Booking ${u.bookingRestricted ? "unrestricted" : "restricted"} for ${u.email}`);
    } catch { setError("Failed to update restriction."); }
  };

  const toggleFlag = async (u: any) => {
    try {
      await api.patch(`/api/auth/admin/users/${u.id}/flag`, { flagged: !u.flagged, bookingRestricted: !u.flagged });
      setUsers(prev => prev.map(x => x.id === u.id ? { ...x, flagged: !x.flagged, bookingRestricted: !x.flagged } : x));
      setSuccess(`User ${u.email} ${u.flagged ? "unflagged" : "flagged and restricted"}`);
    } catch { setError("Failed to update flag."); }
  };

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h6" fontWeight={700}>User Management</Typography>
          <Typography variant="body2" color="text.secondary">
            Manage user accounts, roles, and access permissions.
          </Typography>
        </Box>
        <Button size="small" variant="outlined" onClick={fetchUsers} sx={{ textTransform: "none" }}>
          Refresh
        </Button>
      </Stack>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Search */}
      <TextField fullWidth size="small" placeholder="Search by email, name, or role..."
        value={search} onChange={e => setSearch(e.target.value)} sx={{ mb: 2 }}
        InputProps={{ startAdornment: <InputAdornment position="start"><SearchIcon fontSize="small" /></InputAdornment> }}
      />

      {/* Stats */}
      <Stack direction="row" spacing={2} mb={2} flexWrap="wrap">
        {[
          { label: "Total Users",      value: users.length },
          { label: "Admins",           value: users.filter(u => u.roles?.includes("ADMIN")).length },
          { label: "Restricted",       value: users.filter(u => u.bookingRestricted).length },
          { label: "Unverified Email", value: users.filter(u => !u.emailVerified).length },
        ].map(s => (
          <Paper key={s.label} sx={{ px: 2, py: 1, borderRadius: 2 }}>
            <Typography variant="h6" fontWeight={700}>{s.value}</Typography>
            <Typography variant="caption" color="text.secondary">{s.label}</Typography>
          </Paper>
        ))}
      </Stack>

      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {loading ? (
          <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>User</strong></TableCell>
                  <TableCell><strong>Roles</strong></TableCell>
                  <TableCell><strong>Risk</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell><strong>Joined</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {filtered.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={6} align="center" sx={{ py: 4 }}>
                      <Typography variant="body2" color="text.secondary">No users found.</Typography>
                    </TableCell>
                  </TableRow>
                ) : filtered.map(u => (
                  <TableRow key={u.id} hover>
                    <TableCell>
                      <Stack direction="row" spacing={1.5} alignItems="center">
                        <Avatar sx={{ width: 32, height: 32, bgcolor: "primary.main", fontSize: 13 }}>
                          {(u.name || u.email || "?")[0].toUpperCase()}
                        </Avatar>
                        <Box>
                          <Typography variant="body2" fontWeight={600}>{u.name || "—"}</Typography>
                          <Typography variant="caption" color="text.secondary">{u.email}</Typography>
                          {u.phone && (
                            <Typography variant="caption" color="text.secondary" display="block">
                              {u.phone}
                            </Typography>
                          )}
                          {!u.emailVerified && (
                            <Chip label="Unverified" size="small" color="warning"
                              sx={{ mt: 0.25, fontSize: "0.6rem", height: 16 }} />
                          )}
                        </Box>
                      </Stack>
                    </TableCell>
                    <TableCell>
                      <Stack direction="row" spacing={0.5} flexWrap="wrap">
                        {(u.roles ?? []).map(r => (
                          <Chip key={r} label={r.replace("DELEGATE_", "")} size="small"
                            color={r === "ADMIN" ? "warning" : r.startsWith("DELEGATE") ? "primary" : "default"}
                            sx={{ fontSize: "0.65rem", fontWeight: 600 }} />
                        ))}
                      </Stack>
                    </TableCell>
                    <TableCell>
                      {u.riskBucket ? (
                        <Stack spacing={0.25}>
                          <Chip label={u.riskBucket} size="small" color={riskColor(u.riskBucket)}
                            sx={{ fontSize: "0.65rem", fontWeight: 600, width: "fit-content" }} />
                          <Typography variant="caption" color="text.secondary">
                            ${u.depositAmount?.toFixed(0)} dep
                          </Typography>
                        </Stack>
                      ) : "—"}
                    </TableCell>
                    <TableCell>
                      <Stack spacing={0.5}>
                        <Chip
                          label={u.bookingRestricted ? "Restricted" : "Active"}
                          size="small"
                          color={u.bookingRestricted ? "error" : "success"}
                          sx={{ fontSize: "0.65rem", fontWeight: 600, cursor: "pointer" }}
                          onClick={() => toggleRestriction(u)}
                        />
                        {u.flagged && (
                          <Chip label="🚩 Flagged" size="small" color="warning"
                            sx={{ fontSize: "0.65rem", fontWeight: 600, cursor: "pointer" }}
                            onClick={() => toggleFlag(u)} />
                        )}
                        {!u.flagged && (
                          <Chip label="Flag" size="small" variant="outlined"
                            sx={{ fontSize: "0.65rem", cursor: "pointer", color: "text.secondary" }}
                            onClick={() => toggleFlag(u)} />
                        )}
                      </Stack>
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption" color="text.secondary">
                        {u.createdAt ? new Date(u.createdAt).toLocaleDateString() : "—"}
                      </Typography>
                    </TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                        {!u.emailVerified && (
                          <Tooltip title="Verify email">
                            <IconButton size="small" color="success"
                              onClick={async () => {
                                try {
                                  await api.post("/api/auth/admin/verify-email", { userId: u.id });
                                  fetchUsers();
                                } catch (e) {
                                  console.error("Verify failed", e);
                                }
                              }}>
                              <CheckCircleIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        )}
                        <Tooltip title="Manage roles">
                          <IconButton size="small" color="primary" onClick={() => openRoles(u)}>
                            <ManageAccountsIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                        <Tooltip title="Delete user">
                          <IconButton size="small" color="error" onClick={() => setDeleteUser(u)}>
                            <DeleteIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      </Stack>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      {/* Role Edit Dialog */}
      <Dialog open={roleOpen} onClose={() => setRoleOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>
          <Stack direction="row" alignItems="center" spacing={1}>
            <ShieldIcon color="primary" />
            <Typography fontWeight={700}>Manage Roles — {roleUser?.name || roleUser?.email}</Typography>
          </Stack>
        </DialogTitle>
        <DialogContent>
          <Stack spacing={1} mt={0.5}>
            {ALL_ROLES.map(r => (
              <Box key={r.key} sx={{ p: 1.5, borderRadius: 2, border: "1px solid",
                borderColor: editRoles.includes(r.key) ? "primary.main" : "divider",
                backgroundColor: editRoles.includes(r.key) ? "primary.50" : "transparent" }}>
                <FormControlLabel
                  control={<Checkbox checked={editRoles.includes(r.key)} onChange={() => toggleRole(r.key)} />}
                  label={
                    <Box>
                      <Chip label={r.label} size="small" color={r.color}
                        sx={{ fontWeight: 700, fontSize: "0.7rem", mb: 0.25 }} />
                      <Typography variant="caption" color="text.secondary" display="block">{r.desc}</Typography>
                    </Box>
                  }
                />
              </Box>
            ))}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setRoleOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" onClick={saveRoles} disabled={roleSaving}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            {roleSaving ? <CircularProgress size={20} color="inherit" /> : "Save Roles"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Delete Dialog */}
      <Dialog open={!!deleteUser} onClose={() => setDeleteUser(null)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Delete User</DialogTitle>
        <DialogContent>
          <Alert severity="error" sx={{ mb: 1.5 }}>
            This permanently deletes the account and all associated data. Cannot be undone.
          </Alert>
          <Typography variant="body2">
            Delete user <strong>{deleteUser?.name || deleteUser?.email}</strong>?
          </Typography>
          <Typography variant="caption" color="text.secondary">{deleteUser?.email}</Typography>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDeleteUser(null)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="error" onClick={handleDelete} disabled={deleting}
            sx={{ textTransform: "none" }}>
            {deleting ? <CircularProgress size={20} color="inherit" /> : "Delete User"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminUserManagement;
