import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Grid,
  Table, TableBody, TableCell, TableHead, TableRow,
  TableContainer, Dialog, DialogTitle, DialogContent,
  DialogActions, TextField, Select, MenuItem, FormControl,
  InputLabel, Alert, CircularProgress, IconButton, Tooltip,
  Divider
} from "@mui/material";
import AddIcon     from "@mui/icons-material/Add";
import FlagIcon    from "@mui/icons-material/Flag";
import CheckIcon   from "@mui/icons-material/Check";
import DeleteIcon  from "@mui/icons-material/Delete";
import EditIcon    from "@mui/icons-material/Edit";
import RefreshIcon from "@mui/icons-material/Refresh";
import axios       from "axios";
import dayjs       from "dayjs";

type FlaggedUser = {
  id: string; userId?: string; email: string; phone?: string; name: string;
  flagType: string; severity: string; reason: string; notes?: string;
  bookingBlocked: boolean; status: string; reportedAt: string;
  reportedByName?: string; incidentDate?: string; incidentLocation?: string;
  vehicleDescription?: string; policeReportNumber?: string;
  evidenceUrl?: string; damageAmount?: number; source?: string;
};

const FLAG_TYPES = [
  "FRAUD","DAMAGE","THEFT","VIOLENCE","NO_SHOW",
  "DUI","TRAFFIC_VIOLATION","BANNED","REPORTED","OTHER"
];

const SEVERITY_COLOR: Record<string, string> = {
  LOW: "#f57c00", MEDIUM: "#e65100", HIGH: "#d32f2f", CRITICAL: "#7b1fa2"
};

const FlaggedUsersPage: React.FC = () => {
  const [flags,    setFlags]    = useState<FlaggedUser[]>([]);
  const [loading,  setLoading]  = useState(true);
  const [error,    setError]    = useState<string | null>(null);
  const [success,  setSuccess]  = useState<string | null>(null);
  const [dialog,   setDialog]   = useState(false);
  const [filter,   setFilter]   = useState("ACTIVE");
  const [saving,   setSaving]   = useState(false);

  // Form fields
  const [name,         setName]         = useState("");
  const [email,        setEmail]        = useState("");
  const [phone,        setPhone]        = useState("");
  const [dlNumber,     setDlNumber]     = useState("");
  const [flagType,     setFlagType]     = useState("DAMAGE");
  const [severity,     setSeverity]     = useState("HIGH");
  const [reason,       setReason]       = useState("");
  const [notes,        setNotes]        = useState("");
  const [incidentDate, setIncidentDate] = useState("");
  const [incidentLoc,  setIncidentLoc]  = useState("");
  const [vehicleDesc,  setVehicleDesc]  = useState("");
  const [policeReport, setPoliceReport] = useState("");
  const [evidenceUrl,  setEvidenceUrl]  = useState("");
  const [damageAmt,    setDamageAmt]    = useState("");
  const [bookingBlocked, setBookingBlocked] = useState(true);
  const [source,       setSource]       = useState("INTERNAL");
  const [evidenceFile, setEvidenceFile] = useState<File | null>(null);
  const [uploading,    setUploading]    = useState(false);
  const [editingId,    setEditingId]    = useState<string | null>(null);

  const token   = localStorage.getItem("accessToken");
  const headers = { Authorization: `Bearer ${token}` };

  const fetchFlags = async () => {
    setLoading(true);
    try {
      const res = await axios.get(
        filter === "ALL" ? "/api/auth/flagged-users" : `/api/auth/flagged-users?status=${filter}`,
        { headers }
      );
      setFlags(res.data || []);
    } catch { setError("Failed to load flagged users"); }
    finally { setLoading(false); }
  };

  useEffect(() => { fetchFlags(); }, [filter]);

  const openAdd = () => {
    setName(""); setEmail(""); setPhone(""); setDlNumber("");
    setFlagType("DAMAGE"); setSeverity("HIGH"); setReason(""); setNotes("");
    setIncidentDate(""); setIncidentLoc(""); setVehicleDesc("");
    setPoliceReport(""); setEvidenceUrl(""); setDamageAmt("");
    setBookingBlocked(true); setSource("INTERNAL");
    setError(null); setDialog(true);
  };

  const openEdit = (flag: FlaggedUser) => {
    setEditingId(flag.id);
    setName(flag.name || ""); setEmail(flag.email || "");
    setPhone(flag.phone || ""); setDlNumber(flag.dlNumber || "");
    setFlagType(flag.flagType || "DAMAGE"); setSeverity(flag.severity || "HIGH");
    setReason(flag.reason || ""); setNotes(flag.notes || "");
    setIncidentDate(flag.incidentDate ? flag.incidentDate.split("T")[0] : "");
    setIncidentLoc(flag.incidentLocation || ""); setVehicleDesc(flag.vehicleDescription || "");
    setPoliceReport(flag.policeReportNumber || ""); setEvidenceUrl(flag.evidenceUrl || "");
    setDamageAmt(flag.damageAmount ? String(flag.damageAmount) : "");
    setBookingBlocked(flag.bookingBlocked); setSource(flag.source || "INTERNAL");
    setEvidenceFile(null); setError(null); setEditingId(null); setDialog(true);
  };

  const save = async () => {
    if (!name || !reason) { setError("Name and reason required"); return; }
    setSaving(true); setError(null);
    try {
      // Upload evidence file first if provided
      let finalEvidenceUrl = evidenceUrl;
      if (evidenceFile) {
        setUploading(true);
        const fd = new FormData();
        fd.append("file", evidenceFile);
        const uploadRes = await axios.post("/api/uploads/evidence", fd, {
          headers: { ...headers, "Content-Type": "multipart/form-data" }
        });
        finalEvidenceUrl = uploadRes.data.url;
        setUploading(false);
      }
      if (editingId) {
        await axios.patch(`/api/auth/flagged-users/${editingId}`, {
          name, email, phone, dlNumber, flagType, severity, reason, notes,
          bookingBlocked, source,
          incidentDate: incidentDate ? new Date(incidentDate).toISOString() : undefined,
          incidentLocation: incidentLoc, vehicleDescription: vehicleDesc,
          policeReportNumber: policeReport, evidenceUrl: finalEvidenceUrl,
          damageAmount: damageAmt ? parseFloat(damageAmt) : 0,
        }, { headers });
        setDialog(false);
        setSuccess("Flag updated successfully");
        fetchFlags();
        return;
      }
      await axios.post("/api/auth/flagged-users", {
        name, email, phone, dlNumber, flagType, severity, reason, notes,
        bookingBlocked, source,
        incidentDate: incidentDate ? new Date(incidentDate).toISOString() : undefined,
        incidentLocation: incidentLoc, vehicleDescription: vehicleDesc,
        policeReportNumber: policeReport, evidenceUrl: finalEvidenceUrl,
        damageAmount: damageAmt ? parseFloat(damageAmt) : 0,
      }, { headers });
      setDialog(false);
      setSuccess("Flag created — user has been blocked from booking");
      fetchFlags();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to create flag");
    } finally { setSaving(false); }
  };

  const resolve = async (id: string) => {
    try {
      await axios.patch(`/api/auth/flagged-users/${id}/resolve`,
        { notes: "Resolved by admin" }, { headers });
      setSuccess("Flag resolved — booking restriction lifted if no other active flags");
      fetchFlags();
    } catch { setError("Failed to resolve flag"); }
  };

  const deleteFlagg = async (id: string) => {
    if (!window.confirm("Delete this flag record permanently?")) return;
    try {
      await axios.delete(`/api/auth/flagged-users/${id}`, { headers });
      fetchFlags();
    } catch { setError("Failed to delete"); }
  };

  const activeCritical = flags.filter(f => f.severity === "CRITICAL" && f.status === "ACTIVE").length;
  const activeHigh     = flags.filter(f => f.severity === "HIGH"     && f.status === "ACTIVE").length;

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Stack direction="row" alignItems="center" spacing={1}>
            <FlagIcon color="error" />
            <Typography variant="h5" fontWeight={700}>Flagged Users</Typography>
          </Stack>
          <Typography variant="caption" color="text.secondary">
            Blocked, reported, and flagged individuals
          </Typography>
        </Box>
        <Stack direction="row" spacing={1}>
          <IconButton onClick={fetchFlags} size="small"><RefreshIcon /></IconButton>
          <Button variant="contained" color="error" startIcon={<AddIcon />} onClick={openAdd}
            sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
            Flag User
          </Button>
        </Stack>
      </Stack>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Stats */}
      <Grid container spacing={2} mb={3}>
        {[
          { label: "Total Flags",  value: flags.length,                             color: "#333" },
          { label: "Critical",     value: activeCritical, color: "#7b1fa2", urgent: activeCritical > 0 },
          { label: "High",         value: activeHigh,     color: "#d32f2f", urgent: activeHigh > 0 },
          { label: "Booking Blocked", value: flags.filter(f => f.bookingBlocked && f.status === "ACTIVE").length, color: "#c62828" },
          { label: "Resolved",     value: flags.filter(f => f.status === "RESOLVED").length, color: "#2e7d32" },
        ].map(s => (
          <Grid item xs={6} sm key={s.label}>
            <Paper sx={{ p: 2, borderRadius: 2, textAlign: "center",
              border: s.urgent ? "2px solid" : "1px solid",
              borderColor: s.urgent ? s.color : "divider" }}>
              <Typography variant="h5" fontWeight={800} sx={{ color: s.color }}>{s.value}</Typography>
              <Typography variant="caption" color="text.secondary">{s.label}</Typography>
            </Paper>
          </Grid>
        ))}
      </Grid>

      {/* Filter */}
      <Stack direction="row" spacing={1} mb={2}>
        {["ACTIVE","RESOLVED","UNDER_REVIEW","ALL"].map(s => (
          <Chip key={s} label={s} onClick={() => setFilter(s)}
            color={filter === s ? "error" : "default"}
            variant={filter === s ? "filled" : "outlined"}
            size="small" sx={{ cursor: "pointer", fontWeight: filter === s ? 700 : 400 }} />
        ))}
      </Stack>

      {loading ? (
        <Box display="flex" justifyContent="center" p={4}><CircularProgress /></Box>
      ) : (
        <TableContainer component={Paper} sx={{ borderRadius: 3 }}>
          <Table>
            <TableHead sx={{ backgroundColor: "grey.50" }}>
              <TableRow>
                <TableCell><strong>Person</strong></TableCell>
                <TableCell><strong>Flag Type</strong></TableCell>
                <TableCell><strong>Severity</strong></TableCell>
                <TableCell><strong>Reason</strong></TableCell>
                <TableCell><strong>Police Report</strong></TableCell>
                <TableCell><strong>Damage</strong></TableCell>
                <TableCell><strong>Status</strong></TableCell>
                <TableCell><strong>Reported</strong></TableCell>
                <TableCell><strong>Actions</strong></TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {flags.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={9} align="center" sx={{ py: 4, color: "text.secondary" }}>
                    No flagged users found.
                  </TableCell>
                </TableRow>
              ) : flags.map(flag => (
                <TableRow key={flag.id} hover
                  sx={{ borderLeft: "4px solid",
                    borderLeftColor: SEVERITY_COLOR[flag.severity] || "#555" }}>
                  <TableCell>
                    <Typography variant="body2" fontWeight={700}>{flag.name}</Typography>
                    <Typography variant="caption" color="text.secondary" display="block">
                      {flag.email}
                    </Typography>
                    {flag.phone && (
                      <Typography variant="caption" color="text.secondary">{flag.phone}</Typography>
                    )}
                    {flag.bookingBlocked && (
                      <Chip label="BLOCKED" size="small" color="error"
                        sx={{ fontSize: "0.6rem", height: 16, mt: 0.25 }} />
                    )}
                  </TableCell>
                  <TableCell>
                    <Chip label={flag.flagType} size="small"
                      sx={{ fontSize: "0.7rem", backgroundColor: "grey.100" }} />
                  </TableCell>
                  <TableCell>
                    <Chip label={flag.severity} size="small" sx={{ fontWeight: 700,
                      fontSize: "0.7rem",
                      backgroundColor: SEVERITY_COLOR[flag.severity] + "20",
                      color: SEVERITY_COLOR[flag.severity] }} />
                  </TableCell>
                  <TableCell sx={{ maxWidth: 200 }}>
                    <Typography variant="body2" noWrap>{flag.reason}</Typography>
                    {flag.vehicleDescription && (
                      <Typography variant="caption" color="text.secondary" noWrap display="block">
                        🚗 {flag.vehicleDescription}
                      </Typography>
                    )}
                    {flag.evidenceUrl && (
                      <Button size="small" href={flag.evidenceUrl} target="_blank"
                        sx={{ p: 0, textTransform: "none", fontSize: "0.7rem", minWidth: 0 }}>
                        Evidence ↗
                      </Button>
                    )}
                  </TableCell>
                  <TableCell>
                    <Typography variant="caption" sx={{ fontFamily: "monospace" }}>
                      {flag.policeReportNumber || "—"}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Typography variant="body2">
                      {flag.damageAmount ? `$${flag.damageAmount.toFixed(2)}` : "—"}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Chip label={flag.status} size="small"
                      color={flag.status === "RESOLVED" ? "success" :
                        flag.status === "ACTIVE" ? "error" : "warning"}
                      sx={{ fontSize: "0.65rem", fontWeight: 700 }} />
                  </TableCell>
                  <TableCell>
                    <Typography variant="caption">
                      {dayjs(flag.reportedAt).format("MMM D, YYYY")}
                    </Typography>
                    {flag.reportedByName && (
                      <Typography variant="caption" color="text.secondary" display="block">
                        by {flag.reportedByName}
                      </Typography>
                    )}
                  </TableCell>
                  <TableCell>
                    <Stack direction="row" spacing={0.5}>
                      <Tooltip title="Edit flag">
                        <IconButton size="small" color="primary" onClick={() => openEdit(flag)}>
                          <EditIcon sx={{ fontSize: 16 }} />
                        </IconButton>
                      </Tooltip>
                      {flag.status === "ACTIVE" && (
                        <Tooltip title="Resolve flag">
                          <IconButton size="small" color="success" onClick={() => resolve(flag.id)}>
                            <CheckIcon sx={{ fontSize: 16 }} />
                          </IconButton>
                        </Tooltip>
                      )}
                      <Tooltip title="Delete record">
                        <IconButton size="small" color="error" onClick={() => deleteFlagg(flag.id)}>
                          <DeleteIcon sx={{ fontSize: 16 }} />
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

      {/* Add Flag Dialog */}
      <Dialog open={dialog} onClose={() => setDialog(false)} maxWidth="md" fullWidth>
        <DialogTitle fontWeight={700}>
          <Stack direction="row" alignItems="center" spacing={1}>
            <FlagIcon color="error" />
            <span>{editingId ? "Edit Flag Record" : "Flag User / Create Incident Report"}</span>
          </Stack>
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2.5} mt={1}>
            {error && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}

            <Typography variant="subtitle2" fontWeight={700} color="text.secondary">
              PERSON DETAILS
            </Typography>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Full Name *" value={name}
                onChange={e => setName(e.target.value)} size="small" />
              <TextField fullWidth label="Email" type="email" value={email}
                onChange={e => setEmail(e.target.value)} size="small" />
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Phone" value={phone}
                onChange={e => setPhone(e.target.value)} size="small" />
              <TextField fullWidth label="Driver's License #" value={dlNumber}
                onChange={e => setDlNumber(e.target.value)} size="small" />
            </Stack>

            <Divider />
            <Typography variant="subtitle2" fontWeight={700} color="text.secondary">
              FLAG DETAILS
            </Typography>
            <Stack direction="row" spacing={2}>
              <FormControl fullWidth size="small">
                <InputLabel>Flag Type *</InputLabel>
                <Select value={flagType} label="Flag Type *"
                  onChange={e => setFlagType(e.target.value)}>
                  {FLAG_TYPES.map(t => <MenuItem key={t} value={t}>{t}</MenuItem>)}
                </Select>
              </FormControl>
              <FormControl fullWidth size="small">
                <InputLabel>Severity *</InputLabel>
                <Select value={severity} label="Severity *"
                  onChange={e => setSeverity(e.target.value)}>
                  {["LOW","MEDIUM","HIGH","CRITICAL"].map(s => (
                    <MenuItem key={s} value={s}>{s}</MenuItem>
                  ))}
                </Select>
              </FormControl>
              <FormControl fullWidth size="small">
                <InputLabel>Source</InputLabel>
                <Select value={source} label="Source"
                  onChange={e => setSource(e.target.value)}>
                  {["INTERNAL","CUSTOMER_REPORT","POLICE","TURO"].map(s => (
                    <MenuItem key={s} value={s}>{s}</MenuItem>
                  ))}
                </Select>
              </FormControl>
            </Stack>
            <TextField fullWidth label="Reason (short summary) *" value={reason}
              onChange={e => setReason(e.target.value)} size="small"
              placeholder="e.g. Vehicle returned with unreported damage to bumper" />
            <TextField fullWidth label="Full Notes (internal)" value={notes}
              onChange={e => setNotes(e.target.value)} size="small"
              multiline rows={3}
              placeholder="Detailed description of incident, timeline, witness accounts..." />

            <Divider />
            <Typography variant="subtitle2" fontWeight={700} color="text.secondary">
              INCIDENT DETAILS
            </Typography>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Incident Date" type="date" value={incidentDate}
                onChange={e => setIncidentDate(e.target.value)} size="small"
                InputLabelProps={{ shrink: true }} />
              <TextField fullWidth label="Vehicle Involved" value={vehicleDesc}
                onChange={e => setVehicleDesc(e.target.value)} size="small"
                placeholder="e.g. GMC Yukon Denali 2024" />
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Incident Location" value={incidentLoc}
                onChange={e => setIncidentLoc(e.target.value)} size="small" />
              <TextField fullWidth label="Police Report #" value={policeReport}
                onChange={e => setPoliceReport(e.target.value)} size="small" />
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField fullWidth label="Damage Amount ($)" type="number" value={damageAmt}
                onChange={e => setDamageAmt(e.target.value)} size="small" />
              <TextField fullWidth label="Evidence URL (optional)" value={evidenceUrl}
                onChange={e => setEvidenceUrl(e.target.value)} size="small"
                placeholder="https://..." />
            </Stack>
            <Stack direction="row" spacing={2} alignItems="center">
              <Button variant="outlined" component="label" size="small"
                sx={{ textTransform: "none", whiteSpace: "nowrap" }}>
                {evidenceFile ? `✓ ${evidenceFile.name}` : "📎 Attach Evidence Photo"}
                <input type="file" hidden accept="image/*,.pdf"
                  onChange={e => setEvidenceFile(e.target.files?.[0] || null)} />
              </Button>
              {evidenceFile && (
                <Typography variant="caption" color="text.secondary">
                  {(evidenceFile.size / 1024).toFixed(0)} KB
                </Typography>
              )}
            </Stack>

            <Alert severity={bookingBlocked ? "error" : "warning"}
              action={
                <Button size="small" onClick={() => setBookingBlocked(!bookingBlocked)}
                  sx={{ textTransform: "none", color: "inherit" }}>
                  {bookingBlocked ? "Set to Review Only" : "Set to Blocked"}
                </Button>
              }>
              {bookingBlocked
                ? "This person will be BLOCKED from all bookings immediately."
                : "This person will be flagged for review but can still attempt to book."}
            </Alert>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDialog(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="error" onClick={save} disabled={saving}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            {saving ? <CircularProgress size={18} color="inherit" /> : editingId ? "Save Changes" : "Create Flag Record"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default FlaggedUsersPage;
