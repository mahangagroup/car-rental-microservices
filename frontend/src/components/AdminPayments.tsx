import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField,
  Table, TableBody, TableCell, TableHead, TableRow, TableContainer,
  Alert, Chip, CircularProgress, Divider, Dialog,
  DialogTitle, DialogContent, DialogActions
} from "@mui/material";
import AccountBalanceWalletIcon from "@mui/icons-material/AccountBalanceWallet";
import SendIcon from "@mui/icons-material/Send";
import HistoryIcon from "@mui/icons-material/History";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";

type BalanceEntry = {
  amount: number;
  currency: string;
};

type Balance = {
  available: BalanceEntry[];
  pending: BalanceEntry[];
};

type Transaction = {
  id: string;
  amount: number;
  currency: string;
  type: string;
  status: string;
  created: number;
  description: string;
};

const typeColor = (type: string): "success" | "error" | "default" => {
  if (type === "charge" || type === "payment") return "success";
  if (type === "refund" || type === "payout") return "error";
  return "default";
};

const AdminPayments: React.FC = () => {
  const { roles } = useAuth();
  const isFinancial = roles?.includes("ADMIN") || roles?.includes("DELEGATE_FINANCIAL");

  const [balance, setBalance]         = useState<Balance | null>(null);
  const [history, setHistory]         = useState<Transaction[]>([]);
  const [loadingBalance, setLoadingBalance] = useState(true);
  const [loadingHistory, setLoadingHistory] = useState(true);
  const [error, setError]             = useState<string | null>(null);
  const [successMsg, setSuccessMsg]   = useState<string | null>(null);

  // Payout dialog
  const [payoutOpen, setPayoutOpen]   = useState(false);
  const [payoutAmount, setPayoutAmount] = useState<number | "">("");
  const [payoutNote, setPayoutNote]   = useState("");
  const [payoutError, setPayoutError] = useState<string | null>(null);
  const [payoutSaving, setPayoutSaving] = useState(false);

  useEffect(() => {
    if (!isFinancial) return;
    fetchBalance();
    fetchHistory();
  }, [isFinancial]);

  const fetchBalance = async () => {
    setLoadingBalance(true);
    try {
      const res = await api.get("/api/payments/balance");
      setBalance(res.data);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to load balance.");
    } finally {
      setLoadingBalance(false);
    }
  };

  const fetchHistory = async () => {
    setLoadingHistory(true);
    try {
      const res = await api.get("/api/payments/history");
      setHistory(Array.isArray(res.data) ? res.data : []);
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to load payment history.");
    } finally {
      setLoadingHistory(false);
    }
  };

  const submitPayout = async () => {
    if (!payoutAmount) {
      setPayoutError("Amount is required.");
      return;
    }
    setPayoutSaving(true);
    setPayoutError(null);
    try {
      await api.post("/api/payments/payout", {
        amount: Number(payoutAmount),
        currency: "usd",
        note: payoutNote,
      });
      setPayoutOpen(false);
      setPayoutAmount("");
      setPayoutNote("");
      setSuccessMsg("Payout initiated successfully.");
      fetchBalance();
      fetchHistory();
    } catch (err: any) {
      setPayoutError(err?.response?.data?.error || "Payout failed.");
    } finally {
      setPayoutSaving(false);
    }
  };

  if (!isFinancial) {
    return (
      <Alert severity="error">
        You do not have permission to view financial information.
      </Alert>
    );
  }

  return (
    <Box>
      <Typography variant="h6" fontWeight={700} mb={3}>Payments & Payouts</Typography>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {successMsg && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccessMsg(null)}>{successMsg}</Alert>}

      {/* Balance Cards */}
      <Stack direction={{ xs: "column", sm: "row" }} spacing={2} mb={3}>
        <Paper sx={{ p: 3, flex: 1, borderRadius: 3 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
            <Box>
              <Typography variant="body2" color="text.secondary">Available Balance</Typography>
              {loadingBalance ? (
                <CircularProgress size={20} sx={{ mt: 1 }} />
              ) : (
                balance?.available.map(b => (
                  <Typography key={b.currency} variant="h4" fontWeight={700} color="success.main">
                    ${b.amount.toFixed(2)}
                    <Typography component="span" variant="body2" color="text.secondary" ml={0.5}>
                      {b.currency.toUpperCase()}
                    </Typography>
                  </Typography>
                ))
              )}
            </Box>
            <AccountBalanceWalletIcon sx={{ fontSize: 40, color: "success.light" }} />
          </Stack>
        </Paper>

        <Paper sx={{ p: 3, flex: 1, borderRadius: 3 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
            <Box>
              <Typography variant="body2" color="text.secondary">Pending Balance</Typography>
              {loadingBalance ? (
                <CircularProgress size={20} sx={{ mt: 1 }} />
              ) : (
                balance?.pending.map(b => (
                  <Typography key={b.currency} variant="h4" fontWeight={700} color="warning.main">
                    ${b.amount.toFixed(2)}
                    <Typography component="span" variant="body2" color="text.secondary" ml={0.5}>
                      {b.currency.toUpperCase()}
                    </Typography>
                  </Typography>
                ))
              )}
            </Box>
            <AccountBalanceWalletIcon sx={{ fontSize: 40, color: "warning.light" }} />
          </Stack>
        </Paper>

        <Paper sx={{ p: 3, borderRadius: 3, display: "flex", alignItems: "center", justifyContent: "center" }}>
          <Button
            variant="contained"
            size="large"
            startIcon={<SendIcon />}
            onClick={() => { setPayoutOpen(true); setPayoutError(null); }}
            sx={{ textTransform: "none", fontWeight: 600, px: 3 }}
          >
            Move Funds to Stripe
          </Button>
        </Paper>
      </Stack>

      {/* Transaction History */}
      <Paper sx={{ borderRadius: 3, overflow: "hidden" }}>
        <Stack direction="row" alignItems="center" spacing={1} p={2} sx={{ borderBottom: "1px solid", borderColor: "divider" }}>
          <HistoryIcon color="primary" />
          <Typography variant="subtitle1" fontWeight={600}>Transaction History</Typography>
          <Button size="small" onClick={fetchHistory} sx={{ ml: "auto", textTransform: "none" }}>
            Refresh
          </Button>
        </Stack>

        {loadingHistory ? (
          <Box display="flex" justifyContent="center" p={4}>
            <CircularProgress />
          </Box>
        ) : history.length === 0 ? (
          <Box p={4} textAlign="center">
            <Typography variant="body2" color="text.secondary">No transactions yet.</Typography>
          </Box>
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Date</strong></TableCell>
                  <TableCell><strong>Type</strong></TableCell>
                  <TableCell><strong>Description</strong></TableCell>
                  <TableCell><strong>Status</strong></TableCell>
                  <TableCell align="right"><strong>Amount</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {history.map(tx => (
                  <TableRow key={tx.id} hover>
                    <TableCell>
                      <Typography variant="caption">
                        {new Date(tx.created * 1000).toLocaleDateString("en-US", {
                          month: "short", day: "numeric", year: "numeric"
                        })}
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Chip
                        label={tx.type}
                        color={typeColor(tx.type)}
                        size="small"
                        variant="outlined"
                        sx={{ fontSize: "0.7rem" }}
                      />
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption" color="text.secondary">
                        {tx.description || "—"}
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Chip
                        label={tx.status}
                        color={tx.status === "available" ? "success" : "warning"}
                        size="small"
                        sx={{ fontSize: "0.7rem" }}
                      />
                    </TableCell>
                    <TableCell align="right">
                      <Typography
                        variant="body2"
                        fontWeight={600}
                        color={tx.amount >= 0 ? "success.main" : "error.main"}
                      >
                        {tx.amount >= 0 ? "+" : ""}${Math.abs(tx.amount).toFixed(2)}
                      </Typography>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>

      {/* Payout Dialog */}
      <Dialog open={payoutOpen} onClose={() => setPayoutOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Move Funds to Stripe Account</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <Alert severity="info">
              Funds will be transferred to your connected Stripe account. This action cannot be undone.
            </Alert>
            <TextField
              label="Amount (USD)"
              type="number"
              value={payoutAmount}
              onChange={e => setPayoutAmount(e.target.value ? Number(e.target.value) : "")}
              fullWidth
              inputProps={{ min: 1, step: 0.01 }}
            />
            <TextField
              label="Note (optional)"
              value={payoutNote}
              onChange={e => setPayoutNote(e.target.value)}
              fullWidth
              placeholder="e.g. Monthly payout March 2026"
            />
            {payoutError && <Alert severity="error">{payoutError}</Alert>}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setPayoutOpen(false)} sx={{ textTransform: "none" }}>
            Cancel
          </Button>
          <Button
            variant="contained"
            onClick={submitPayout}
            disabled={payoutSaving}
            sx={{ textTransform: "none", fontWeight: 600 }}
          >
            {payoutSaving ? <CircularProgress size={20} color="inherit" /> : "Confirm Payout"}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default AdminPayments;