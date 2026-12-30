import React, { useEffect, useRef, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import {
  Box, Stack, Typography, Button, Divider, Alert, Chip,
  Dialog, DialogTitle, DialogContent, DialogActions,
  TextField, CircularProgress, Paper, Grid, Tab, Tabs,
  IconButton, Card, CardContent, CardMedia,
  FormControlLabel, Checkbox
} from "@mui/material";
import ArrowBackIcon      from "@mui/icons-material/ArrowBack";
import ChatIcon           from "@mui/icons-material/Chat";
import SendIcon           from "@mui/icons-material/Send";
import ContentCopyIcon    from "@mui/icons-material/ContentCopy";
import CheckCircleIcon    from "@mui/icons-material/CheckCircle";
import UploadIcon         from "@mui/icons-material/Upload";
import DescriptionIcon    from "@mui/icons-material/Description";
import PaymentsIcon       from "@mui/icons-material/Payments";
import PhotoCameraIcon    from "@mui/icons-material/PhotoCamera";
import VerifiedUserIcon   from "@mui/icons-material/VerifiedUser";
import PersonAddIcon      from "@mui/icons-material/PersonAdd";
import RefreshIcon        from "@mui/icons-material/Refresh";
import api from "../../api/client";
import dayjs from "dayjs";

const statusColor = (s: string): any => {
  const m: any = { CONFIRMED: "success", REQUESTED: "warning", CANCELLED: "error",
    REJECTED: "error", COMPLETED: "info", LICENSE_REVIEW: "warning" };
  return m[s] || "default";
};

const AdminBookingDetail: React.FC = () => {
  const { bookingId } = useParams<{ bookingId: string }>();
  const navigate = useNavigate();
  const [tab, setTab] = useState(0);

  // Booking data
  const [booking,   setBooking]   = useState<any>(null);
  const [contract,  setContract]  = useState<any>(null);
  const [photos,    setPhotos]    = useState<string[]>([]);
  const [loading,   setLoading]   = useState(true);
  const [error,     setError]     = useState<string | null>(null);
  const [success,   setSuccess]   = useState<string | null>(null);
  const [depositLoading, setDepositLoading] = useState(false);
  const [depositDone,    setDepositDone]    = useState(false);
  const [editDepositOpen,  setEditDepositOpen]  = useState(false);
  const [newDepositAmount, setNewDepositAmount] = useState("100");
  const [depositSaving,    setDepositSaving]    = useState(false);
  const [resending,        setResending]        = useState(false);
  const [swapOpen,         setSwapOpen]         = useState(false);
  const [receiptOpen,      setReceiptOpen]      = useState(false);
  const [receiptAmount,    setReceiptAmount]    = useState("");
  const [receiptMethod,    setReceiptMethod]    = useState("CashApp");
  const [receiptNote,      setReceiptNote]      = useState("");
  const [receiptSending,   setReceiptSending]   = useState(false);
  const [invoiceOpen,      setInvoiceOpen]      = useState(false);
  const [invoiceAmount,    setInvoiceAmount]    = useState("");
  const [invoiceDesc,      setInvoiceDesc]      = useState("");
  const [invoiceSending,   setInvoiceSending]   = useState(false);
  const [invoiceBalanceOnly, setInvoiceBalanceOnly] = useState(false);
  const [invoiceDays,      setInvoiceDays]      = useState("1");
  const [invoiceNextDate,  setInvoiceNextDate]  = useState("");
  const [receiptReview,    setReceiptReview]    = useState(true);
  const [swapVehicles,     setSwapVehicles]     = useState<any[]>([]);
  const [swapLoading,      setSwapLoading]      = useState(false);
  const [swapReason,       setSwapReason]       = useState("");
  const [selectedSwapId,   setSelectedSwapId]   = useState("");
  const [swapPriceOption,  setSwapPriceOption]  = useState<"same"|"charge">("same");
  const [checkoutOpen,     setCheckoutOpen]     = useState(false);
  const [checkoutLoading,  setCheckoutLoading]  = useState(false);
  const [depositAction,    setDepositAction]    = useState<"release"|"keep"|"partial">("release");
  const [partialRefund,    setPartialRefund]    = useState("");
  const [refundRentalOpen, setRefundRentalOpen] = useState(false);
  const [refundRentalAmt,  setRefundRentalAmt]  = useState("");
  const [refundRentalNote, setRefundRentalNote] = useState("");
  const [refundRentalLoading, setRefundRentalLoading] = useState(false);
  const [subscribeOpen, setSubscribeOpen] = useState(false);
  const [subscribePrice, setSubscribePrice] = useState("");
  const [subscribeLoading, setSubscribeLoading] = useState(false);
  const [refundInvoiceId,  setRefundInvoiceId]  = useState("");
  const [checkoutCharge,   setCheckoutCharge]   = useState("");
  const [checkoutChargeDesc, setCheckoutChargeDesc] = useState("");
  const [checkoutNotes,    setCheckoutNotes]    = useState("");
  const [partialRefundNote, setPartialRefundNote] = useState("");
  const [charges,        setCharges]        = useState<any[]>([]);
  const [chargesLoading, setChargesLoading] = useState(false);
  const [messages,       setMessages]       = useState<any[]>([]);
  const [msgInput,       setMsgInput]       = useState("");
  const [msgSending,     setMsgSending]     = useState(false);
  const [chargeType,     setChargeType]     = useState("TOLL");
  const [chargeAmount,   setChargeAmount]   = useState("");
  const [chargeDesc,     setChargeDesc]     = useState("");
  const [chargeNotes,    setChargeNotes]    = useState("");
  const [chargeSaving,   setChargeSaving]   = useState(false);
  const [chargeSuccess,  setChargeSuccess]  = useState<string|null>(null);
  const [chargeError,    setChargeError]    = useState<string|null>(null);

  // Contract form
  const [renterName,    setRenterName]    = useState("");
  const [renterEmail,   setRenterEmail]   = useState("");
  const [renterPhone,   setRenterPhone]   = useState("");
  const [renterLicense, setRenterLicense] = useState("");
  const [licenseState,  setLicenseState]  = useState("TX");
  const [cashPaid,      setCashPaid]      = useState("0");
  const [cardPaid,      setCardPaid]      = useState("0");
  const [specialTerms,  setSpecialTerms]  = useState("");
  const [signingUrl,    setSigningUrl]    = useState<string | null>(null);
  const [generating,    setGenerating]    = useState(false);

  // Payment recording
  const [payType,    setPayType]    = useState("CASH");
  const [payAmount,  setPayAmount]  = useState("");
  const [payRef,     setPayRef]     = useState("");
  const [payNotes,   setPayNotes]   = useState("");
  const [recording,  setRecording]  = useState(false);

  // Photo upload
  const fileRef = useRef<HTMLInputElement>(null);
  const [photoNotes,    setPhotoNotes]    = useState("");
  const [uploading,     setUploading]     = useState(false);

  // ID verification
  const [verifySession, setVerifySession] = useState("");
  const [verifyStatus,  setVerifyStatus]  = useState("verified");
  const [linking,       setLinking]       = useState(false);
  const [contractHtml,  setContractHtml]  = useState<string | null>(null);
  const [previewOpen,   setPreviewOpen]   = useState(false);

  const [vehicleName, setVehicleName] = useState("");
  const [customerUser, setCustomerUser] = useState<any>(null);
  const [editDatesOpen, setEditDatesOpen] = useState(false);
  const [editStart,     setEditStart]     = useState("");
  const [editEnd,       setEditEnd]       = useState("");
  const [editPickup,    setEditPickup]    = useState("");
  const [editDropoff,   setEditDropoff]   = useState("");
  const [savingDates,   setSavingDates]   = useState(false);
  const [sendingEmail, setSendingEmail] = useState(false);
  const [alreadySigned, setAlreadySigned] = useState(false);
  const [customTotal, setCustomTotal] = useState("");

  const load = async () => {
    if (!bookingId) return;
    setLoading(true);
    try {
      const [bRes, cRes, pRes] = await Promise.all([
        api.get(`/api/bookings/${bookingId}`),
        api.get(`/api/admin/bookings/${bookingId}/contract`).catch(() => ({ data: [] })),
        api.get(`/api/admin/bookings/${bookingId}/photos`).catch(() => ({ data: { photos: [] } })),
      ]);
      setBooking(bRes.data);
      if (bRes.data?.vehicleId) {
        api.get(`/api/vehicles/${bRes.data.vehicleId}`)
          .then(r => setVehicleName(`${r.data.year} ${r.data.make} ${r.data.model}`))
          .catch(() => {});
      }
      if (bRes.data?.userId) {
        api.get(`/api/auth/admin/users/${bRes.data.userId}`)
          .then(r => {
            setCustomerUser(r.data);
            setRenterName(prev => prev || r.data.name || r.data.fullName || r.data.email || "");
            setRenterEmail(prev => prev || r.data.email || "");
            setRenterPhone(prev => prev || r.data.phone || "");
          })
          .catch(() => {});
      }
      const contracts = Array.isArray(cRes.data) ? cRes.data : [];
      if (contracts.length > 0) {
        const c = contracts[contracts.length - 1];
        setContract(c);
        setRenterName(c.renterName || "");
        setRenterEmail(c.renterEmail || "");
        setRenterPhone(c.renterPhone || "");
        setRenterLicense(c.renterLicenseNumber || "");
        setLicenseState(c.renterLicenseState || "TX");
        setCashPaid(String(c.cashPaid || 0));
        setCardPaid(String(c.cardPaid || 0));
        if (c.totalAmount) setCustomTotal(String(c.totalAmount));
      }
      setPhotos(pRes.data.photos || []);
    } catch (e) {
      setError("Failed to load booking details");
    } finally { setLoading(false); }
  };

  useEffect(() => { load(); }, [bookingId]);

  const generateContract = async () => {
    setGenerating(true); setError(null);
    try {
      const res = await api.post(`/api/admin/bookings/${bookingId}/contract/generate`, {
        vehicleName:          vehicleName || booking?.vehicleId || "",
        renterName, renterEmail, renterPhone,
        renterLicenseNumber:  renterLicense,
        renterLicenseState:   licenseState,
        cashPaid:             parseFloat(cashPaid) || 0,
        cardPaid:             parseFloat(cardPaid) || 0,
        customTotal:          parseFloat(customTotal) || 0,
        specialTerms,
      });
      setSigningUrl(res.data.signingUrl);
      setSuccess("Contract generated! Copy the signing link and send it to the customer.");
      load();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to generate contract");
    } finally { setGenerating(false); }
  };

  const recordPayment = async () => {
    if (!payAmount) return;
    setRecording(true); setError(null);
    try {
      await api.post(`/api/admin/bookings/${bookingId}/payments/record`, {
        type: payType, amount: parseFloat(payAmount),
        reference: payRef, notes: payNotes
      });
      setSuccess("Payment recorded successfully");
      setPayAmount(""); setPayRef(""); setPayNotes("");
      load();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to record payment");
    } finally { setRecording(false); }
  };

  const uploadPhotos = async (files: FileList) => {
    setUploading(true); setError(null);
    try {
      const fd = new FormData();
      Array.from(files).forEach(f => fd.append("files", f));
      if (photoNotes) fd.append("notes", photoNotes);
      await api.post(`/api/admin/bookings/${bookingId}/photos`, fd,
        { headers: { "Content-Type": "multipart/form-data" } });
      setSuccess(`${files.length} photo(s) uploaded successfully`);
      load();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Upload failed");
    } finally { setUploading(false); }
  };

  const linkIdVerification = async () => {
    if (!verifySession) return;
    setLinking(true); setError(null);
    try {
      await api.post(`/api/admin/bookings/${bookingId}/id-verify`, {
        sessionId: verifySession, status: verifyStatus
      });
      setSuccess("ID verification linked successfully");
      load();
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to link verification");
    } finally { setLinking(false); }
  };

  const copyToClipboard = (text: string) => {
    navigator.clipboard.writeText(text);
    setSuccess("Copied to clipboard!");
  };

  // Convert admin-picked date (yyyy-MM-dd) to dropoff time CST
  // Uses booking dropoffTime if available, otherwise defaults to 7am CST (12:00Z)
  const toSixPmCST = (dateStr: string): string => {
    const dropoff = booking?.dropoffTime || "07:00";
    const [hours, minutes] = dropoff.split(":").map(Number);
    // Convert CST (UTC-5 CDT / UTC-6 CST) to UTC — use UTC-5 for CDT
    const utcHour = (hours + 5) % 24;
    const nextDay = (hours + 5) >= 24;
    const d = new Date(dateStr + "T00:00:00Z");
    if (nextDay) d.setUTCDate(d.getUTCDate() + 1);
    d.setUTCHours(utcHour, minutes, 0, 0);
    return d.toISOString();
  };

  if (loading) return <Box display="flex" justifyContent="center" pt={8}><CircularProgress/></Box>;
  if (!booking) return <Alert severity="error">Booking not found</Alert>;

  const fmt = (iso: string) => dayjs(iso).format("MMM D, YYYY");
  const fmtTime = (t: string) => {
    if (!t) return "";
    const [h, m] = t.split(":").map(Number);
    return `${h%12||12}:${m.toString().padStart(2,"0")} ${h>=12?"PM":"AM"}`;
  };

  const sendAdminMessage = async () => {
    if (!msgInput.trim()) return;
    setMsgSending(true);
    try {
      const res = await api.post(`/api/bookings/${bookingId}/audit/messages`, { content: msgInput });
      setMessages((prev: any[]) => [...prev, res.data]);
      setMsgInput("");
    } catch { setError("Failed to send message."); }
    finally { setMsgSending(false); }
  };

  return (
    <Box sx={{ maxWidth: 1100, mx: "auto", px: { xs: 1, md: 3 }, py: 3 }}>

      {/* Header */}
      <Stack spacing={1.5} mb={2}>
        <Stack direction="row" alignItems="center" spacing={1}>
          <IconButton onClick={() => navigate("/admin")} size="small"
            sx={{ border: "1px solid", borderColor: "divider", borderRadius: 1.5 }}>
            <ArrowBackIcon fontSize="small"/>
          </IconButton>
          <Box flex={1} minWidth={0}>
            <Typography variant="h6" fontWeight={700} noWrap>
              Booking #{booking.id?.slice(-8).toUpperCase()}
            </Typography>
            <Stack direction="row" spacing={0.5} mt={0.5} flexWrap="wrap" useFlexGap>
              <Chip label={booking.status} color={statusColor(booking.status)} size="small"/>
              <Chip label={booking.rentalType || "DAILY"} size="small" variant="outlined"/>
            </Stack>
          </Box>
          <IconButton onClick={load} size="small"
            sx={{ border: "1px solid", borderColor: "divider", borderRadius: 1.5 }}>
            <RefreshIcon fontSize="small"/>
          </IconButton>
        </Stack>
        <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
          <Button variant="outlined" size="small"
            onClick={() => {
              setEditStart(booking.startDate ? booking.startDate.substring(0,10) : "");
              setEditEnd(booking.endDate ? booking.endDate.substring(0,10) : "");
              setEditPickup(booking.pickupTime || "09:00");
              setEditDropoff(booking.dropoffTime || "09:00");
              setEditDatesOpen(true);
            }}
            sx={{ textTransform: "none", fontSize: "0.8rem" }}>
            ✏️ Edit dates
          </Button>
          <Button variant="outlined" size="small" color="warning"
            onClick={async () => {
              setSwapOpen(true);
              setSwapLoading(true);
              try {
                const r = await api.get("/api/vehicles");
                const available = (Array.isArray(r.data) ? r.data : [])
                  .filter((v: any) => v.id !== booking.vehicleId && v.status === "AVAILABLE");
                setSwapVehicles(available);
              } catch { setSwapVehicles([]); }
              finally { setSwapLoading(false); }
            }}
            sx={{ textTransform: "none", fontSize: "0.8rem" }}>
            🔄 Swap vehicle
          </Button>
        </Stack>
      </Stack>
      <Button variant="outlined" size="small" color="info"
        onClick={() => setReceiptOpen(true)}
        sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1 }}>
        🧾 Send Receipt
      </Button>
      <Button variant="outlined" size="small" color="info"
        sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}
        onClick={async () => {
          try {
            await api.post(`/api/admin/bookings/${booking.id}/send-itemized-receipt`);
            setSuccess("Itemized receipt sent to customer!");
          } catch (e: any) {
            setError(e?.response?.data?.error || "Failed to send itemized receipt.");
          }
        }}>
        📋 Send Itemized Receipt
      </Button>
      <Button variant="outlined" size="small" color="warning"
        sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}
        onClick={async () => {
          try {
            const r = await api.post(`/api/bookings/${booking.id}/audit/identity/start`);
            if (r.data?.verificationUrl) {
              await navigator.clipboard.writeText(r.data.verificationUrl);
              setSuccess("Verification link copied! Paste it to the customer.");
            }
          } catch (e: any) {
            setError(e?.response?.data?.error || "Failed to generate verification link.");
          }
        }}>
        🪪 Copy Verify Link
      </Button>
      <Button variant="outlined" size="small" color="success"
        sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}
        onClick={async () => {
          if (!window.confirm("Mark identity as manually verified for this booking?")) return;
          try {
            await api.post(`/api/bookings/${booking.id}/audit/identity/manual-verify`);
            setSuccess("Identity marked as verified.");
            load();
          } catch (e: any) {
            setError(e?.response?.data?.error || "Failed to mark identity verified.");
          }
        }}>
        ✅ Mark ID Verified
      </Button>
      <Button variant="outlined" size="small" color="secondary"
        onClick={() => {
          setInvoiceAmount(booking.grandTotal?.toFixed(2) || "");
          setInvoiceDesc(`MCR Car Rental — Booking #${booking.id?.slice(-8).toUpperCase()}`);
          setInvoiceNextDate("");
          setInvoiceOpen(true);
        }}
        sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}>
        📄 Generate Invoice
      </Button>
      {booking.autoExtend && (
        <Button variant="outlined" size="small" color="success"
          sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}
          onClick={async () => {
            if (!window.confirm("Trigger auto-extend invoice for this booking now?")) return;
            try {
              const r = await api.post(`/api/admin/bookings/${booking.id}/trigger-auto-extend`);
              setSuccess(`Auto-extend invoice generated! $${r.data.amount?.toFixed(2)} invoice sent to customer.`);
              load();
            } catch (e: any) {
              setError(e?.response?.data?.error || "Failed to trigger auto-extend.");
            }
          }}>
          🔄 Trigger Auto-Extend Now
        </Button>
      )}
      {!booking.stripeSubscriptionId && (
        <Button variant="outlined" size="small" color="secondary"
          sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1, borderColor: "purple", color: "purple" }}
          onClick={() => setSubscribeOpen(true)}>
          🔁 Convert to Weekly Subscription
        </Button>
      )}
      {booking.stripeSubscriptionId && (
        <Button variant="outlined" size="small" color="error"
          sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}
          onClick={async () => {
            if (!window.confirm("Cancel this subscription? Customer will no longer be auto-charged weekly.")) return;
            try {
              await api.post(`/api/admin/bookings/${booking.id}/cancel-subscription`);
              setSuccess("Subscription cancelled.");
              load();
            } catch (e: any) {
              setError(e?.response?.data?.error || "Failed to cancel subscription.");
            }
          }}>
          ❌ Cancel Subscription
        </Button>
      )}
      {booking.depositAmount > 0 && !booking.depositCollected && (
        <Button variant="outlined" size="small" color="warning"
          onClick={async () => {
            if (!window.confirm(`Send deposit request of $${booking.depositAmount?.toFixed(2)} to customer?`)) return;
            try {
              await api.post(`/api/payments/send-deposit-request/${booking.id}`);
              setSuccess("Deposit request sent to customer!");
            } catch (e: any) {
              setError(e?.response?.data?.error || "Failed to send deposit request.");
            }
          }}
          sx={{ textTransform: "none", fontSize: "0.8rem", mt: 1, ml: 1 }}>
          💳 Send Deposit Request
        </Button>
      )}

      {/* Generate Invoice Dialog */}
      <Dialog open={invoiceOpen} onClose={() => setInvoiceOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>📄 Generate Stripe Invoice</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <Alert severity="info">
              Creates a Stripe invoice and emails it to the customer with a Pay Now button.
              The booking will auto-extend when payment is received.
            </Alert>
            {/* Quick collect balance button */}
            {(() => {
              const outstanding = Math.max(0, (booking?.grandTotal || 0) - (booking?.rentalCardPaid || 0) - (booking?.rentalCashPaid || 0));
              return outstanding > 0.01 ? (
                <Alert severity="warning" sx={{ cursor: "pointer" }}
                  onClick={() => {
                    setInvoiceAmount(outstanding.toFixed(2));
                    setInvoiceDesc(`Balance due — Booking #${booking?.id?.slice(-8).toUpperCase()}`);
                    setInvoiceDays("0");
                    setInvoiceNextDate("");
                    setInvoiceBalanceOnly(true);
                  }}>
                  💡 Quick fill: outstanding balance is <strong>${outstanding.toFixed(2)}</strong> — click to pre-fill
                </Alert>
              ) : null;
            })()}
            <TextField label="Amount ($)" type="number" fullWidth size="small"
              value={invoiceAmount} onChange={e => { setInvoiceAmount(e.target.value); setInvoiceBalanceOnly(false); }} />
            <TextField label="Description" fullWidth size="small"
              value={invoiceDesc} onChange={e => setInvoiceDesc(e.target.value)} />
            <TextField label="Days until due" type="number" fullWidth size="small"
              value={invoiceDays} onChange={e => setInvoiceDays(e.target.value)}
              helperText="1 = due tomorrow, 0 = due immediately" />
            <TextField
              label="New end date after payment (optional)"
              type="date"
              fullWidth
              size="small"
              value={invoiceNextDate}
              onChange={e => setInvoiceNextDate(e.target.value)}
              InputLabelProps={{ shrink: true }}
              helperText={
                invoiceNextDate
                  ? `Booking will auto-extend to ${invoiceNextDate} at ${booking?.dropoffTime || "07:00"} CST when paid`
                  : "If left blank, defaults to current end date + 1 day at 6pm CST"
              }
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setInvoiceOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" disabled={invoiceSending || !invoiceAmount}
            sx={{ textTransform: "none", fontWeight: 700 }}
            onClick={async () => {
              setInvoiceSending(true);
              try {
                const r = await api.post(`/api/admin/bookings/${booking.id}/generate-invoice`, {
                  amount:       parseFloat(invoiceAmount),
                  description:  invoiceDesc,
                  daysUntilDue: parseInt(invoiceDays) || 1,
                  balanceOnly:  invoiceBalanceOnly,
                  nextEndDate: invoiceNextDate ? ((): string => {
                    // KEEP_RETURN_TIME: same time of day (Central) as the booking's current return time
                    let hh = 18, mm = 0;
                    if (booking?.endDate) {
                      const parts = new Intl.DateTimeFormat("en-GB", { timeZone: "America/Chicago", hour: "2-digit", minute: "2-digit", hour12: false }).formatToParts(new Date(booking.endDate));
                      hh = Number(parts.find(x => x.type === "hour")?.value) % 24;
                      mm = Number(parts.find(x => x.type === "minute")?.value);
                    }
                    const [yy, mo, dd] = invoiceNextDate.split("-").map(Number);
                    const guess = new Date(Date.UTC(yy, mo - 1, dd, hh, mm));
                    const chi = new Date(guess.toLocaleString("en-US", { timeZone: "America/Chicago" }));
                    const utc = new Date(guess.toLocaleString("en-US", { timeZone: "UTC" }));
                    return new Date(guess.getTime() + (utc.getTime() - chi.getTime())).toISOString();
                  })() : ""
                });
                setInvoiceOpen(false);
                setInvoiceNextDate("");
                if (r.data.status === "existing") {
                  setSuccess(`Open invoice already exists. ID: ${r.data.invoiceId}${r.data.invoiceUrl ? " — " + r.data.invoiceUrl : ""}`);
                } else {
                  setSuccess(
                    `Invoice sent to customer for $${invoiceAmount}. ` +
                    `Auto-extends to: ${r.data.autoExtendsTo ? new Date(r.data.autoExtendsTo).toLocaleDateString("en-US", { month: "short", day: "numeric", timeZone: "America/Chicago" }) + " (same return time)" : "endDate+1day"}`
                  );
                }
                load();
              } catch (e: any) {
                setError(e?.response?.data?.error || "Failed to generate invoice.");
              } finally { setInvoiceSending(false); }
            }}>
            {invoiceSending ? <CircularProgress size={20} color="inherit" /> : "Send Invoice"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Send Receipt Dialog */}
      <Dialog open={receiptOpen} onClose={() => setReceiptOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle fontWeight={700}>🧾 Send Custom Receipt</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <Alert severity="info">
              Send a receipt email to the customer for any payment or refund not processed through the system.
            </Alert>
            <TextField label="Amount ($)" type="number" fullWidth size="small"
              value={receiptAmount} onChange={e => setReceiptAmount(e.target.value)}
              placeholder="e.g. 100.00" />
            <TextField select label="Payment Method" fullWidth size="small"
              value={receiptMethod} onChange={e => setReceiptMethod(e.target.value)}
              SelectProps={{ native: true }}>
              {["CashApp", "Zelle", "Venmo", "Cash", "Card", "Bank Transfer", "Other"].map(m => (
                <option key={m} value={m}>{m}</option>
              ))}
            </TextField>
            <TextField label="Note (optional)" multiline rows={2} fullWidth size="small"
              value={receiptNote} onChange={e => setReceiptNote(e.target.value)}
              placeholder="e.g. Security deposit refund, partial refund for early return..." />
            <FormControlLabel
              control={<Checkbox checked={receiptReview} onChange={e => setReceiptReview(e.target.checked)} color="primary" size="small" />}
              label={<Typography variant="body2">Also send review request email</Typography>}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setReceiptOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" disabled={receiptSending || !receiptAmount}
            sx={{ textTransform: "none", fontWeight: 700 }}
            onClick={async () => {
              setReceiptSending(true);
              try {
                await api.post(`/api/admin/bookings/${booking.id}/send-custom-receipt`, {
                  amount: parseFloat(receiptAmount),
                  method: receiptMethod,
                  note:   receiptNote
                });
                if (receiptReview) {
                  try { await api.post(`/api/admin/bookings/${booking.id}/send-review-request`); } catch {}
                }
                setReceiptOpen(false);
                setReceiptAmount(""); setReceiptMethod("CashApp"); setReceiptNote("");
                setSuccess(`Receipt sent to customer for $${receiptAmount} via ${receiptMethod}`);
              } catch (e: any) {
                setError(e?.response?.data?.error || "Failed to send receipt.");
              } finally { setReceiptSending(false); }
            }}>
            {receiptSending ? <CircularProgress size={20} color="inherit" /> : "Send Receipt"}
          </Button>
        </DialogActions>
      </Dialog>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Booking summary */}
      <Paper variant="outlined" sx={{ p: 2, mb: 3, borderRadius: 2 }}>
        <Grid container spacing={2}>
          <Grid item xs={12} sm={4}>
            <Typography variant="caption" color="text.secondary">Customer</Typography>
            <Typography fontWeight={600}>{booking.userId?.slice(-8)}</Typography>
          </Grid>
          <Grid item xs={12} sm={4}>
            <Typography variant="caption" color="text.secondary">Dates</Typography>
            <Typography fontWeight={600}>
              {fmt(booking.startDate)} → {fmt(booking.endDate)}
            </Typography>
            <Typography variant="caption" color="text.secondary">
              {fmtTime(booking.pickupTime)} → {fmtTime(booking.dropoffTime)}
            </Typography>
          </Grid>
          <Grid item xs={12} sm={4}>
            <Typography variant="caption" color="text.secondary">Amount</Typography>
            <Typography fontWeight={700} color="primary.main" variant="h6">
              ${booking.grandTotal?.toFixed(2)}
            </Typography>
            <Typography variant="caption" color="text.secondary">
              Deposit: ${booking.depositAmount?.toFixed(2)}
            </Typography>
            <Button size="small" variant="outlined" color="success"
              disabled={depositLoading || depositDone}
              sx={{ mt: 1, textTransform: "none", fontSize: "0.75rem" }}
              onClick={async () => {
                if (!window.confirm(`Release $${booking.depositAmount?.toFixed(2)} deposit for this booking?`)) return;
                setDepositLoading(true); setError(null);
                try {
                  const r = await api.post(`/api/payments/deposit-refund/${booking.id}`);
                  setDepositDone(true);
                  setSuccess(`Deposit ${r.data.status} successfully. Customer email sent.`);
                } catch (e: any) {
                  setError(e?.response?.data?.error || "Failed to release deposit.");
                } finally { setDepositLoading(false); }
              }}>
              {depositLoading ? "Releasing..." : depositDone ? "✅ Deposit Released" : "Release Deposit"}
            </Button>
            <Button size="small" variant="outlined" color="warning"
              sx={{ mt: 1, ml: 1, textTransform: "none", fontSize: "0.75rem" }}
              onClick={() => { setNewDepositAmount(booking.depositAmount?.toFixed(2) || "100"); setEditDepositOpen(true); }}>
              ✏️ Edit Deposit
            </Button>
            <Button size="small" variant="outlined" color="secondary"
              sx={{ mt: 1, ml: 1, textTransform: "none", fontSize: "0.75rem" }}
              onClick={async () => {
                const rate = window.prompt("Set custom weekly rate (leave blank to clear):", booking.customWeeklyRate?.toFixed(2) || "");
                if (rate === null) return;
                try {
                  await api.put(`/api/bookings/${booking.id}`, {
                    customWeeklyRate: rate.trim() === "" ? null : parseFloat(rate),
                    taxRate: rate.trim() === "" ? 8.25 : 0.0
                  });
                  setSuccess(rate.trim() === "" ? "Custom rate cleared." : `Custom weekly rate set to $${parseFloat(rate).toFixed(2)}/wk`);
                  load();
                } catch (e: any) {
                  setError(e?.response?.data?.error || "Failed to set custom rate.");
                }
              }}>
              💲 {booking.customWeeklyRate ? `Custom: $${booking.customWeeklyRate?.toFixed(2)}/wk` : "Set Custom Rate"}
            </Button>
            <Button size="small" variant="outlined" color="error"
              sx={{ mt: 1, ml: 1, textTransform: "none", fontSize: "0.75rem" }}
              onClick={() => setRefundRentalOpen(true)}>
              💸 Refund Rental
            </Button>

            {(booking.status === "CONFIRMED" || booking.status === "ACTIVE") && (
              <Button size="small" variant="contained" color="success"
                sx={{ mt: 1, ml: 1, textTransform: "none", fontSize: "0.75rem", fontWeight: 700 }}
                onClick={() => { setDepositAction("release"); setPartialRefund(""); setCheckoutCharge(""); setCheckoutChargeDesc(""); setCheckoutNotes(""); setCheckoutOpen(true); }}>
                🚗 Check Out
              </Button>
            )}

            {/* Refund Rental Dialog */}
            <Dialog open={refundRentalOpen} onClose={() => setRefundRentalOpen(false)} maxWidth="xs" fullWidth>
              <DialogTitle fontWeight={700}>💸 Refund Rental Payment</DialogTitle>
              <DialogContent>
                <Stack spacing={2} mt={1}>
                  <Typography variant="body2" color="text.secondary">
                    Total rental paid: <strong>${booking.rentalCardPaid?.toFixed(2)}</strong>
                  </Typography>
                  <TextField label="Stripe Payment ID (optional)" fullWidth size="small"
                    value={refundInvoiceId || ""} onChange={e => setRefundInvoiceId(e.target.value)}
                    placeholder="e.g. pi_3U1... or in_1X... (leave blank to refund latest payment)"/>
                  <TextField label="Refund Amount ($)" type="number" fullWidth size="small"
                    value={refundRentalAmt} onChange={e => setRefundRentalAmt(e.target.value)}
                    placeholder="e.g. 56.29"/>
                  <TextField label="Reason for refund" fullWidth size="small" multiline rows={2}
                    value={refundRentalNote} onChange={e => setRefundRentalNote(e.target.value)}
                    placeholder="e.g. Extension refund, early return..."/>
                </Stack>
              </DialogContent>
              <DialogActions sx={{ px: 3, pb: 2 }}>
                <Button onClick={() => setRefundRentalOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
                <Button variant="contained" color="error" disabled={!refundRentalAmt || refundRentalLoading}
                  sx={{ textTransform: "none", fontWeight: 700 }}
                  onClick={async () => {
                    if (!window.confirm(`Refund $${refundRentalAmt} to customer?`)) return;
                    setRefundRentalLoading(true);
                    try {
                      await api.post(`/api/payments/refund-rental/${booking.id}`, {
                        amount: parseFloat(refundRentalAmt),
                        note: refundRentalNote,
                        ...(refundInvoiceId ? { invoiceId: refundInvoiceId } : {})
                      });
                      setSuccess(`Refund of $${refundRentalAmt} processed successfully.`);
                      setRefundRentalOpen(false);
                      setRefundRentalAmt(""); setRefundRentalNote(""); setRefundInvoiceId("");
                      load();
                    } catch (e: any) {
                      setError(e?.response?.data?.error || "Refund failed.");
                    } finally { setRefundRentalLoading(false); }
                  }}>
                  {refundRentalLoading ? <CircularProgress size={20} color="inherit"/> : "Process Refund"}
                </Button>
              </DialogActions>
            </Dialog>

            {/* Subscribe Dialog */}
            <Dialog open={subscribeOpen} onClose={() => setSubscribeOpen(false)} maxWidth="xs" fullWidth>
              <DialogTitle fontWeight={700}>🔁 Convert to Weekly Subscription</DialogTitle>
              <DialogContent>
                <Stack spacing={2} mt={1}>
                  <Typography variant="body2" color="text.secondary">
                    Customer will be automatically charged every week. Current daily rate: <strong>${booking.dailyRate?.toFixed(2)}/day</strong> (${(booking.dailyRate * 7)?.toFixed(2)}/week)
                  </Typography>
                  <TextField label="Weekly subscription price ($)" type="number" fullWidth size="small"
                    value={subscribePrice} onChange={e => setSubscribePrice(e.target.value)}
                    placeholder={`e.g. ${(booking.dailyRate * 7)?.toFixed(2)}`}/>
                  <Typography variant="caption" color="text.secondary">
                    Customer will receive an email with the subscription confirmation. Card on file will be charged weekly.
                  </Typography>
                </Stack>
              </DialogContent>
              <DialogActions sx={{ px: 3, pb: 2 }}>
                <Button onClick={() => setSubscribeOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
                <Button variant="contained" disabled={!subscribePrice || subscribeLoading}
                  sx={{ textTransform: "none", fontWeight: 700, backgroundColor: "purple" }}
                  onClick={async () => {
                    setSubscribeLoading(true);
                    try {
                      const r = await api.post(`/api/admin/bookings/${booking.id}/create-subscription`, {
                        weeklyPrice: parseFloat(subscribePrice)
                      });
                      setSuccess(`Weekly subscription created! Customer will be charged $${subscribePrice}/week automatically.`);
                      setSubscribeOpen(false);
                      setSubscribePrice("");
                      load();
                    } catch (e: any) {
                      setError(e?.response?.data?.error || "Failed to create subscription.");
                    } finally { setSubscribeLoading(false); }
                  }}>
                  {subscribeLoading ? <CircularProgress size={20} color="inherit"/> : "Create Subscription"}
                </Button>
              </DialogActions>
            </Dialog>

            {/* Check Out Dialog */}
            <Dialog open={checkoutOpen} onClose={() => setCheckoutOpen(false)} maxWidth="sm" fullWidth>
              <DialogTitle sx={{ fontWeight: 700 }}>🚗 Check Out — Vehicle Return</DialogTitle>
              <DialogContent>
                <Stack spacing={2.5} mt={1}>
                  <Alert severity="info">
                    Booking <strong>#{booking?.id?.slice(-8).toUpperCase()}</strong> · Deposit: <strong>${booking?.depositAmount?.toFixed(2)}</strong>
                  </Alert>
                  <Stack spacing={1}>
                    <Typography variant="subtitle2" fontWeight={700}>Deposit Action</Typography>
                    {[
                      { value: "release", label: "✅ Release Deposit — No issues, return full deposit" },
                      { value: "keep",    label: "🔒 Keep Deposit — Vehicle damaged, keep full deposit" },
                      { value: "partial", label: "⚡ Partial Refund — Return part of deposit" },
                    ].map(opt => (
                      <Box key={opt.value} onClick={() => setDepositAction(opt.value as any)}
                        sx={{ p: 1.5, borderRadius: 2, border: "2px solid",
                          borderColor: depositAction === opt.value ? "primary.main" : "divider",
                          cursor: "pointer", backgroundColor: depositAction === opt.value ? "primary.50" : "transparent" }}>
                        <Typography variant="body2">{opt.label}</Typography>
                      </Box>
                    ))}
                  </Stack>
                  {depositAction === "partial" && (
                    <Stack spacing={1.5}>
                      <TextField label="Refund Amount ($)" type="number" fullWidth size="small"
                        value={partialRefund} onChange={e => setPartialRefund(e.target.value)}
                        helperText={`Max: $${booking?.depositAmount?.toFixed(2)}`} />
                      <TextField label="Reason for partial refund" fullWidth size="small" multiline rows={2}
                        value={partialRefundNote} onChange={e => setPartialRefundNote(e.target.value)}
                        placeholder="e.g. Minor cleaning fee deducted..." />
                    </Stack>
                  )}
                  <Stack spacing={1}>
                    <Typography variant="subtitle2" fontWeight={700}>Additional Charge (optional)</Typography>
                    <Stack direction="row" spacing={1}>
                      <TextField label="Amount ($)" type="number" size="small" sx={{ flex: 1 }}
                        value={checkoutCharge} onChange={e => setCheckoutCharge(e.target.value)} />
                      <TextField label="Description" size="small" sx={{ flex: 2 }}
                        value={checkoutChargeDesc} onChange={e => setCheckoutChargeDesc(e.target.value)}
                        placeholder="e.g. Fuel charge, late fee" />
                    </Stack>
                  </Stack>
                  <TextField label="Internal Notes (optional)" multiline rows={2} fullWidth size="small"
                    value={checkoutNotes} onChange={e => setCheckoutNotes(e.target.value)}
                    placeholder="Vehicle condition, mileage out..." />
                </Stack>
              </DialogContent>
              <DialogActions sx={{ px: 3, pb: 2 }}>
                <Button onClick={() => setCheckoutOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
                <Button variant="contained" color="success" disabled={checkoutLoading}
                  sx={{ textTransform: "none", fontWeight: 700 }}
                  onClick={async () => {
                    setCheckoutLoading(true);
                    try {
                      await api.put(`/api/bookings/${booking.id}`, { status: "COMPLETED" });
                      if (depositAction === "release") {
                        try { await api.post(`/api/payments/deposit-refund/${booking.id}`); } catch {}
                      } else if (depositAction === "partial" && parseFloat(partialRefund) > 0) {
                        try { await api.post(`/api/payments/deposit-refund/${booking.id}`, { amount: parseFloat(partialRefund) }); } catch {}
                      }
                      if (parseFloat(checkoutCharge) > 0 && checkoutChargeDesc.trim()) {
                        try {
                          await api.post(`/api/admin/bookings/${booking.id}/charges`, {
                            type: "DAMAGE", amount: parseFloat(checkoutCharge),
                            description: checkoutChargeDesc, sendPaymentLink: true
                          });
                        } catch {}
                      }
                      try {
                        await api.post(`/api/admin/bookings/${booking.id}/send-checkout-receipt`, {
                          depositAction, partialRefundAmount: parseFloat(partialRefund) || 0,
                          partialRefundNote, additionalCharge: parseFloat(checkoutCharge) || 0,
                          additionalChargeDesc: checkoutChargeDesc, notes: checkoutNotes
                        });
                      } catch {}
                      try { await api.post(`/api/admin/bookings/${booking.id}/send-review-request`); } catch {}
                      setBooking((b: any) => ({ ...b, status: "COMPLETED" }));
                      setDepositDone(depositAction === "release" || depositAction === "partial");
                      setCheckoutOpen(false);
                      setSuccess(`✅ Check out complete. Deposit: ${depositAction}${parseFloat(checkoutCharge) > 0 ? ` · Additional charge $${checkoutCharge} sent.` : ""}`);
                    } catch (e: any) {
                      setError(e?.response?.data?.error || "Checkout failed.");
                    } finally { setCheckoutLoading(false); }
                  }}>
                  {checkoutLoading ? <CircularProgress size={20} color="inherit" /> : "✅ Complete Check Out"}
                </Button>
              </DialogActions>
            </Dialog>

            {/* Vehicle Swap Dialog */}
            <Dialog open={swapOpen} onClose={() => setSwapOpen(false)} maxWidth="sm" fullWidth>
              <DialogTitle sx={{ fontWeight: 700 }}>🔄 Swap Vehicle</DialogTitle>
              <DialogContent>
                <Stack spacing={2} mt={1}>
                  <Alert severity="warning">
                    This will reassign the booking to a different vehicle. The customer will be notified by email.
                  </Alert>
                  <TextField label="Reason for swap" fullWidth size="small" multiline rows={2}
                    value={swapReason} onChange={e => setSwapReason(e.target.value)}
                    placeholder="e.g. Vehicle breakdown, maintenance required..."/>
                  <Typography variant="subtitle2" fontWeight={700}>Select replacement vehicle:</Typography>
                  {swapLoading ? (
                    <Box display="flex" justifyContent="center" py={2}><CircularProgress size={24}/></Box>
                  ) : swapVehicles.length === 0 ? (
                    <Alert severity="error">No available vehicles found for swap.</Alert>
                  ) : (
                    <Stack spacing={1}>
                      {swapVehicles.map((v: any) => {
                        const priceDiff = ((v.dailyRate || 0) - (booking.dailyRate || 0)) * (booking.rentalDays || 1);
                        const isSelected = selectedSwapId === v.id;
                        return (
                          <Box key={v.id} onClick={() => setSelectedSwapId(v.id)}
                            sx={{ p: 1.5, borderRadius: 2, border: "2px solid",
                              borderColor: isSelected ? "primary.main" : "divider",
                              cursor: "pointer", backgroundColor: isSelected ? "primary.50" : "transparent" }}>
                            <Stack direction="row" justifyContent="space-between" alignItems="center">
                              <Box>
                                <Typography variant="body2" fontWeight={700}>{v.year} {v.make} {v.model}</Typography>
                                <Typography variant="caption" color="text.secondary">${v.dailyRate}/day</Typography>
                              </Box>
                              <Stack alignItems="flex-end" spacing={0.5}>
                                {priceDiff > 0.01 && <Chip label={`+$${priceDiff.toFixed(2)}`} size="small" color="warning"/>}
                                {priceDiff < -0.01 && <Chip label={`-$${Math.abs(priceDiff).toFixed(2)}`} size="small" color="success"/>}
                                {Math.abs(priceDiff) <= 0.01 && <Chip label="Same price" size="small" color="default"/>}
                                {isSelected && <Chip label="Selected" size="small" color="primary"/>}
                              </Stack>
                            </Stack>
                          </Box>
                        );
                      })}
                    </Stack>
                  )}
                  {selectedSwapId && (() => {
                    const sv = swapVehicles.find((v: any) => v.id === selectedSwapId);
                    const diff = sv ? ((sv.dailyRate || 0) - (booking.dailyRate || 0)) * (booking.rentalDays || 1) : 0;
                    return diff > 0.01 ? (
                      <Box sx={{ background: "#fff8e1", border: "1px solid #ffc107", borderRadius: 2, p: 2 }}>
                        <Typography variant="subtitle2" fontWeight={700} mb={1}>
                          Price difference: +${diff.toFixed(2)}
                        </Typography>
                        <Stack spacing={1}>
                          <Box onClick={() => setSwapPriceOption("same")}
                            sx={{ p: 1.5, borderRadius: 2, border: "2px solid",
                              borderColor: swapPriceOption === "same" ? "primary.main" : "divider",
                              cursor: "pointer" }}>
                            <Typography variant="body2" fontWeight={700}>Keep same price (${booking.grandTotal?.toFixed(2)})</Typography>
                            <Typography variant="caption" color="text.secondary">Customer pays no extra — absorb difference</Typography>
                          </Box>
                          <Box onClick={() => setSwapPriceOption("charge")}
                            sx={{ p: 1.5, borderRadius: 2, border: "2px solid",
                              borderColor: swapPriceOption === "charge" ? "warning.main" : "divider",
                              cursor: "pointer" }}>
                            <Typography variant="body2" fontWeight={700} color="warning.dark">Charge difference (${diff.toFixed(2)} extra)</Typography>
                            <Typography variant="caption" color="text.secondary">Customer will be invoiced for the difference</Typography>
                          </Box>
                        </Stack>
                      </Box>
                    ) : null;
                  })()}
                </Stack>
              </DialogContent>
              <DialogActions sx={{ px: 3, pb: 2 }}>
                <Button onClick={() => { setSwapOpen(false); setSelectedSwapId(""); setSwapReason(""); }}
                  sx={{ textTransform: "none" }}>Cancel</Button>
                <Button variant="contained" color="warning" disabled={!selectedSwapId || swapLoading}
                  sx={{ textTransform: "none", fontWeight: 700 }}
                  onClick={async () => {
                    if (!selectedSwapId) return;
                    setSwapLoading(true);
                    try {
                      await api.put(`/api/bookings/${booking.id}`, { vehicleId: selectedSwapId });
                      const sv = swapVehicles.find((v: any) => v.id === selectedSwapId);
                      const diff = sv ? ((sv.dailyRate || 0) - (booking.dailyRate || 0)) * (booking.rentalDays || 1) : 0;
                      const chargedDiff = swapPriceOption === "charge" ? diff : 0;
                      await api.post(`/api/admin/bookings/${booking.id}/notify-vehicle-swap`, {
                        newVehicleId: selectedSwapId, reason: swapReason, priceDiff: chargedDiff
                      });
                      setSwapOpen(false); setSelectedSwapId(""); setSwapReason("");
                      setSuccess("Vehicle swapped successfully. Customer has been notified.");
                      load();
                    } catch (e: any) {
                      setError(e?.response?.data?.error || "Swap failed.");
                    } finally { setSwapLoading(false); }
                  }}>
                  {swapLoading ? <CircularProgress size={20} color="inherit"/> : "Confirm Swap"}
                </Button>
              </DialogActions>
            </Dialog>

            {/* Edit Deposit Dialog */}
            <Dialog open={editDepositOpen} onClose={() => setEditDepositOpen(false)} maxWidth="xs" fullWidth>
              <DialogTitle>Update Deposit Amount</DialogTitle>
              <DialogContent>
                <Stack spacing={2} mt={1}>
                  <Typography variant="body2" color="text.secondary">
                    Current deposit: <strong>${booking.depositAmount?.toFixed(2)}</strong>
                  </Typography>
                  <TextField fullWidth type="number" label="New Deposit Amount ($)"
                    value={newDepositAmount} onChange={e => setNewDepositAmount(e.target.value)}
                    helperText="Standard deposit is $100"/>
                </Stack>
              </DialogContent>
              <DialogActions>
                <Button onClick={() => setEditDepositOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
                <Button variant="contained" disabled={depositSaving || !newDepositAmount}
                  sx={{ textTransform: "none", fontWeight: 700 }}
                  onClick={async () => {
                    setDepositSaving(true);
                    try {
                      await api.patch(`/api/admin/bookings/${booking.id}/deposit`, {
                        depositAmount: parseFloat(newDepositAmount)
                      });
                      setSuccess(`Deposit updated to $${parseFloat(newDepositAmount).toFixed(2)}`);
                      setEditDepositOpen(false);
                      const r = await api.get(`/api/admin/bookings/${booking.id}`);
                      setBooking(r.data);
                    } catch (e: any) {
                      setError(e?.response?.data?.error || "Failed to update deposit.");
                    } finally { setDepositSaving(false); }
                  }}>
                  {depositSaving ? "Saving..." : "Update Deposit"}
                </Button>
              </DialogActions>
            </Dialog>
          </Grid>
        </Grid>
      </Paper>

      {/* Tabs */}
      <Box sx={{ borderBottom: 1, borderColor: "divider", mb: 3 }}>
        <Tabs value={tab} onChange={(_, v) => setTab(v)} variant="scrollable">
          <Tab icon={<DescriptionIcon/>} iconPosition="start" label="Contract"        sx={{ textTransform: "none", minHeight: 40 }}/>
          <Tab icon={<PaymentsIcon/>}    iconPosition="start" label="Payments"        sx={{ textTransform: "none", minHeight: 40 }}/>
          <Tab icon={<PhotoCameraIcon/>} iconPosition="start" label="Pre-Trip Photos" sx={{ textTransform: "none", minHeight: 40 }}/>
          <Tab icon={<VerifiedUserIcon/>}iconPosition="start" label="ID Verify"       sx={{ textTransform: "none", minHeight: 40 }}/>
          <Tab icon={<PaymentsIcon/>}    iconPosition="start" label="Charges"         sx={{ textTransform: "none", minHeight: 40 }}
            onClick={async () => {
              setChargesLoading(true);
              try {
                const r = await api.get(`/api/admin/bookings/${bookingId}/additional-charges`);
                setCharges(r.data);
              } catch {} finally { setChargesLoading(false); }
            }}/>
          <Tab icon={<ChatIcon/>} iconPosition="start" label="Messages" sx={{ textTransform: "none", minHeight: 40 }}
            onClick={async () => {
              try {
                const r = await api.get(`/api/bookings/${bookingId}/audit/messages`);
                setMessages(Array.isArray(r.data) ? r.data : []);
              } catch {}
            }}/>
        </Tabs>
      </Box>

      {/* ── Tab 0: Contract ── */}
      {tab === 0 && (
        <Stack spacing={2.5}>
          {contract && contract.status === "SIGNED" && (
            <Alert severity="success" icon={<CheckCircleIcon/>}>
              Contract signed by <strong>{contract.signedName}</strong> on{" "}
              {contract.signedAt ? dayjs(contract.signedAt).format("MMM D, YYYY h:mm A") : "—"}
            </Alert>
          )}
          {contract && contract.status === "PENDING_SIGNATURE" && (
            <Alert severity="warning">Contract sent — awaiting customer signature.</Alert>
          )}
          {signingUrl && (
            <Paper sx={{ p: 2, backgroundColor: "success.50", border: "1px solid", borderColor: "success.200" }}>
              <Typography variant="subtitle2" fontWeight={700} mb={1}>📋 Signing Link — Send this to the customer:</Typography>
              <Stack direction="row" spacing={1} alignItems="center">
                <TextField value={signingUrl} fullWidth size="small" InputProps={{ readOnly: true }}/>
                <Button variant="contained" startIcon={<ContentCopyIcon/>}
                  onClick={() => copyToClipboard(signingUrl)} sx={{ textTransform: "none", whiteSpace: "nowrap" }}>
                  Copy Link
                </Button>
              </Stack>
            </Paper>
          )}

          <Typography variant="subtitle1" fontWeight={700}>Renter Information</Typography>
          <Grid container spacing={2}>
            <Grid item xs={12} sm={6}>
              <TextField fullWidth label="Full Name" value={renterName} onChange={e => setRenterName(e.target.value)}
                helperText={customerUser?.name ? `Registered as: ${customerUser.name}` : ""}/>
              {customerUser?.name && renterName !== customerUser.name && (
                <Typography variant="caption" color="primary" sx={{ cursor: "pointer" }}
                  onClick={() => setRenterName(customerUser.name)}>
                  ↩ Use registered name: {customerUser.name}
                </Typography>
              )}
            </Grid>
            <Grid item xs={12} sm={6}>
              <TextField fullWidth label="Email" value={renterEmail} onChange={e => setRenterEmail(e.target.value)}/>
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField fullWidth label="Phone" value={renterPhone} onChange={e => setRenterPhone(e.target.value)}/>
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField fullWidth label="Driver License #" value={renterLicense} onChange={e => setRenterLicense(e.target.value)}/>
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField fullWidth label="License State" value={licenseState} onChange={e => setLicenseState(e.target.value)}/>
            </Grid>
          </Grid>

          <Typography variant="subtitle1" fontWeight={700} mt={1}>Payment Summary for Contract</Typography>
          <Grid container spacing={2}>
            <Grid item xs={12} sm={4}>
              <TextField fullWidth label="Custom Total Amount ($)" type="number" value={customTotal}
                onChange={e => setCustomTotal(e.target.value)}
                helperText={`Booking total: $${booking.grandTotal?.toFixed(2) || "0"}`}/>
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField fullWidth label="Cash Paid ($)" type="number" value={cashPaid}
                onChange={e => setCashPaid(e.target.value)}/>
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField fullWidth label="Card/Stripe Paid ($)" type="number" value={cardPaid}
                onChange={e => setCardPaid(e.target.value)}/>
            </Grid>
          </Grid>
          {(() => {
            const total = parseFloat(customTotal) || booking.grandTotal || 0;
            const paid  = (parseFloat(cashPaid)||0) + (parseFloat(cardPaid)||0);
            const due   = Math.max(0, total - paid);
            return (
              <Typography variant="body2" color={due > 0 ? "error.main" : "success.main"} fontWeight={600}>
                Total: ${total.toFixed(2)} | Paid: ${paid.toFixed(2)} | Balance due: ${due.toFixed(2)}
              </Typography>
            );
          })()}

          <TextField fullWidth multiline rows={2} label="Special Terms (optional)"
            value={specialTerms} onChange={e => setSpecialTerms(e.target.value)}
            placeholder="Any special conditions for this rental..."/>

          <Stack direction="row" spacing={2} flexWrap="wrap">
            <Button variant="contained" size="large" onClick={generateContract}
              disabled={generating || !renterName || !renterEmail}
              sx={{ textTransform: "none", fontWeight: 700 }}>
              {generating ? <CircularProgress size={20} color="inherit"/> :
                contract ? "Re-generate Contract" : "Generate Contract"}
            </Button>
            {contract && (
              <Button variant="outlined"
                onClick={async () => {
                  try {
                    const r = await api.get(`/api/admin/bookings/${bookingId}/contract/html`);
                    setContractHtml(r.data); setPreviewOpen(true);
                  } catch { setError("Failed to load contract preview"); }
                }}
                sx={{ textTransform: "none" }}>
                Preview Contract
              </Button>
            )}
            {contract && contract.status !== "SIGNED" && signingUrl && (
              <Button variant="contained" color="success"
                onClick={() => copyToClipboard(signingUrl)}
                sx={{ textTransform: "none", fontWeight: 700 }}>
                📋 Copy Signing Link
              </Button>
            )}
            {contract && (
              <Button variant="contained" color="primary" disabled={sendingEmail}
                onClick={async () => {
                  setSendingEmail(true);
                  try {
                    await api.post(`/api/admin/bookings/${bookingId}/contract/send`, { alreadySigned, renterEmail });
                    setSuccess(alreadySigned ? "Contract receipt sent to customer!" : "Contract sent to customer for signature!");
                  } catch (e: any) {
                    setError(e?.response?.data?.error || "Failed to send email");
                  } finally { setSendingEmail(false); }
                }}
                sx={{ textTransform: "none", fontWeight: 700 }}>
                {sendingEmail ? <CircularProgress size={20} color="inherit"/> : alreadySigned ? "📧 Send as Receipt" : "📧 Send to Customer"}
              </Button>
            )}
          </Stack>
          {contract && (
            <Stack direction="row" alignItems="center" spacing={1} mt={1}>
              <input type="checkbox" id="alreadySigned" checked={alreadySigned}
                onChange={e => setAlreadySigned(e.target.checked)}/>
              <label htmlFor="alreadySigned" style={{ fontSize: 14, cursor: "pointer" }}>
                Customer already signed offline (DocuSign) — send as informational receipt only
              </label>
            </Stack>
          )}
        </Stack>
      )}

      {/* ── Tab 1: Payments ── */}
      {tab === 1 && (
        <Stack spacing={2.5}>
          <Paper variant="outlined" sx={{ borderRadius: 2, overflow: "hidden" }}>
            <Box sx={{ p: 2, backgroundColor: "grey.50", borderBottom: "1px solid", borderColor: "divider" }}>
              <Typography variant="subtitle1" fontWeight={700}>💰 Payment Ledger</Typography>
              <Typography variant="caption" color="text.secondary">All charges and payments for this booking</Typography>
            </Box>
            <Box>
              <Box sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider",
                display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                <Box>
                  <Typography variant="body2" fontWeight={600}>Original rental</Typography>
                  <Typography variant="caption" color="text.secondary">
                    {new Date(booking.startDate).toLocaleDateString("en-US", { month: "short", day: "numeric" })} →{" "}
                    {booking.extensions?.length > 0
                      ? new Date(booking.extensions[0].originalEndDate).toLocaleDateString("en-US", { month: "short", day: "numeric" })
                      : new Date(booking.endDate).toLocaleDateString("en-US", { month: "short", day: "numeric" })}
                    {" · "}{booking.rentalType}
                  </Typography>
                </Box>
                <Box textAlign="right">
                  <Typography variant="body2" fontWeight={700} color="success.main">
                    ✅ ${((booking.rentalCardPaid || 0) + (booking.rentalCashPaid || 0) -
                      (booking.extensions?.reduce((s: number, e: any) => s + (e.totalCost || 0), 0) || 0)
                    ).toFixed(2)}
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    {booking.rentalCardPaid > 0 ? "Card" : ""}{booking.rentalCashPaid > 0 ? " + Cash" : ""}
                  </Typography>
                </Box>
              </Box>

              {(booking.extensions || []).map((ext: any, i: number) => {
                const isPaid = booking.extensionPaymentStatus === "PAID" || i < (booking.extensions?.length - 1);
                return (
                  <Box key={i} sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider",
                    display: "flex", justifyContent: "space-between", alignItems: "center",
                    backgroundColor: isPaid ? "transparent" : "#fff8e1" }}>
                    <Box>
                      <Typography variant="body2" fontWeight={600}>
                        Extension +{ext.additionalDays} day{ext.additionalDays !== 1 ? "s" : ""}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {new Date(ext.originalEndDate).toLocaleDateString("en-US", { month: "short", day: "numeric" })} →{" "}
                        {new Date(ext.newEndDate).toLocaleDateString("en-US", { month: "short", day: "numeric" })}
                      </Typography>
                    </Box>
                    <Box textAlign="right">
                      <Typography variant="body2" fontWeight={700} color={isPaid ? "success.main" : "warning.dark"}>
                        {isPaid ? "✅" : "⏳"} ${ext.totalCost?.toFixed(2)}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">{isPaid ? "Paid" : "Pending"}</Typography>
                    </Box>
                  </Box>
                );
              })}

              {booking.extensionPaymentStatus === "PENDING_PAYMENT" && booking.pendingExtensionTotal > 0 && (
                <Box sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider",
                  display: "flex", justifyContent: "space-between", alignItems: "center",
                  backgroundColor: "#fff8e1" }}>
                  <Box>
                    <Typography variant="body2" fontWeight={600}>Extension (awaiting payment)</Typography>
                    <Typography variant="caption" color="text.secondary">
                      Due: ${booking.pendingExtensionTotal?.toFixed(2)}
                    </Typography>
                  </Box>
                  <Box textAlign="right">
                    <Typography variant="body2" fontWeight={700} color="warning.dark">
                      ⏳ ${booking.pendingExtensionTotal?.toFixed(2)}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">Pending</Typography>
                  </Box>
                </Box>
              )}

              <Box sx={{ p: 2, backgroundColor: "grey.50" }}>
                <Stack direction="row" justifyContent="space-between" mb={0.5}>
                  <Typography variant="body2" color="text.secondary">Total charged</Typography>
                  <Typography variant="body2" fontWeight={600}>${booking.grandTotal?.toFixed(2)}</Typography>
                </Stack>
                <Stack direction="row" justifyContent="space-between" mb={0.5}>
                  <Typography variant="body2" color="text.secondary">Card payments</Typography>
                  <Typography variant="body2" color="primary.main">${(booking.rentalCardPaid || 0).toFixed(2)}</Typography>
                </Stack>
                <Stack direction="row" justifyContent="space-between" mb={0.5}>
                  <Typography variant="body2" color="text.secondary">Cash payments</Typography>
                  <Typography variant="body2" color="success.main">${(booking.rentalCashPaid || 0).toFixed(2)}</Typography>
                </Stack>
                <Divider sx={{ my: 1 }}/>
                {(() => {
                  const totalPaid  = (booking.rentalCardPaid || 0) + (booking.rentalCashPaid || 0);
                  const outstanding = Math.max(0, booking.grandTotal - totalPaid);
                  return (
                    <Stack direction="row" justifyContent="space-between">
                      <Typography fontWeight={700} color={outstanding > 0.01 ? "error.main" : "success.main"}>
                        {outstanding > 0.01 ? "Outstanding" : "Fully paid"}
                      </Typography>
                      <Typography fontWeight={700} color={outstanding > 0.01 ? "error.main" : "success.main"}>
                        {outstanding > 0.01 ? `$${outstanding.toFixed(2)}` : "✅ $0.00"}
                      </Typography>
                    </Stack>
                  );
                })()}
              </Box>
            </Box>
          </Paper>

          {booking?.extensionPaymentStatus === "PENDING_ADMIN_APPROVAL" && (
            <Alert severity="success" sx={{ mb: 2 }}
              action={
                <Button color="success" variant="contained" size="small" sx={{ fontWeight: 700 }}
                  onClick={async () => {
                    if (!window.confirm("Approve extension and advance end date?")) return;
                    try {
                      await api.post(`/api/admin/bookings/${booking.id}/approve-extension`);
                      setSuccess("Extension approved! End date has been advanced.");
                      load();
                    } catch (e: any) {
                      setError(e?.response?.data?.error || "Failed to approve extension.");
                    }
                  }}>
                  ✅ Approve Extension
                </Button>
              }>
              Extension payment received — pending your approval to advance end date to <strong>{booking.pendingExtensionEndDate?.substring(0,10)}</strong>
            </Alert>
          )}

          {booking?.extensionPaymentStatus === "PENDING_PAYMENT" && (
            <Paper variant="outlined" sx={{ p: 2.5, borderRadius: 2, border: "2px solid", borderColor: "info.main" }}>
              <Typography variant="subtitle1" fontWeight={700} color="info.dark" mb={1}>
                📅 Extension Awaiting Payment
              </Typography>
              <Typography variant="body2" color="text.secondary" mb={1.5}>
                Customer has been sent a payment request for{" "}
                <strong>${booking.pendingExtensionTotal?.toFixed(2)}</strong>.
                New return date:{" "}
                <strong>
                  {booking.pendingExtensionEndDate
                    ? new Date(booking.pendingExtensionEndDate).toLocaleDateString("en-US",
                        { month: "short", day: "numeric", year: "numeric", timeZone: "America/Chicago" })
                    : "—"}
                </strong>
              </Typography>
              <Stack direction="row" spacing={2}>
                <Button variant="outlined" color="info" startIcon={<span>📧</span>}
                  onClick={async () => {
                    try {
                      await api.post(`/api/admin/bookings/${booking.id}/resend-extension-email`);
                      setSuccess("Extension payment email resent to customer.");
                    } catch (e: any) { setError(e?.response?.data?.error || "Failed to resend."); }
                  }}
                  sx={{ textTransform: "none", fontWeight: 600 }}>
                  Resend Payment Email
                </Button>
                <Button variant="outlined" color="error"
                  onClick={async () => {
                    try {
                      await api.post("/api/payments/cancel-extension", { bookingId: booking.id });
                      setSuccess("Extension cancelled."); load();
                    } catch (e: any) { setError(e?.response?.data?.error || "Failed to cancel."); }
                  }}
                  sx={{ textTransform: "none" }}>
                  ❌ Cancel Extension
                </Button>
              </Stack>
            </Paper>
          )}

          {booking?.extensionPaymentStatus === "PENDING_CASH" && (
            <Paper variant="outlined" sx={{ p: 2.5, borderRadius: 2, border: "2px solid", borderColor: "warning.main" }}>
              <Typography variant="subtitle1" fontWeight={700} color="warning.dark" mb={1}>
                💵 Extension Cash Payment Pending
              </Typography>
              <Typography variant="body2" color="text.secondary" mb={1.5}>
                Collect <strong>${booking.pendingExtensionTotal?.toFixed(2)}</strong> then confirm below.
              </Typography>
              <Stack direction="row" spacing={2} mt={2}>
                <Button variant="contained" color="success"
                  onClick={async () => {
                    try {
                      await api.post("/api/admin/confirm-extension-cash", { bookingId: booking.id });
                      setSuccess("Extension confirmed! Updated contract sent to customer."); load();
                    } catch (e: any) { setError(e?.response?.data?.error || "Failed to confirm."); }
                  }}
                  sx={{ textTransform: "none", fontWeight: 700 }}>
                  ✅ Confirm Cash Collected
                </Button>
                <Button variant="outlined" color="error"
                  onClick={async () => {
                    try {
                      await api.post("/api/payments/cancel-extension", { bookingId: booking.id });
                      setSuccess("Extension cancelled."); load();
                    } catch (e: any) { setError(e?.response?.data?.error || "Failed to cancel."); }
                  }}
                  sx={{ textTransform: "none" }}>
                  ❌ Cancel Extension
                </Button>
              </Stack>
            </Paper>
          )}

          {contract && (
            <Paper variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
              <Typography variant="subtitle2" fontWeight={700} mb={1}>Payment Summary</Typography>
              <Grid container spacing={1}>
                <Grid item xs={4}><Typography variant="caption" color="text.secondary">Total</Typography>
                  <Typography fontWeight={700}>${contract.totalAmount?.toFixed(2)}</Typography></Grid>
                <Grid item xs={4}><Typography variant="caption" color="text.secondary">Cash Paid</Typography>
                  <Typography fontWeight={700} color="success.main">${contract.cashPaid?.toFixed(2)}</Typography></Grid>
                <Grid item xs={4}><Typography variant="caption" color="text.secondary">Card Paid</Typography>
                  <Typography fontWeight={700} color="primary.main">${contract.cardPaid?.toFixed(2)}</Typography></Grid>
                <Grid item xs={12}><Divider/></Grid>
                <Grid item xs={4}><Typography variant="caption" color="text.secondary">Balance Due</Typography>
                  <Typography fontWeight={800} color={contract.balanceDue > 0 ? "error.main" : "success.main"}>
                    ${contract.balanceDue?.toFixed(2)}
                  </Typography></Grid>
              </Grid>
              {contract.paymentNotes?.length > 0 && (
                <Box mt={1.5}>
                  <Typography variant="caption" color="text.secondary" fontWeight={600}>Payment History:</Typography>
                  {contract.paymentNotes.map((n: string, i: number) => (
                    <Typography key={i} variant="caption" display="block" color="text.secondary">• {n}</Typography>
                  ))}
                </Box>
              )}
            </Paper>
          )}

          <Typography variant="subtitle1" fontWeight={700}>Record Payment</Typography>
          <Grid container spacing={2}>
            <Grid item xs={12} sm={3}>
              <TextField select fullWidth label="Type" value={payType}
                onChange={e => setPayType(e.target.value)} SelectProps={{ native: true }}>
                <option value="CASH">Cash</option>
                <option value="CARD">Card</option>
                <option value="STRIPE">Stripe</option>
                <option value="ZELLE">Zelle</option>
                <option value="VENMO">Venmo</option>
              </TextField>
            </Grid>
            <Grid item xs={12} sm={3}>
              <TextField fullWidth label="Amount ($)" type="number" value={payAmount}
                onChange={e => setPayAmount(e.target.value)}/>
            </Grid>
            <Grid item xs={12} sm={3}>
              <TextField fullWidth label="Reference / Confirmation #" value={payRef}
                onChange={e => setPayRef(e.target.value)}/>
            </Grid>
            <Grid item xs={12} sm={3}>
              <TextField fullWidth label="Notes" value={payNotes}
                onChange={e => setPayNotes(e.target.value)}/>
            </Grid>
          </Grid>
          <Button variant="contained" onClick={recordPayment} disabled={recording || !payAmount}
            sx={{ textTransform: "none", fontWeight: 700, alignSelf: "flex-start" }}>
            {recording ? <CircularProgress size={20} color="inherit"/> : "Record Payment"}
          </Button>
        </Stack>
      )}

      {/* ── Tab 2: Pre-Trip Photos ── */}
      {tab === 2 && (
        <Stack spacing={2.5}>
          <Typography variant="body2" color="text.secondary">
            Upload photos of the vehicle condition before handing over the keys.
          </Typography>
          {photos.length > 0 && (
            <Box>
              <Typography variant="subtitle2" fontWeight={700} mb={1}>{photos.length} photo(s) uploaded</Typography>
              <Grid container spacing={1}>
                {photos.map((url, i) => (
                  <Grid item xs={6} sm={4} md={3} key={i}>
                    <Card sx={{ borderRadius: 2, overflow: "hidden" }}>
                      <CardMedia component="img" height={120} image={url}
                        sx={{ objectFit: "cover", cursor: "pointer" }}
                        onClick={() => window.open(url, "_blank")}/>
                    </Card>
                  </Grid>
                ))}
              </Grid>
            </Box>
          )}
          <TextField fullWidth label="Photo Notes (optional)" value={photoNotes}
            onChange={e => setPhotoNotes(e.target.value)}
            placeholder="e.g. Minor scratch on rear bumper noted..."/>
          <input ref={fileRef} type="file" accept="image/*" multiple style={{ display: "none" }}
            onChange={e => e.target.files && uploadPhotos(e.target.files)} capture="environment"/>
          <Stack direction="row" spacing={2}>
            <Button variant="contained" startIcon={<PhotoCameraIcon/>}
              onClick={() => { if(fileRef.current) { fileRef.current.setAttribute("capture","environment"); fileRef.current.click(); }}}
              disabled={uploading} sx={{ textTransform: "none", fontWeight: 700 }}>
              {uploading ? <CircularProgress size={20} color="inherit"/> : "Take Photo (Camera)"}
            </Button>
            <Button variant="outlined" startIcon={<UploadIcon/>}
              onClick={() => { if(fileRef.current) { fileRef.current.removeAttribute("capture"); fileRef.current.click(); }}}
              disabled={uploading} sx={{ textTransform: "none" }}>
              Upload from Gallery
            </Button>
          </Stack>
        </Stack>
      )}

      {/* ── Tab 3: ID Verification ── */}
      {tab === 3 && (
        <Stack spacing={2.5}>
          {contract?.stripeVerificationSessionId && (
            <Alert severity={contract.stripeVerificationStatus === "verified" ? "success" : "warning"}
              icon={<VerifiedUserIcon/>}>
              Stripe Identity: <strong>{contract.stripeVerificationStatus}</strong>
              {contract.stripeVerifiedAt && ` · Verified ${dayjs(contract.stripeVerifiedAt).format("MMM D, YYYY")}`}
              <Typography variant="caption" display="block">Session: {contract.stripeVerificationSessionId}</Typography>
            </Alert>
          )}
          <Typography variant="body2" color="text.secondary">
            Enter the Stripe Identity session ID to link it to this booking.
          </Typography>
          <Grid container spacing={2}>
            <Grid item xs={12} sm={8}>
              <TextField fullWidth label="Stripe Identity Session ID" value={verifySession}
                onChange={e => setVerifySession(e.target.value)} placeholder="e.g. vs_1234567890abcdef"
                helperText="Found in Stripe Dashboard → Identity → Verification Sessions"/>
            </Grid>
            <Grid item xs={12} sm={4}>
              <TextField select fullWidth label="Status" value={verifyStatus}
                onChange={e => setVerifyStatus(e.target.value)} SelectProps={{ native: true }}>
                <option value="verified">Verified ✅</option>
                <option value="requires_input">Requires Input ⚠️</option>
                <option value="processing">Processing 🔄</option>
                <option value="cancelled">Cancelled ❌</option>
              </TextField>
            </Grid>
          </Grid>
          <Button variant="contained" startIcon={<VerifiedUserIcon/>} onClick={linkIdVerification}
            disabled={linking || !verifySession} sx={{ textTransform: "none", fontWeight: 700, alignSelf: "flex-start" }}>
            {linking ? <CircularProgress size={20} color="inherit"/> : "Link ID Verification"}
          </Button>
          <Divider/>
          <Typography variant="body2" color="text.secondary">
            Or create a new session:{" "}
            <a href="https://dashboard.stripe.com/identity" target="_blank" rel="noreferrer">Open Stripe Dashboard →</a>
          </Typography>
        </Stack>
      )}

      {/* Edit Dates Dialog */}
      <Dialog open={editDatesOpen} onClose={() => setEditDatesOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Edit Booking Dates</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField fullWidth label="Start Date" type="date" value={editStart}
              onChange={e => setEditStart(e.target.value)} InputLabelProps={{ shrink: true }}/>
            <TextField fullWidth label="End Date" type="date" value={editEnd}
              onChange={e => setEditEnd(e.target.value)} InputLabelProps={{ shrink: true }}/>
            <TextField fullWidth label="Pickup Time" value={editPickup}
              onChange={e => setEditPickup(e.target.value)} placeholder="09:00"/>
            <TextField fullWidth label="Dropoff Time" value={editDropoff}
              onChange={e => setEditDropoff(e.target.value)} placeholder="09:00"/>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setEditDatesOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" disabled={savingDates} sx={{ textTransform: "none", fontWeight: 700 }}
            onClick={async () => {
              setSavingDates(true);
              try {
                await api.put(`/api/admin/bookings/${bookingId}/dates`, {
                  startDate: editStart, endDate: editEnd,
                  pickupTime: editPickup, dropoffTime: editDropoff
                });
                setSuccess("Booking dates updated successfully!");
                setEditDatesOpen(false); load();
              } catch (e: any) {
                setError(e?.response?.data?.error || "Failed to update dates");
              } finally { setSavingDates(false); }
            }}>
            {savingDates ? <CircularProgress size={20} color="inherit"/> : "Save Dates"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* ── Tab 4: Additional Charges ── */}
      {tab === 4 && (
        <Stack spacing={3}>
          <Typography variant="h6" fontWeight={700}>Additional Charges</Typography>
          {chargeSuccess && <Alert severity="success" onClose={() => setChargeSuccess(null)}>{chargeSuccess}</Alert>}
          {chargeError   && <Alert severity="error"   onClose={() => setChargeError(null)}>{chargeError}</Alert>}
          <Paper sx={{ p: 2.5, borderRadius: 2 }}>
            <Typography variant="subtitle1" fontWeight={700} mb={2}>Add New Charge</Typography>
            <Stack spacing={2}>
              <TextField select fullWidth label="Charge Type" value={chargeType}
                onChange={e => setChargeType(e.target.value)} SelectProps={{ native: true }}>
                <option value="TOLL">Toll Charge</option>
                <option value="EXTRA_MILEAGE">Extra Mileage</option>
                <option value="SMOKING">Smoking Fee</option>
                <option value="CLEANING">Cleaning Fee</option>
                <option value="DAMAGE">Damage Fee</option>
                <option value="LATE_RETURN">Late Return Fee</option>
                <option value="OTHER">Other</option>
              </TextField>
              <TextField fullWidth label="Amount ($)" type="number" value={chargeAmount}
                onChange={e => setChargeAmount(e.target.value)} placeholder="0.00"/>
              <TextField fullWidth label="Description" value={chargeDesc}
                onChange={e => setChargeDesc(e.target.value)}
                placeholder="e.g. NTTA toll on I-35 on June 10"/>
              <TextField fullWidth label="Internal Notes (optional)" value={chargeNotes}
                onChange={e => setChargeNotes(e.target.value)} multiline rows={2}/>
              <Button variant="contained" color="error" disabled={chargeSaving || !chargeAmount || !chargeDesc}
                sx={{ textTransform: "none", fontWeight: 700, alignSelf: "flex-start" }}
                onClick={async () => {
                  setChargeSaving(true); setChargeError(null); setChargeSuccess(null);
                  try {
                    const r = await api.post(`/api/admin/bookings/${bookingId}/additional-charges`, {
                      chargeType, amount: parseFloat(chargeAmount),
                      description: chargeDesc, notes: chargeNotes
                    });
                    setChargeSuccess(
                      r.data.status === "auto_charged"
                        ? `✅ $${parseFloat(chargeAmount).toFixed(2)} charged to card on file.`
                        : `📧 Payment link sent to customer.`
                    );
                    setChargeAmount(""); setChargeDesc(""); setChargeNotes("");
                    const updated = await api.get(`/api/admin/bookings/${bookingId}/additional-charges`);
                    setCharges(updated.data);
                  } catch (e: any) {
                    setChargeError(e?.response?.data?.error || "Failed to add charge.");
                  } finally { setChargeSaving(false); }
                }}>
                {chargeSaving ? <CircularProgress size={20} color="inherit"/> : "Add Charge & Notify Customer"}
              </Button>
            </Stack>
          </Paper>
          <Typography variant="subtitle1" fontWeight={700}>Charge History ({charges.length})</Typography>
          {chargesLoading && <CircularProgress size={24}/>}
          {!chargesLoading && charges.length === 0 && (
            <Typography color="text.secondary" variant="body2">No additional charges for this booking.</Typography>
          )}
          {charges.map((c: any) => (
            <Paper key={c.id} sx={{ p: 2, borderRadius: 2, border: "1px solid #eee" }}>
              <Stack direction="row" justifyContent="space-between" alignItems="flex-start">
                <Stack spacing={0.5}>
                  <Typography fontWeight={700}>{c.chargeType?.replace(/_/g," ")} — ${c.amount?.toFixed(2)}</Typography>
                  <Typography variant="body2" color="text.secondary">{c.description}</Typography>
                  {c.notes && <Typography variant="caption" color="text.secondary">Note: {c.notes}</Typography>}
                  <Typography variant="caption" color="text.secondary">
                    {c.createdAt ? dayjs(c.createdAt).format("MMM D, YYYY h:mm A") : ""}
                  </Typography>
                  {c.paymentLinkUrl && (
                    <Typography variant="caption">
                      <a href={c.paymentLinkUrl} target="_blank" rel="noreferrer">Payment Link ↗</a>
                    </Typography>
                  )}
                </Stack>
                <Chip label={c.status} size="small"
                  color={c.status === "PAID" || c.status === "AUTO_CHARGED" ? "success" : c.status === "FAILED" ? "error" : "warning"}/>
              </Stack>
            </Paper>
          ))}
        </Stack>
      )}

      {/* ── Tab 5: Messages ── */}
      {tab === 5 && (
        <Stack spacing={2}>
          <Typography variant="subtitle1" fontWeight={700}>💬 Messages with Customer</Typography>
          <Box sx={{ maxHeight: 400, overflowY: "auto", display: "flex", flexDirection: "column", gap: 1, p: 1,
            backgroundColor: "grey.50", borderRadius: 2, border: "1px solid", borderColor: "divider" }}>
            {messages.length === 0 ? (
              <Typography variant="body2" color="text.secondary" textAlign="center" py={4}>
                No messages yet. Start the conversation below.
              </Typography>
            ) : messages.map((msg: any) => (
              <Box key={msg.id} sx={{ alignSelf: msg.senderRole === "ADMIN" ? "flex-end" : "flex-start", maxWidth: "75%" }}>
                <Box sx={{ p: 1.5, borderRadius: 2,
                  backgroundColor: msg.senderRole === "ADMIN" ? "primary.main" : "white",
                  color: msg.senderRole === "ADMIN" ? "white" : "text.primary",
                  border: msg.senderRole === "ADMIN" ? "none" : "1px solid", borderColor: "divider", boxShadow: 1 }}>
                  <Typography variant="body2">{msg.content}</Typography>
                </Box>
                <Stack direction="row" spacing={0.5} alignItems="center"
                  justifyContent={msg.senderRole === "ADMIN" ? "flex-end" : "flex-start"}
                  sx={{ px: 0.5, mt: 0.3 }}>
                  <Typography variant="caption" color="text.secondary">
                    {msg.senderRole === "ADMIN" ? "MCR Support" : "Customer"} ·{" "}
                    {new Date(msg.sentAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}
                  </Typography>
                  {msg.senderRole === "ADMIN" && (
                    <Typography variant="caption" color={msg.read ? "primary" : "text.disabled"}
                      title={msg.readAt ? `Read at ${new Date(msg.readAt).toLocaleString()}` : "Not yet read"}>
                      {msg.read ? "✓✓" : "✓"}
                    </Typography>
                  )}
                </Stack>
              </Box>
            ))}
          </Box>
          <Stack direction="row" spacing={1}>
            <TextField fullWidth size="small" placeholder="Type a message..."
              value={msgInput} onChange={e => setMsgInput(e.target.value)}
              onKeyDown={e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); sendAdminMessage(); } }}
              multiline maxRows={3}/>
            <Button variant="contained" disabled={msgSending || !msgInput.trim()}
              onClick={sendAdminMessage}
              sx={{ textTransform: "none", fontWeight: 700, minWidth: 80 }}
              endIcon={<SendIcon/>}>
              {msgSending ? "..." : "Send"}
            </Button>
          </Stack>
          <Stack direction="row" spacing={1} alignItems="center">
            <Typography variant="caption" color="text.secondary">
              Customer will receive an email notification with a link to reply.
            </Typography>
            <Button size="small" variant="outlined" color="success"
              disabled={!msgInput.trim()}
              sx={{ textTransform: "none", fontSize: "0.75rem", whiteSpace: "nowrap" }}
              onClick={async () => {
                if (!msgInput.trim()) return;
                try {
                  await api.post(`/api/admin/bookings/${booking.id}/send-sms`, { message: msgInput });
                  setSuccess("SMS sent to customer!");
                  setMsgInput("");
                } catch (e: any) {
                  setError(e?.response?.data?.error || "Failed to send SMS.");
                }
              }}>
              📱 Send as SMS
            </Button>
          </Stack>
        </Stack>
      )}

      {/* Contract Preview Dialog */}
      <Dialog open={previewOpen} onClose={() => setPreviewOpen(false)} maxWidth="md" fullWidth>
        <DialogTitle sx={{ display: "flex", justifyContent: "space-between" }}>
          Contract Preview
          <Button onClick={() => setPreviewOpen(false)} sx={{ textTransform: "none" }}>Close</Button>
        </DialogTitle>
        <DialogContent>
          {contractHtml && (
            <Box sx={{ border: "1px solid #eee", borderRadius: 1, p: 1, maxHeight: 600, overflow: "auto" }}>
              <div dangerouslySetInnerHTML={{ __html: contractHtml }}/>
            </Box>
          )}
        </DialogContent>
      </Dialog>
    </Box>
  );
};

export default AdminBookingDetail;
