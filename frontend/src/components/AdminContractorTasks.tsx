import React, { useEffect, useState } from "react";
import {
  Box, Typography, Stack, Paper, Button, Chip, Alert,
  Dialog, DialogTitle, DialogContent, DialogActions,
  TextField, Select, MenuItem, FormControl, InputLabel,
  Table, TableBody, TableCell, TableHead, TableRow,
  TableContainer, IconButton, Tooltip, Divider
} from "@mui/material";
import AddIcon          from "@mui/icons-material/Add";
import CheckCircleIcon  from "@mui/icons-material/CheckCircle";
import PendingIcon      from "@mui/icons-material/HourglassEmpty";
import LocalCarWashIcon from "@mui/icons-material/Opacity";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import AttachMoneyIcon  from "@mui/icons-material/AttachMoney";
import RefreshIcon      from "@mui/icons-material/Refresh";
import api from "../api/client";
import dayjs from "dayjs";

const TASK_TYPES = [
  { value: "FULL_TURNOVER", label: "🔄 Full Turnover (Pickup + Wash + Delivery)", defaultPay: 45 },
  { value: "WASH_ONLY",     label: "🚿 Wash Only",                                 defaultPay: 25 },
  { value: "PICKUP",        label: "🚗 Pickup from Customer",                       defaultPay: 25 },
  { value: "DELIVERY",      label: "📦 Delivery to Customer",                       defaultPay: 25 },
  { value: "PICKUP_WASH",   label: "🚗🚿 Pickup + Wash",                            defaultPay: 35 },
  { value: "WASH_DELIVERY", label: "🚿📦 Wash + Delivery",                          defaultPay: 35 },
];

const statusColor = (s: string): any => {
  if (s === "COMPLETE") return "success";
  if (s === "IN_PROGRESS") return "warning";
  if (s === "PENDING") return "default";
  return "default";
};

const payStatusColor = (s: string): any => {
  if (s === "PAID") return "success";
  return "error";
};

type Task = {
  id: string;
  bookingId?: string;
  vehicleName?: string;
  taskType: string;
  contractor: string;
  contactDetails?: string;
  pickupAddress: string;
  deliveryAddress: string;
  payAmount: number;
  status: string;
  paymentStatus: string;
  notes?: string;
  createdAt: string;
  completedAt?: string;
  photoUrl?: string;
};

const AdminContractorTasks: React.FC = () => {
  const [tasks,       setTasks]       = useState<Task[]>([]);
  const [bookings,    setBookings]    = useState<any[]>([]);
  const [vehicles,    setVehicles]    = useState<Record<string, any>>({});
  const [loading,     setLoading]     = useState(true);
  const [error,       setError]       = useState<string | null>(null);
  const [success,     setSuccess]     = useState<string | null>(null);
  const [createOpen,  setCreateOpen]  = useState(false);
  const [filterStatus, setFilterStatus] = useState<string>("active");

  // Form state
  const [fBookingId,    setFBookingId]    = useState("");
  const [fVehicleName,  setFVehicleName]  = useState("");
  const [fTaskType,     setFTaskType]     = useState("FULL_TURNOVER");
  const [fContractor,   setFContractor]   = useState("");
  const [fContactDetails, setFContactDetails] = useState("");
  const [fPickup,       setFPickup]       = useState("900 S Preston Rd Ste 50-331, Prosper, TX 75078");
  const [fDelivery,     setFDelivery]     = useState("900 S Preston Rd Ste 50-331, Prosper, TX 75078");
  const [fPay,          setFPay]          = useState("45");
  const [fNotes,        setFNotes]        = useState("");
  const [saving,        setSaving]        = useState(false);

  // Stats
  const totalPaid    = tasks.filter(t => t.paymentStatus === "PAID").reduce((s, t) => s + t.payAmount, 0);
  const totalUnpaid  = tasks.filter(t => t.paymentStatus === "UNPAID").reduce((s, t) => s + t.payAmount, 0);
  const totalTasks   = tasks.length;
  const pending      = tasks.filter(t => t.status === "PENDING").length;

  const load = async () => {
    setLoading(true);
    try {
      // Load tasks from localStorage (no backend needed for MVP)
      const stored = localStorage.getItem("mcr_contractor_tasks");
      const parsed: Task[] = stored ? JSON.parse(stored) : [];
      setTasks(parsed);

      // Load bookings for linking
      const br = await api.get("/api/bookings");
      const bks = Array.isArray(br.data) ? br.data : [];
      setBookings(bks.filter((b: any) => b.status === "CONFIRMED"));

      // Load vehicles
      const vr = await api.get("/api/vehicles");
      const vMap: Record<string, any> = {};
      if (Array.isArray(vr.data)) {
        vr.data.forEach((v: any) => { vMap[v.id] = v; });
      }
      setVehicles(vMap);
    } catch (e) {
      setError("Failed to load tasks");
    } finally { setLoading(false); }
  };

  useEffect(() => { load(); }, []);

  const saveTasks = (updated: Task[]) => {
    localStorage.setItem("mcr_contractor_tasks", JSON.stringify(updated));
    setTasks(updated);
  };

  const createTask = () => {
    setSaving(true);
    try {
      const newTask: Task = {
        id:              Date.now().toString(),
        bookingId:       fBookingId || undefined,
        vehicleName:     fVehicleName || undefined,
        taskType:        fTaskType,
        contractor:      fContractor,
        contactDetails:  fContactDetails || undefined,
        pickupAddress:   fPickup,
        deliveryAddress: fDelivery,
        payAmount:       parseFloat(fPay) || 45,
        status:          "PENDING",
        paymentStatus:   "UNPAID",
        notes:           fNotes || undefined,
        createdAt:       new Date().toISOString(),
      };
      const updated = [newTask, ...tasks];
      saveTasks(updated);
      setSuccess("Task created successfully!");
      setCreateOpen(false);
      resetForm();
    } catch (e) {
      setError("Failed to create task");
    } finally { setSaving(false); }
  };

  const updateStatus = (id: string, status: string) => {
    const updated = tasks.map(t => t.id === id
      ? { ...t, status, completedAt: status === "COMPLETE" ? new Date().toISOString() : t.completedAt }
      : t);
    saveTasks(updated);
    setSuccess(status === "COMPLETE" ? "Task marked complete ✅" : "Task updated");
  };

  const updatePayment = (id: string) => {
    const updated = tasks.map(t => t.id === id ? { ...t, paymentStatus: "PAID" } : t);
    saveTasks(updated);
    setSuccess("Payment recorded ✅");
  };

  const deleteTask = (id: string) => {
    const updated = tasks.filter(t => t.id !== id);
    saveTasks(updated);
    setSuccess("Task deleted");
  };

  const resetForm = () => {
    setFBookingId(""); setFVehicleName(""); setFTaskType("FULL_TURNOVER");
    setFContractor(""); setFContactDetails("");
    setFPickup("900 S Preston Rd Ste 50-331, Prosper, TX 75078");
    setFDelivery("900 S Preston Rd Ste 50-331, Prosper, TX 75078");
    setFPay("45"); setFNotes("");
  };

  const filteredTasks = filterStatus === "active"
    ? tasks.filter(t => t.status !== "COMPLETE")
    : filterStatus === "unpaid"
    ? tasks.filter(t => t.paymentStatus === "UNPAID")
    : tasks;

  const getTaskLabel = (type: string) =>
    TASK_TYPES.find(t => t.value === type)?.label || type;

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Typography variant="h6" fontWeight={700}>Contractor Tasks</Typography>
        <Stack direction="row" spacing={1}>
          <FormControl size="small" sx={{ minWidth: 130 }}>
            <InputLabel>Filter</InputLabel>
            <Select label="Filter" value={filterStatus}
              onChange={e => setFilterStatus(e.target.value)}>
              <MenuItem value="active">Active</MenuItem>
              <MenuItem value="unpaid">Unpaid</MenuItem>
              <MenuItem value="all">All</MenuItem>
            </Select>
          </FormControl>
          <Button size="small" onClick={load} startIcon={<RefreshIcon/>}
            sx={{ textTransform: "none" }}>Refresh</Button>
          <Button size="small" variant="contained" startIcon={<AddIcon/>}
            onClick={() => { resetForm(); setCreateOpen(true); }}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            New Task
          </Button>
        </Stack>
      </Stack>

      {/* Stats */}
      <Stack direction="row" spacing={2} mb={3} flexWrap="wrap">
        {[
          { label: "Total Tasks",   value: totalTasks,              color: "text.primary" },
          { label: "Pending",       value: pending,                 color: "warning.main" },
          { label: "Unpaid",        value: `$${totalUnpaid.toFixed(0)}`, color: "error.main" },
          { label: "Paid (total)",  value: `$${totalPaid.toFixed(0)}`,   color: "success.main" },
        ].map(s => (
          <Paper key={s.label} sx={{ px: 2.5, py: 1.5, borderRadius: 2, minWidth: 110 }}>
            <Typography variant="h5" fontWeight={700} color={s.color}>{s.value}</Typography>
            <Typography variant="caption" color="text.secondary">{s.label}</Typography>
          </Paper>
        ))}
      </Stack>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Unpaid alert */}
      {totalUnpaid > 0 && (
        <Alert severity="warning" sx={{ mb: 2 }} icon={<AttachMoneyIcon/>}>
          <strong>${totalUnpaid.toFixed(2)}</strong> owed to contractor —{" "}
          {tasks.filter(t => t.paymentStatus === "UNPAID" && t.status === "COMPLETE").length} completed task(s) unpaid
        </Alert>
      )}

      {/* Tasks table */}
      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        {filteredTasks.length === 0 ? (
          <Box p={4} textAlign="center">
            <Typography variant="body2" color="text.secondary">
              No tasks found. Create one when a vehicle needs turnover.
            </Typography>
          </Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Task</strong></TableCell>
                  <TableCell><strong>Vehicle / Booking</strong></TableCell>
                  <TableCell><strong>Contractor</strong></TableCell>
                  <TableCell><strong>Addresses</strong></TableCell>
                  <TableCell><strong>Pay</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell align="right"><strong>Actions</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {filteredTasks.map(t => (
                  <TableRow key={t.id} hover
                    sx={{ backgroundColor: t.status === "COMPLETE" ? "#f9fdf9" : "white" }}>
                    <TableCell sx={{ minWidth: 180 }}>
                      <Typography variant="body2" fontWeight={600} sx={{ fontSize: "0.78rem" }}>
                        {getTaskLabel(t.taskType)}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {dayjs(t.createdAt).format("MMM D, h:mm A")}
                      </Typography>
                      {t.notes && (
                        <Typography variant="caption" color="text.secondary" display="block">
                          📝 {t.notes}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell>
                      {t.vehicleName && (
                        <Typography variant="body2" fontWeight={600} fontSize="0.78rem">
                          {t.vehicleName}
                        </Typography>
                      )}
                      {t.bookingId && (
                        <Typography variant="caption" color="text.secondary">
                          #{t.bookingId.slice(-8).toUpperCase()}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell>
                      <Typography variant="body2" fontSize="0.78rem">{t.contractor}</Typography>
                      {t.contactDetails && (
                        <Typography variant="caption" color="text.secondary" display="block">
                          📞 {t.contactDetails}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell sx={{ minWidth: 160 }}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        📍 From: {t.pickupAddress.substring(0, 30)}...
                      </Typography>
                      <Typography variant="caption" color="text.secondary" display="block">
                        📦 To: {t.deliveryAddress.substring(0, 30)}...
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Typography fontWeight={700} color="primary.main">
                        ${t.payAmount.toFixed(2)}
                      </Typography>
                      <Chip label={t.paymentStatus} size="small"
                        color={payStatusColor(t.paymentStatus)}
                        sx={{ fontSize: "0.6rem", height: 16, mt: 0.5 }}/>
                    </TableCell>
                    <TableCell>
                      <Chip label={t.status.replace("_", " ")} size="small"
                        color={statusColor(t.status)}
                        sx={{ fontSize: "0.65rem", height: 18 }}/>
                      {t.completedAt && (
                        <Typography variant="caption" color="text.secondary" display="block">
                          ✅ {dayjs(t.completedAt).format("MMM D, h:mm A")}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                        {t.status === "PENDING" && (
                          <Tooltip title="Mark In Progress">
                            <IconButton size="small" color="warning"
                              onClick={() => updateStatus(t.id, "IN_PROGRESS")}>
                              <PendingIcon fontSize="small"/>
                            </IconButton>
                          </Tooltip>
                        )}
                        {t.status !== "COMPLETE" && (
                          <Tooltip title="Mark Complete">
                            <IconButton size="small" color="success"
                              onClick={() => updateStatus(t.id, "COMPLETE")}>
                              <CheckCircleIcon fontSize="small"/>
                            </IconButton>
                          </Tooltip>
                        )}
                        {t.paymentStatus === "UNPAID" && t.status === "COMPLETE" && (
                          <Tooltip title="Mark Paid (CashApp/Zelle)">
                            <IconButton size="small" color="primary"
                              onClick={() => updatePayment(t.id)}>
                              <AttachMoneyIcon fontSize="small"/>
                            </IconButton>
                          </Tooltip>
                        )}
                        <Tooltip title="Delete">
                          <IconButton size="small" color="error"
                            onClick={() => {
                              if (window.confirm("Delete this task?")) deleteTask(t.id);
                            }}>
                            <span style={{ fontSize: 14 }}>🗑</span>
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

      {/* Create Task Dialog */}
      <Dialog open={createOpen} onClose={() => setCreateOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>🔧 New Contractor Task</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <FormControl fullWidth size="small">
              <InputLabel>Task Type</InputLabel>
              <Select label="Task Type" value={fTaskType}
                onChange={e => {
                  setFTaskType(e.target.value);
                  const found = TASK_TYPES.find(t => t.value === e.target.value);
                  if (found) setFPay(String(found.defaultPay));
                }}>
                {TASK_TYPES.map(t => (
                  <MenuItem key={t.value} value={t.value}>{t.label}</MenuItem>
                ))}
              </Select>
            </FormControl>

            <TextField fullWidth size="small" label="Contractor Name"
              value={fContractor} onChange={e => setFContractor(e.target.value)}
              placeholder="e.g. John Smith"/>
            <TextField fullWidth size="small" label="Contractor Contact (phone/CashApp)"
              value={fContactDetails} onChange={e => setFContactDetails(e.target.value)}
              placeholder="e.g. 469-555-1234 / $johncashapp"/>

            <TextField select fullWidth size="small" label="Linked Booking (optional)"
              value={fBookingId} onChange={e => {
                setFBookingId(e.target.value);
                if (e.target.value) {
                  const b = bookings.find(bk => bk.id === e.target.value);
                  if (b) {
                    const v = vehicles[b.vehicleId];
                    if (v) setFVehicleName(`${v.year} ${v.make} ${v.model}`);
                  }
                }
              }}
              SelectProps={{ native: true }}>
              <option value="">-- No booking linked --</option>
              {bookings.map(b => {
                const v = vehicles[b.vehicleId];
                return (
                  <option key={b.id} value={b.id}>
                    #{b.id.slice(-8).toUpperCase()} — {v ? `${v.year} ${v.make} ${v.model}` : b.vehicleId}
                  </option>
                );
              })}
            </TextField>

            <TextField fullWidth size="small" label="Vehicle (if no booking)"
              value={fVehicleName} onChange={e => setFVehicleName(e.target.value)}
              placeholder="e.g. 2019 Ford Fusion Hybrid"/>

            <TextField fullWidth size="small" label="Pickup Address"
              value={fPickup} onChange={e => setFPickup(e.target.value)}/>

            <TextField fullWidth size="small" label="Delivery Address"
              value={fDelivery} onChange={e => setFDelivery(e.target.value)}/>

            <TextField fullWidth size="small" label="Pay Amount ($)" type="number"
              value={fPay} onChange={e => setFPay(e.target.value)}/>

            <TextField fullWidth size="small" label="Notes (optional)" multiline rows={2}
              value={fNotes} onChange={e => setFNotes(e.target.value)}
              placeholder="e.g. Return car to Myla after wash, call before delivery"/>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setCreateOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" disabled={saving || !fTaskType || !fContractor}
            onClick={createTask}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            {saving ? "Creating..." : "Create Task"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminContractorTasks;
