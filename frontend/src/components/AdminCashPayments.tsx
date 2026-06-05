import React, { useEffect, useState } from "react";
import {
  Box, Typography, Table, TableBody, TableCell, TableHead,
  TableRow, Button, Chip, Dialog, DialogTitle, DialogContent,
  DialogActions, TextField, Alert, CircularProgress, Stack,
  Card, CardContent
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import CancelIcon      from "@mui/icons-material/Cancel";
import axios from "axios";

type CashPayment = {
  id:              string;
  bookingId:       string;
  userId:          string;
  amount:          number;
  purpose:         string;
  notes:           string;
  status:          string;
  createdAt:       string;
  approvedAt?:     string;
  approvalNotes?:  string;
  rejectionReason?:string;
};

const statusColor = (s: string): "warning" | "success" | "error" | "default" => {
  if (s === "PENDING")  return "warning";
  if (s === "APPROVED") return "success";
  if (s === "REJECTED") return "error";
  return "default";
};

const AdminCashPayments: React.FC = () => {
  const [payments,  setPayments]  = useState<CashPayment[]>([]);
  const [loading,   setLoading]   = useState(true);
  const [error,     setError]     = useState<string | null>(null);
  const [selected,  setSelected]  = useState<CashPayment | null>(null);
  const [action,    setAction]    = useState<"approve" | "reject" | null>(null);
  const [notes,     setNotes]     = useState("");
  const [submitting,setSubmitting] = useState(false);
  const [success,   setSuccess]   = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    try {
      const res = await axios.get("/api/payments/cash/pending");
      setPayments(res.data.pending || []);
    } catch { setError("Failed to load cash payments"); }
    finally { setLoading(false); }
  };

  useEffect(() => { load(); }, []);

  const openApprove = (p: CashPayment) => {
    setSelected(p); setAction("approve"); setNotes(""); setSuccess(null);
  };

  const openReject = (p: CashPayment) => {
    setSelected(p); setAction("reject"); setNotes(""); setSuccess(null);
  };

  const handleConfirm = async () => {
    if (!selected || !action) return;
    setSubmitting(true);
    try {
      const endpoint = `/api/payments/cash/${selected.id}/${action}`;
      const body = action === "approve"
        ? { approvalNotes: notes }
        : { rejectionReason: notes };

      await axios.post(endpoint, body);

      setSuccess(action === "approve"
        ? `✅ $${selected.amount.toFixed(2)} cash payment approved`
        : `❌ Cash payment rejected`
      );

      setSelected(null); setAction(null);
      load(); // refresh list
    } catch (e: any) {
      setError(e?.response?.data?.error || "Action failed");
    } finally { setSubmitting(false); }
  };

  const pendingTotal = payments.reduce((sum, p) => sum + p.amount, 0);

  return (
    <Box>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
        <Typography variant="h6" fontWeight={700}>
          Pending Cash Payments
        </Typography>
        <Button size="small" onClick={load}>Refresh</Button>
      </Stack>

      {/* Summary card */}
      {payments.length > 0 && (
        <Card sx={{ mb: 2, backgroundColor: "#fffbeb", border: "1px solid #fde68a" }}>
          <CardContent sx={{ py: 1.5 }}>
            <Stack direction="row" spacing={3}>
              <Box>
                <Typography variant="caption" color="text.secondary">Pending approvals</Typography>
                <Typography fontWeight={700}>{payments.length}</Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">Total pending amount</Typography>
                <Typography fontWeight={700}>${pendingTotal.toFixed(2)}</Typography>
              </Box>
            </Stack>
          </CardContent>
        </Card>
      )}

      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}
      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

      {loading ? (
        <Box display="flex" justifyContent="center" py={4}>
          <CircularProgress/>
        </Box>
      ) : payments.length === 0 ? (
        <Alert severity="info">No pending cash payments</Alert>
      ) : (
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Booking ID</TableCell>
              <TableCell>Amount</TableCell>
              <TableCell>Purpose</TableCell>
              <TableCell>Notes</TableCell>
              <TableCell>Submitted</TableCell>
              <TableCell>Status</TableCell>
              <TableCell align="right">Actions</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {payments.map(p => (
              <TableRow key={p.id} hover>
                <TableCell>
                  <Typography variant="caption" fontFamily="monospace">
                    {p.bookingId.slice(-8)}
                  </Typography>
                </TableCell>
                <TableCell>
                  <Typography fontWeight={700} color="success.main">
                    ${p.amount.toFixed(2)}
                  </Typography>
                </TableCell>
                <TableCell>
                  <Chip label={p.purpose || "PARTIAL"} size="small" variant="outlined"/>
                </TableCell>
                <TableCell>
                  <Typography variant="caption" color="text.secondary">
                    {p.notes || "—"}
                  </Typography>
                </TableCell>
                <TableCell>
                  <Typography variant="caption" color="text.secondary">
                    {new Date(p.createdAt).toLocaleDateString()}
                  </Typography>
                </TableCell>
                <TableCell>
                  <Chip label={p.status} size="small" color={statusColor(p.status)}/>
                </TableCell>
                <TableCell align="right">
                  <Stack direction="row" spacing={1} justifyContent="flex-end">
                    <Button size="small" variant="contained" color="success"
                      startIcon={<CheckCircleIcon/>}
                      onClick={() => openApprove(p)}
                      sx={{ textTransform: "none", fontWeight: 600 }}>
                      Approve
                    </Button>
                    <Button size="small" variant="outlined" color="error"
                      startIcon={<CancelIcon/>}
                      onClick={() => openReject(p)}
                      sx={{ textTransform: "none" }}>
                      Reject
                    </Button>
                  </Stack>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}

      {/* Approve/Reject dialog */}
      <Dialog open={Boolean(selected && action)} onClose={() => setSelected(null)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>
          {action === "approve" ? "✅ Approve Cash Payment" : "❌ Reject Cash Payment"}
        </DialogTitle>
        <DialogContent>
          {selected && (
            <Stack spacing={2} mt={1}>
              <Card sx={{ backgroundColor: action === "approve" ? "#f0fdf4" : "#fef2f2" }}>
                <CardContent sx={{ py: 1.5 }}>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Amount</Typography>
                    <Typography fontWeight={700}>${selected.amount.toFixed(2)}</Typography>
                  </Stack>
                  <Stack direction="row" justifyContent="space-between">
                    <Typography variant="body2" color="text.secondary">Booking</Typography>
                    <Typography variant="body2" fontFamily="monospace">
                      {selected.bookingId.slice(-8)}
                    </Typography>
                  </Stack>
                  {selected.notes && (
                    <Stack direction="row" justifyContent="space-between">
                      <Typography variant="body2" color="text.secondary">Guest notes</Typography>
                      <Typography variant="body2">{selected.notes}</Typography>
                    </Stack>
                  )}
                </CardContent>
              </Card>

              <TextField
                fullWidth
                multiline
                rows={2}
                label={action === "approve" ? "Approval notes (optional)" : "Rejection reason"}
                value={notes}
                onChange={e => setNotes(e.target.value)}
                placeholder={
                  action === "approve"
                    ? "e.g. Received $100 cash at pickup on 6/4/2026"
                    : "e.g. Amount not received, incorrect amount..."
                }
                required={action === "reject"}
              />
            </Stack>
          )}
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setSelected(null)} sx={{ textTransform: "none" }}>
            Cancel
          </Button>
          <Button variant="contained"
            color={action === "approve" ? "success" : "error"}
            onClick={handleConfirm}
            disabled={submitting || (action === "reject" && !notes.trim())}
            sx={{ textTransform: "none", fontWeight: 700 }}>
            {submitting ? <CircularProgress size={20} color="inherit"/> :
              action === "approve" ? "Confirm Approval" : "Confirm Rejection"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminCashPayments;
