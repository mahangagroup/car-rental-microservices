import React, { useEffect, useState } from "react";
import {
  Box, Typography, Table, TableHead, TableRow, TableCell, TableBody,
  Chip, IconButton, Button, Dialog, DialogTitle, DialogContent,
  DialogActions, TextField, Stack, Alert, Tooltip, Paper
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import CancelIcon from "@mui/icons-material/Cancel";
import EditIcon from "@mui/icons-material/Edit";
import api from "../../api/client";

const statusColor = (s: string) =>
  s === "APPROVED" ? "success" : s === "PENDING" ? "warning" : "error";

const AdminHosts: React.FC = () => {
  const [hosts, setHosts]       = useState<any[]>([]);
  const [loading, setLoading]   = useState(true);
  const [editHost, setEditHost] = useState<any>(null);
  const [notes, setNotes]       = useState("");
  const [commission, setCommission] = useState("");
  const [success, setSuccess]   = useState<string|null>(null);
  const [error, setError]       = useState<string|null>(null);
  const [filter, setFilter]     = useState("ALL");

  const fetchHosts = async () => {
    setLoading(true);
    try {
      const r = await api.get("/api/auth/admin/hosts");
      setHosts(Array.isArray(r.data) ? r.data : []);
    } catch { setError("Failed to load hosts."); }
    finally { setLoading(false); }
  };

  useEffect(() => { fetchHosts(); }, []);

  const updateHost = async (id: string, body: any) => {
    try {
      await api.patch(`/api/auth/admin/hosts/${id}`, body);
      setSuccess("Host updated successfully.");
      fetchHosts();
    } catch { setError("Failed to update host."); }
  };

  const filtered = filter === "ALL" ? hosts : hosts.filter(h => h.status === filter);

  return (
    <Box>
      {success && <Alert severity="success" onClose={() => setSuccess(null)} sx={{ mb: 2 }}>{success}</Alert>}
      {error   && <Alert severity="error"   onClose={() => setError(null)}   sx={{ mb: 2 }}>{error}</Alert>}

      <Stack direction="row" spacing={1} mb={2} flexWrap="wrap">
        {["ALL","PENDING","APPROVED","SUSPENDED"].map(s => (
          <Chip key={s} label={s} onClick={() => setFilter(s)}
            color={filter === s ? "primary" : "default"} variant={filter === s ? "filled" : "outlined"}
            sx={{ cursor: "pointer", fontWeight: 600 }}/>
        ))}
        <Chip label={`${hosts.filter(h=>h.status==="PENDING").length} Pending`}
          color="warning" size="small" sx={{ ml: "auto" }}/>
      </Stack>

      <Paper variant="outlined" sx={{ borderRadius: 2, overflow: "hidden" }}>
        <Table size="small">
          <TableHead sx={{ backgroundColor: "grey.50" }}>
            <TableRow>
              <TableCell><strong>Business</strong></TableCell>
              <TableCell><strong>Contact</strong></TableCell>
              <TableCell><strong>Location</strong></TableCell>
              <TableCell><strong>Commission</strong></TableCell>
              <TableCell><strong>Status</strong></TableCell>
              <TableCell><strong>Applied</strong></TableCell>
              <TableCell align="right"><strong>Actions</strong></TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {filtered.map(h => (
              <TableRow key={h.id} hover>
                <TableCell>
                  <Typography variant="body2" fontWeight={700}>{h.businessName || "—"}</Typography>
                  <Typography variant="caption" color="text.secondary">{h.email}</Typography>
                </TableCell>
                <TableCell>
                  <Typography variant="body2">{h.contactName}</Typography>
                  <Typography variant="caption" color="text.secondary">{h.phone}</Typography>
                </TableCell>
                <TableCell>
                  <Typography variant="body2">{h.city}, {h.state}</Typography>
                  <Typography variant="caption" color="text.secondary">{h.address}</Typography>
                </TableCell>
                <TableCell>
                  <Typography variant="body2" fontWeight={700}>{h.commissionRate}%</Typography>
                </TableCell>
                <TableCell>
                  <Chip label={h.status} size="small" color={statusColor(h.status)}
                    sx={{ fontWeight: 600, fontSize: "0.7rem" }}/>
                </TableCell>
                <TableCell>
                  <Typography variant="caption">
                    {h.createdAt ? new Date(h.createdAt).toLocaleDateString() : "—"}
                  </Typography>
                </TableCell>
                <TableCell align="right">
                  <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                    {h.status === "PENDING" && (<>
                      <Tooltip title="Approve">
                        <IconButton size="small" color="success"
                          onClick={() => updateHost(h.id, { status: "APPROVED" })}>
                          <CheckCircleIcon fontSize="small"/>
                        </IconButton>
                      </Tooltip>
                      <Tooltip title="Reject">
                        <IconButton size="small" color="error"
                          onClick={() => updateHost(h.id, { status: "SUSPENDED" })}>
                          <CancelIcon fontSize="small"/>
                        </IconButton>
                      </Tooltip>
                    </>)}
                    {h.status === "APPROVED" && (
                      <Tooltip title="Suspend">
                        <IconButton size="small" color="warning"
                          onClick={() => updateHost(h.id, { status: "SUSPENDED" })}>
                          <CancelIcon fontSize="small"/>
                        </IconButton>
                      </Tooltip>
                    )}
                    {h.status === "SUSPENDED" && (
                      <Tooltip title="Reinstate">
                        <IconButton size="small" color="success"
                          onClick={() => updateHost(h.id, { status: "APPROVED" })}>
                          <CheckCircleIcon fontSize="small"/>
                        </IconButton>
                      </Tooltip>
                    )}
                    <Tooltip title="Edit commission & notes">
                      <IconButton size="small" color="primary"
                        onClick={() => { setEditHost(h); setNotes(h.notes || ""); setCommission(String(h.commissionRate)); }}>
                        <EditIcon fontSize="small"/>
                      </IconButton>
                    </Tooltip>
                  </Stack>
                </TableCell>
              </TableRow>
            ))}
            {filtered.length === 0 && (
              <TableRow>
                <TableCell colSpan={7} align="center">
                  <Typography variant="body2" color="text.secondary" py={3}>
                    {loading ? "Loading..." : "No hosts found."}
                  </Typography>
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
      </Paper>

      {/* Edit Dialog */}
      {editHost && (
        <Dialog open onClose={() => setEditHost(null)} maxWidth="sm" fullWidth>
          <DialogTitle>Edit Host — {editHost.businessName}</DialogTitle>
          <DialogContent>
            <Stack spacing={2} mt={1}>
              <TextField label="Commission Rate (%)" type="number" value={commission}
                onChange={e => setCommission(e.target.value)}
                helperText="MCR takes this % of each booking on this host's vehicles"/>
              <TextField label="Admin Notes" multiline rows={3} value={notes}
                onChange={e => setNotes(e.target.value)}
                placeholder="Internal notes about this host..."/>
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setEditHost(null)} sx={{ textTransform: "none" }}>Cancel</Button>
            <Button variant="contained" sx={{ textTransform: "none" }}
              onClick={async () => {
                await updateHost(editHost.id, { commissionRate: parseFloat(commission), notes });
                setEditHost(null);
              }}>Save</Button>
          </DialogActions>
        </Dialog>
      )}
    </Box>
  );
};

export default AdminHosts;
