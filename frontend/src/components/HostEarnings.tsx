import { useEffect, useState } from "react";
import {
  Alert, Box, Button, Chip, CircularProgress, Paper, Stack, Table, TableBody, TableCell,
  TableHead, TableRow, Typography,
} from "@mui/material";
import api from "../api/client";
import dayjs from "dayjs";

const money = (n: number) => "$" + (n || 0).toFixed(2);

export default function HostEarnings() {
  const [data, setData] = useState<any>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.get("/api/bookings/host/earnings")
      .then((r) => setData(r.data))
      .catch(() => setError("Could not load your earnings right now."));
  }, []);

  const [reqBusy, setReqBusy] = useState(false);

  const requestService = async () => {
    setReqBusy(true);
    try {
      await api.post("/api/bookings/host/service-request");
      const r = await api.get("/api/bookings/host/earnings");
      setData(r.data);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Could not send your request.");
    } finally {
      setReqBusy(false);
    }
  };

  const setup = async () => {
    setBusy(true);
    try {
      const r = await api.post("/api/bookings/host/payout-setup");
      window.location.href = r.data.url;
    } catch (e: any) {
      setError(e?.response?.data?.error || "Could not start payout setup.");
      setBusy(false);
    }
  };

  if (error) return <Alert severity="warning" sx={{ mb: 3 }}>{error}</Alert>;
  if (!data) return <Box sx={{ mb: 3 }}><CircularProgress size={24} /></Box>;

  return (
    <Box sx={{ mb: 3 }}>
      <Typography variant="h6" fontWeight={700} mb={1.5}>Earnings and payouts</Typography>
      <Stack direction={{ xs: "column", sm: "row" }} spacing={2} sx={{ mb: 2 }}>
        <Paper variant="outlined" sx={{ p: 2, flex: 1, borderRadius: 2 }}>
          <Typography variant="caption" color="text.secondary">Ready to pay out</Typography>
          <Typography variant="h5" fontWeight={800} color="success.main">{money(data.payable)}</Typography>
        </Paper>
        <Paper variant="outlined" sx={{ p: 2, flex: 1, borderRadius: 2 }}>
          <Typography variant="caption" color="text.secondary">Pending ({data.holdDays} days after trip ends)</Typography>
          <Typography variant="h5" fontWeight={800}>{money(data.pending)}</Typography>
        </Paper>
        <Paper variant="outlined" sx={{ p: 2, flex: 1, borderRadius: 2 }}>
          <Typography variant="caption" color="text.secondary">Paid to you</Typography>
          <Typography variant="h5" fontWeight={800}>{money(data.paid)}</Typography>
        </Paper>
      </Stack>

      {!data.payoutsEnabled && (
        <Alert severity="info" sx={{ mb: 2 }}
          action={<Button color="inherit" size="small" disabled={busy} onClick={setup}>
            {data.hasAccount ? "Finish setup" : "Set up payouts"}
          </Button>}>
          {data.hasAccount
            ? "Your payout setup isn't finished yet. Finish it with Stripe so we can pay you."
            : "Add your bank details with Stripe so we can send your earnings. It takes about 5 minutes."}
        </Alert>
      )}

      <Paper variant="outlined" sx={{ p: 2, mb: 2, borderRadius: 2 }}>
        <Stack direction={{ xs: "column", sm: "row" }} spacing={2} alignItems={{ sm: "center" }}>
          <Box sx={{ flex: 1 }}>
            <Typography variant="subtitle1" fontWeight={700}>
              {data.serviceLevel === "FULL" ? "You are on Full service" : "Full service (trial)"}
            </Typography>
            <Typography variant="body2" color="text.secondary">
              {data.serviceLevel === "FULL"
                ? "MCR cleans and preps your car for every trip and keeps " + data.commissionRate + "% of each booking. Insurance stays with you and the renter."
                : "Want us to do the work? MCR cleans and preps your car for every trip and keeps " + data.fullServiceCommission + "%, so you keep " + (100 - data.fullServiceCommission) + "% before card processing. Insurance stays with you and the renter. It applies to bookings made after we approve it."}
            </Typography>
            {data.serviceLevel !== "FULL" && data.serviceRequestStatus === "DECLINED" && (
              <Typography variant="caption" color="text.secondary">Your last request was not approved. You can ask again.</Typography>
            )}
          </Box>
          {data.serviceLevel !== "FULL" && (data.serviceRequestStatus === "PENDING"
            ? <Chip color="warning" label="Request sent, waiting for approval" />
            : <Button variant="outlined" disabled={reqBusy} onClick={requestService}>Request Full service</Button>)}
        </Stack>
      </Paper>

      <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
        Each booking pays your share of the rental price: MCR keeps {data.commissionRate}% and the card processing fee is
        taken from your share. Taxes, deposits, tolls and damage charges are not included.
      </Typography>

      {data.earnings.length === 0 ? (
        <Alert severity="info">No earnings yet. They appear here once a booking on your car is confirmed.</Alert>
      ) : (
        <Paper variant="outlined" sx={{ borderRadius: 2, overflowX: "auto" }}>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Car</TableCell>
                <TableCell>Trip ended</TableCell>
                <TableCell align="right">Rental</TableCell>
                <TableCell align="right">MCR fee</TableCell>
                <TableCell align="right">Card fee</TableCell>
                <TableCell align="right">You earn</TableCell>
                <TableCell>Status</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {data.earnings.map((e: any) => (
                <TableRow key={e.id}>
                  <TableCell>{e.vehicleName || "Vehicle"}</TableCell>
                  <TableCell>{e.tripEnd ? dayjs(e.tripEnd).format("MMM D, YYYY") : ""}</TableCell>
                  <TableCell align="right">{money(e.gross)}</TableCell>
                  <TableCell align="right">-{money(e.commission)}</TableCell>
                  <TableCell align="right">-{money(e.stripeFee)}</TableCell>
                  <TableCell align="right"><b>{money(e.net)}</b></TableCell>
                  <TableCell>
                    <Chip size="small" label={e.status === "PAYABLE" ? "READY" : e.status}
                      color={e.status === "PAID" ? "success" : e.status === "PAYABLE" ? "primary" : "default"} />
                    {e.status === "PENDING" && e.payableAt && (
                      <Typography variant="caption" sx={{ display: "block" }}>
                        pays {dayjs(e.payableAt).format("MMM D")}
                      </Typography>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Paper>
      )}
    </Box>
  );
}
