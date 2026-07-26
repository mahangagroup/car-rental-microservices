import React, { useEffect, useRef, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Alert,
  CircularProgress, Divider, Avatar, IconButton, Dialog,
  DialogTitle, DialogContent, DialogActions, TextField
} from "@mui/material";
import CheckCircleIcon  from "@mui/icons-material/CheckCircle";
import HourglassEmptyIcon from "@mui/icons-material/HourglassEmpty";
import PhotoCameraIcon  from "@mui/icons-material/PhotoCamera";
import UploadIcon       from "@mui/icons-material/Upload";
import LogoutIcon       from "@mui/icons-material/Logout";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import dayjs from "dayjs";

const statusColor = (s: string): any => {
  if (s === "COMPLETE") return "success";
  if (s === "IN_PROGRESS") return "warning";
  return "default";
};

const ContractorPortal: React.FC = () => {
  const { userId, logout } = useAuth() as any;
  const fileRef = useRef<HTMLInputElement>(null);

  const [profile,    setProfile]    = useState<any>(null);
  const [tasks,      setTasks]      = useState<any[]>([]);
  const [loading,    setLoading]    = useState(true);
  const [error,      setError]      = useState<string|null>(null);
  const [success,    setSuccess]    = useState<string|null>(null);

  const [completeOpen,   setCompleteOpen]   = useState(false);
  const [completeTaskId, setCompleteTaskId] = useState<string|null>(null);
  const [completeNotes,  setCompleteNotes]  = useState("");
  const [completePhoto,  setCompletePhoto]  = useState<File|null>(null);
  const [completing,     setCompleting]     = useState(false);

  const load = async () => {
    setLoading(true);
    try {
      const [profileRes, tasksRes] = await Promise.all([
        api.get("/api/contractors/me"),
        api.get("/api/contractors/my-tasks"),
      ]);
      setProfile(profileRes.data);
      setTasks(Array.isArray(tasksRes.data) ? tasksRes.data : []);
    } catch (e) {
      setError("Failed to load your profile");
    } finally { setLoading(false); }
  };

  useEffect(() => { load(); }, [userId]);

  const startTask = async (taskId: string) => {
    try {
      await api.put("/api/contractors/tasks/" + taskId + "/start");
      setSuccess("Task started!");
      load();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to start task");
    }
  };

  const completeTask = async () => {
    if (!completeTaskId) return;
    setCompleting(true);
    try {
      const fd = new FormData();
      if (completePhoto) fd.append("photo", completePhoto);
      if (completeNotes) fd.append("notes", completeNotes);
      await api.put("/api/contractors/tasks/" + completeTaskId + "/complete", fd, {
        headers: { "Content-Type": "multipart/form-data" }
      });
      setSuccess("Task marked complete! Admin has been notified.");
      setCompleteOpen(false);
      setCompleteNotes("");
      setCompletePhoto(null);
      load();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to complete task");
    } finally { setCompleting(false); }
  };

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress/></Box>;

  if (!profile) return (
    <Box sx={{ maxWidth: 400, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <Alert severity="error">Contractor profile not found. Please contact support.</Alert>
    </Box>
  );

  if (profile.status === "PENDING_REVIEW") return (
    <Box sx={{ maxWidth: 480, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <Typography fontSize="3rem" mb={1}>{"⏳"}</Typography>
      <Typography variant="h5" fontWeight={700} mb={1}>Application Under Review</Typography>
      <Typography color="text.secondary" mb={2}>
        Your application is being reviewed. You will receive an email once approved (1-2 business days).
      </Typography>
      <Alert severity="info">
        DL Status: {profile.dlStatus === "PENDING_REVIEW" ? "Under review" : "Not uploaded"}
      </Alert>
    </Box>
  );

  if (profile.status === "REJECTED") return (
    <Box sx={{ maxWidth: 480, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <Alert severity="error">
        Your application was not approved. Contact support@drivemcr.com for more information.
      </Alert>
    </Box>
  );

  const pendingTasks    = tasks.filter(t => t.status === "PENDING");
  const inProgressTasks = tasks.filter(t => t.status === "IN_PROGRESS");
  const completedTasks  = tasks.filter(t => t.status === "COMPLETE");
  const totalEarned     = tasks.filter(t => t.paymentStatus === "PAID").reduce((s: number, t: any) => s + t.payAmount, 0);
  const totalPending    = tasks.filter(t => t.paymentStatus === "UNPAID" && t.status === "COMPLETE").reduce((s: number, t: any) => s + t.payAmount, 0);

  return (
    <Box sx={{ minHeight: "100vh", backgroundColor: "#f5f7fa" }}>
      {/* Header */}
      <Box sx={{ background: "linear-gradient(135deg, #1565C0 0%, #1976D2 100%)",
        py: 3, px: 2, color: "white" }}>
        <Box sx={{ maxWidth: 600, mx: "auto" }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Stack direction="row" spacing={1.5} alignItems="center">
              <Avatar sx={{ backgroundColor: "rgba(255,255,255,0.2)", fontWeight: 700 }}>
                {profile.name?.[0]?.toUpperCase() || "C"}
              </Avatar>
              <Box>
                <Typography variant="h6" fontWeight={700}>{profile.name}</Typography>
                <Typography variant="caption" sx={{ opacity: 0.8 }}>
                  MCR Contractor Portal
                </Typography>
              </Box>
            </Stack>
            <IconButton onClick={logout} sx={{ color: "white" }} size="small">
              <LogoutIcon/>
            </IconButton>
          </Stack>

          {/* Earnings summary */}
          <Stack direction="row" spacing={1.5} mt={2}>
            {[
              { label: "Total Earned",  value: "$" + totalEarned.toFixed(0),  color: "#a5d6a7" },
              { label: "Pending Pay",   value: "$" + totalPending.toFixed(0), color: "#fff9c4" },
              { label: "Tasks Done",    value: completedTasks.length,          color: "rgba(255,255,255,0.9)" },
            ].map(s => (
              <Box key={s.label} sx={{ flex: 1, background: "rgba(255,255,255,0.15)",
                borderRadius: 2, p: 1.5, textAlign: "center" }}>
                <Typography variant="h6" fontWeight={700} color={s.color}>{s.value}</Typography>
                <Typography variant="caption" sx={{ opacity: 0.8 }}>{s.label}</Typography>
              </Box>
            ))}
          </Stack>
        </Box>
      </Box>

      <Box sx={{ maxWidth: 600, mx: "auto", px: 2, py: 3 }}>
        {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
        {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

        {/* In Progress tasks */}
        {inProgressTasks.length > 0 && (
          <Box mb={3}>
            <Typography variant="subtitle2" fontWeight={700} color="warning.main"
              sx={{ textTransform: "uppercase", letterSpacing: 0.5, mb: 1 }}>
              In Progress
            </Typography>
            <Stack spacing={1.5}>
              {inProgressTasks.map((t: any) => (
                <Paper key={t.id} sx={{ borderRadius: 2, p: 2,
                  border: "2px solid", borderColor: "warning.300" }}>
                  <Stack direction="row" justifyContent="space-between" alignItems="flex-start" mb={1}>
                    <Box>
                      <Typography fontWeight={700}>{t.taskType?.replace(/_/g, " ")}</Typography>
                      {t.vehicleName && <Typography variant="caption" color="text.secondary">{t.vehicleName}</Typography>}
                    </Box>
                    <Typography fontWeight={700} color="success.main">${t.payAmount?.toFixed(2)}</Typography>
                  </Stack>
                  <Typography variant="body2" color="text.secondary" mb={0.5}>
                    From: {t.pickupAddress}
                  </Typography>
                  <Typography variant="body2" color="text.secondary" mb={1}>
                    To: {t.deliveryAddress}
                  </Typography>
                  {t.notes && <Typography variant="caption" color="text.secondary" display="block" mb={1}>Note: {t.notes}</Typography>}
                  <Button fullWidth variant="contained" color="success"
                    onClick={() => { setCompleteTaskId(t.id); setCompleteOpen(true); }}
                    sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
                    Mark Complete
                  </Button>
                </Paper>
              ))}
            </Stack>
          </Box>
        )}

        {/* Pending tasks */}
        {pendingTasks.length > 0 && (
          <Box mb={3}>
            <Typography variant="subtitle2" fontWeight={700} color="text.secondary"
              sx={{ textTransform: "uppercase", letterSpacing: 0.5, mb: 1 }}>
              New Tasks
            </Typography>
            <Stack spacing={1.5}>
              {pendingTasks.map((t: any) => (
                <Paper key={t.id} sx={{ borderRadius: 2, p: 2 }}>
                  <Stack direction="row" justifyContent="space-between" alignItems="flex-start" mb={1}>
                    <Box>
                      <Typography fontWeight={700}>{t.taskType?.replace(/_/g, " ")}</Typography>
                      {t.vehicleName && <Typography variant="caption" color="text.secondary">{t.vehicleName}</Typography>}
                    </Box>
                    <Typography fontWeight={700} color="success.main">${t.payAmount?.toFixed(2)}</Typography>
                  </Stack>
                  <Typography variant="body2" color="text.secondary" mb={0.5}>
                    From: {t.pickupAddress}
                  </Typography>
                  <Typography variant="body2" color="text.secondary" mb={1}>
                    To: {t.deliveryAddress}
                  </Typography>
                  {t.notes && <Typography variant="caption" color="text.secondary" display="block" mb={1}>Note: {t.notes}</Typography>}
                  <Stack direction="row" spacing={1}>
                    <Button fullWidth variant="outlined" color="warning"
                      onClick={() => startTask(t.id)}
                      sx={{ textTransform: "none", fontWeight: 600, borderRadius: 2 }}>
                      Start Task
                    </Button>
                    <Button fullWidth variant="contained" color="success"
                      onClick={() => { setCompleteTaskId(t.id); setCompleteOpen(true); }}
                      sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2 }}>
                      Mark Complete
                    </Button>
                  </Stack>
                </Paper>
              ))}
            </Stack>
          </Box>
        )}

        {pendingTasks.length === 0 && inProgressTasks.length === 0 && (
          <Paper sx={{ p: 4, borderRadius: 3, textAlign: "center", mb: 3 }}>
            <Typography fontSize="2.5rem" mb={1}>{"✅"}</Typography>
            <Typography variant="h6" fontWeight={700} mb={0.5}>All caught up!</Typography>
            <Typography color="text.secondary">No pending tasks right now. Check back soon.</Typography>
          </Paper>
        )}

        {/* Completed tasks */}
        {completedTasks.length > 0 && (
          <Box>
            <Typography variant="subtitle2" fontWeight={700} color="text.secondary"
              sx={{ textTransform: "uppercase", letterSpacing: 0.5, mb: 1 }}>
              Completed ({completedTasks.length})
            </Typography>
            <Stack spacing={1}>
              {completedTasks.slice(0, 10).map((t: any) => (
                <Paper key={t.id} sx={{ borderRadius: 2, p: 1.5,
                  backgroundColor: "#f9fdf9" }}>
                  <Stack direction="row" justifyContent="space-between" alignItems="center">
                    <Box>
                      <Typography variant="body2" fontWeight={600}>
                        {t.taskType?.replace(/_/g, " ")}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {t.completedAt ? dayjs(t.completedAt).format("MMM D, YYYY h:mm A") : ""}
                      </Typography>
                    </Box>
                    <Stack alignItems="flex-end" spacing={0.5}>
                      <Typography variant="body2" fontWeight={700} color="success.main">
                        ${t.payAmount?.toFixed(2)}
                      </Typography>
                      <Chip
                        label={t.paymentStatus === "PAID" ? "Paid" : "Pending pay"}
                        size="small"
                        color={t.paymentStatus === "PAID" ? "success" : "warning"}
                        sx={{ fontSize: "0.6rem", height: 16 }}/>
                    </Stack>
                  </Stack>
                </Paper>
              ))}
            </Stack>
          </Box>
        )}
      </Box>

      {/* Complete Task Dialog */}
      <Dialog open={completeOpen} onClose={() => setCompleteOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>Mark Task Complete</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <Alert severity="info">
              Upload a photo of the clean vehicle as proof of completion. Admin will be notified.
            </Alert>
            <input ref={fileRef} type="file" accept="image/*" style={{ display: "none" }}
              onChange={e => { const f = e.target.files?.[0]; if (f) setCompletePhoto(f); }}/>
            {completePhoto ? (
              <Box sx={{ background: "#e8f5e9", p: 1.5, borderRadius: 2, textAlign: "center" }}>
                <Typography variant="body2" color="success.main" fontWeight={600}>
                  Photo selected: {completePhoto.name}
                </Typography>
                <Button size="small" onClick={() => setCompletePhoto(null)}
                  sx={{ textTransform: "none", color: "text.secondary" }}>Remove</Button>
              </Box>
            ) : (
              <Stack direction="row" spacing={1}>
                <Button fullWidth variant="outlined" startIcon={<PhotoCameraIcon/>}
                  onClick={() => { if(fileRef.current) { fileRef.current.setAttribute("capture","environment"); fileRef.current.click(); }}}
                  sx={{ textTransform: "none", borderRadius: 2 }}>
                  Take Photo
                </Button>
                <Button fullWidth variant="outlined" startIcon={<UploadIcon/>}
                  onClick={() => { if(fileRef.current) { fileRef.current.removeAttribute("capture"); fileRef.current.click(); }}}
                  sx={{ textTransform: "none", borderRadius: 2 }}>
                  Upload
                </Button>
              </Stack>
            )}
            <TextField fullWidth label="Notes (optional)" multiline rows={2}
              value={completeNotes} onChange={e => setCompleteNotes(e.target.value)}
              placeholder="Any notes about the task completion..."/>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setCompleteOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="success" disabled={completing} onClick={completeTask}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            {completing ? <CircularProgress size={20} color="inherit"/> : "Mark Complete"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default ContractorPortal;
