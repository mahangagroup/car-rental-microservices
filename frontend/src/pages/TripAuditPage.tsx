import React, { useEffect, useState, useRef } from "react";
import {
  Box, Typography, Paper, Stack, Button, Stepper, Step, StepLabel,
  StepContent, Alert, CircularProgress, Chip, TextField, Select,
  MenuItem, FormControl, InputLabel, Divider, Avatar, IconButton,
  Dialog, DialogTitle, DialogContent, DialogActions, Badge, ImageList,
  ImageListItem, LinearProgress
} from "@mui/material";
import CameraAltIcon from "@mui/icons-material/CameraAlt";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import VerifiedUserIcon from "@mui/icons-material/VerifiedUser";
import SendIcon from "@mui/icons-material/Send";
import ReportIcon from "@mui/icons-material/Report";
import DirectionsCarIcon from "@mui/icons-material/DirectionsCar";
import KeyboardReturnIcon from "@mui/icons-material/KeyboardReturn";
import ChatIcon from "@mui/icons-material/Chat";
import CloseIcon from "@mui/icons-material/Close";
import { useParams, useNavigate } from "react-router-dom";
import api from "../api/client";
import { useAuth } from "../auth/AuthContext";
import dayjs from "dayjs";

const FUEL_LEVELS = ["FULL", "THREE_QUARTER", "HALF", "QUARTER", "EMPTY"];

type TripAudit = {
  id: string; bookingId: string;
  identityStatus: string; stripeVerificationId?: string; identityVerifiedAt?: string;
  adminPreTripPhotos: TripPhoto[];
  checkinStatus: string; checkinExteriorPhotos: TripPhoto[]; checkinInteriorPhotos: TripPhoto[];
  checkinDashboardPhotos: TripPhoto[]; checkinMileage?: number; checkinFuelLevel?: string;
  checkinCompletedAt?: string;
  damageReports: DamageReport[];
  returnedEarly: boolean; earlyReturnDate?: string;
  checkoutStatus: string; checkoutPhotos: TripPhoto[];
  checkoutMileage?: number; checkoutFuelLevel?: string; checkoutCompletedAt?: string;
  tripCompleted: boolean;
};

type TripPhoto = { url: string; caption: string; category: string; uploadedAt: string; };
type DamageReport = { id: string; description: string; photoUrls: string[]; reportedAt: string; status: string; };
type Message = { id: string; senderId: string; senderRole: string; content: string; sentAt: string; read: boolean; };

const PhotoUploadSection: React.FC<{
  label: string; category: string; photos: TripPhoto[];
  bookingId: string; onUploaded: () => void;
  recommended?: number; required?: number;
}> = ({ label, category, photos, bookingId, onUploaded, recommended = 20, required = 5 }) => {
  const [uploading, setUploading] = useState(false);
  const [error, setError]         = useState<string | null>(null);

  const handleFiles = async (files: FileList | null) => {
    if (!files || files.length === 0) return;
    setUploading(true); setError(null);
    try {
      const fd = new FormData();
      Array.from(files).forEach(f => fd.append("photos", f));
      fd.append("category", category);
      await api.post(`/api/bookings/${bookingId}/audit/checkin/photos`, fd, {
        headers: { "Content-Type": "multipart/form-data" }
      });
      onUploaded();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Upload failed.");
    } finally { setUploading(false); }
  };

  const pct = Math.min(100, (photos.length / recommended) * 100);
  const met = photos.length >= required;

  return (
    <Box sx={{ p: 2, border: "1px solid", borderColor: met ? "success.main" : "divider", borderRadius: 2, mb: 2 }}>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1}>
        <Stack direction="row" spacing={1} alignItems="center">
          {met ? <CheckCircleIcon color="success" fontSize="small" /> : <CameraAltIcon color="action" fontSize="small" />}
          <Typography variant="subtitle2" fontWeight={600}>{label}</Typography>
        </Stack>
        <Chip label={`${photos.length} / ${recommended} recommended`} size="small"
          color={met ? "success" : "default"} />
      </Stack>
      <LinearProgress variant="determinate" value={pct} color={met ? "success" : "primary"} sx={{ mb: 1, borderRadius: 1 }} />
      <Typography variant="caption" color="text.secondary" display="block" mb={1}>
        Minimum {required} required · {recommended} recommended
      </Typography>

      {photos.length > 0 && (
        <ImageList cols={5} gap={4} sx={{ mb: 1 }}>
          {photos.map((p, i) => (
            <ImageListItem key={i}>
              <img src={p.url} alt={`Photo ${i+1}`} style={{ height: 60, objectFit: "cover", borderRadius: 4 }} />
            </ImageListItem>
          ))}
        </ImageList>
      )}

      <label htmlFor={`upload-${category}`}>
        <input id={`upload-${category}`} type="file" accept="image/*" multiple style={{ display: "none" }}
          onChange={e => handleFiles(e.target.files)} />
        <Button component="span" variant="outlined" size="small" startIcon={uploading ? <CircularProgress size={14} /> : <CameraAltIcon />}
          disabled={uploading} sx={{ textTransform: "none" }}>
          {uploading ? "Uploading..." : `Add ${label} Photos`}
        </Button>
      </label>
      {error && <Alert severity="error" sx={{ mt: 1 }}>{error}</Alert>}
    </Box>
  );
};

const TripAuditPage: React.FC = () => {
  const { bookingId }    = useParams<{ bookingId: string }>();

  useEffect(() => {
    const hash = window.location.hash;
    if (hash) {
      setTimeout(() => {
        const el = document.querySelector(hash);
        if (el) el.scrollIntoView({ behavior: "smooth", block: "start" });
      }, 800);
    }
  }, []);

  const { userId, roles } = useAuth() as any;
  const navigate          = useNavigate();
  const isAdmin           = roles?.includes("ADMIN") || roles?.includes("DELEGATE_MANAGER");

  const [audit, setAudit]           = useState<TripAudit | null>(null);
  const [booking, setBooking]       = useState<any>(null);
  const [messages, setMessages]     = useState<Message[]>([]);
  const [loading, setLoading]       = useState(true);
  const [error, setError]           = useState<string | null>(null);
  const [success, setSuccess]       = useState<string | null>(null);

  // Checkin state
  const [mileage, setMileage]       = useState<number | "">("");
  const [fuelLevel, setFuelLevel]   = useState("");
  const [checkinLoading, setCheckinLoading] = useState(false);
  const [contractPhotos, setContractPhotos] = useState<string[]>([]);

  // Checkout state
  const [outMileage, setOutMileage] = useState<number | "">("");
  const [outFuel, setOutFuel]       = useState("");
  const [checkoutLoading, setCheckoutLoading] = useState(false);

  // Damage
  const [damageOpen, setDamageOpen] = useState(false);
  const [damageDesc, setDamageDesc] = useState("");
  const [damageFiles, setDamageFiles] = useState<File[]>([]);
  const [damageLoading, setDamageLoading] = useState(false);

  // Early return
  const [earlyOpen, setEarlyOpen]   = useState(false);
  const [earlyDate, setEarlyDate]   = useState("");
  const [earlyLoading, setEarlyLoading] = useState(false);

  // Messaging
  const [chatOpen, setChatOpen]     = useState(false);
  const [msgInput, setMsgInput]     = useState("");
  const [msgSending, setMsgSending] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const msgEndRef = useRef<HTMLDivElement>(null);

  useEffect(() => { fetchAll(); }, [bookingId]);

  useEffect(() => {
    if (chatOpen) {
      msgEndRef.current?.scrollIntoView({ behavior: "smooth" });
      api.post(`/api/bookings/${bookingId}/audit/messages/read`).catch(() => {});
      setUnreadCount(0);
    }
  }, [chatOpen, messages]);

  const fetchAll = async () => {
    // Also fetch contract pre-trip photos
    try {
      const cp = await api.get(`/api/admin/bookings/${bookingId}/photos`);
      setContractPhotos(cp.data?.photos || []);
    } catch { setContractPhotos([]); }
    setLoading(true);
    try {
      const [auditRes, bookingRes, msgRes] = await Promise.all([
        api.get(`/api/bookings/${bookingId}/audit`),
        api.get(`/api/bookings/${bookingId}`),
        api.get(`/api/bookings/${bookingId}/audit/messages`),
      ]);
      setAudit(auditRes.data);
      setBooking(bookingRes.data);
      const msgs = Array.isArray(msgRes.data) ? msgRes.data : [];
      setMessages(msgs);
      setUnreadCount(msgs.filter((m: Message) => !m.read && m.senderRole !== (isAdmin ? "ADMIN" : "RENTER")).length);
    } catch { setError("Failed to load trip audit."); }
    finally { setLoading(false); }
  };

  const startIdentityVerification = async () => {
    try {
      const res = await api.post(`/api/bookings/${bookingId}/audit/identity/start`);
      window.location.href = res.data.verificationUrl;
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to start verification.");
    }
  };

  const completeCheckin = async () => {
    if (!mileage || !fuelLevel) { setError("Mileage and fuel level required."); return; }
    setCheckinLoading(true); setError(null);
    try {
      await api.post(`/api/bookings/${bookingId}/audit/checkin/complete`, { mileage: Number(mileage), fuelLevel });
      setSuccess("Check-in complete! Enjoy your trip 🚗");
      fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Check-in failed.");
    } finally { setCheckinLoading(false); }
  };

  const submitDamage = async () => {
    if (!damageDesc.trim()) { setError("Please describe the damage."); return; }
    setDamageLoading(true);
    try {
      const fd = new FormData();
      fd.append("description", damageDesc);
      damageFiles.forEach(f => fd.append("photos", f));
      await api.post(`/api/bookings/${bookingId}/audit/damage`, fd, {
        headers: { "Content-Type": "multipart/form-data" }
      });
      setDamageOpen(false); setDamageDesc(""); setDamageFiles([]);
      setSuccess("Damage reported.");
      fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed to report damage.");
    } finally { setDamageLoading(false); }
  };

  const requestEarlyReturn = async () => {
    if (!earlyDate) { setError("Select a return date."); return; }
    setEarlyLoading(true);
    try {
      await api.post(`/api/bookings/${bookingId}/audit/early-return`, {
        returnDate: new Date(earlyDate).toISOString()
      });
      setEarlyOpen(false);
      setSuccess("Early return confirmed. Price adjusted.");
      fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Failed.");
    } finally { setEarlyLoading(false); }
  };

  const completeCheckout = async () => {
    if (!outMileage || !outFuel) { setError("Mileage and fuel level required."); return; }
    setCheckoutLoading(true); setError(null);
    try {
      await api.post(`/api/bookings/${bookingId}/audit/checkout/complete`, {
        mileage: Number(outMileage), fuelLevel: outFuel
      });
      setSuccess("Trip completed! Thank you for choosing MCR Car Rental 🎉");
      fetchAll();
    } catch (err: any) {
      setError(err?.response?.data?.error || "Checkout failed.");
    } finally { setCheckoutLoading(false); }
  };

  const sendMessage = async () => {
    if (!msgInput.trim()) return;
    setMsgSending(true);
    try {
      const res = await api.post(`/api/bookings/${bookingId}/audit/messages`, { content: msgInput });
      setMessages(prev => [...prev, res.data]);
      setMsgInput("");
    } catch { setError("Failed to send message."); }
    finally { setMsgSending(false); }
  };

  if (loading) return <Box display="flex" justifyContent="center" mt={8}><CircularProgress /></Box>;
  if (!audit || !booking) return <Alert severity="error">{error || "Booking not found."}</Alert>;

  const identityDone  = audit.identityStatus === "VERIFIED";
  const checkinDone   = audit.checkinStatus  === "COMPLETED";
  const checkinReady  = audit.checkinStatus  === "READY" || audit.checkinStatus  === "IN_PROGRESS";
  const tripCompleted = audit.tripCompleted;
  const tripStarted   = dayjs().isAfter(dayjs(booking.startDate));
  const tripEnded     = dayjs().isAfter(dayjs(booking.endDate));
  const isRenewal     = !!booking.renewalFromBookingId;

  const STEPS = isRenewal ? [
    { label: "Mileage & Condition Check", done: checkinDone },
    { label: "During Trip",               done: tripEnded || tripCompleted },
    { label: "Return & Check-Out",        done: tripCompleted },
  ] : [
    { label: "Identity Verification",  done: identityDone },
    { label: "Review Pre-Trip Photos",  done: (audit.adminPreTripPhotos?.length ?? 0) > 0 },
    { label: "Check-In",               done: checkinDone },
    { label: "During Your Trip",       done: tripEnded || tripCompleted },
    { label: "Return & Check-Out",     done: tripCompleted },
  ];

  const activeStep = STEPS.findIndex(s => !s.done);

  return (
    <Box maxWidth={800} mx="auto">
      {/* Header */}
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
        <Box>
          <Typography variant="h5" fontWeight={700}>Booking Services</Typography>
          <Typography variant="caption" color="text.secondary">Identity Verification · Trip Check-in · Messages</Typography>
          <Typography variant="body2" color="text.secondary">
            Booking #{bookingId?.slice(-8).toUpperCase()} ·{" "}
            {dayjs(booking.startDate).format("MMM D")} → {dayjs(booking.endDate).format("MMM D, YYYY")}
          </Typography>
        </Box>
        <Badge badgeContent={unreadCount} color="error">
          <Button variant="outlined" startIcon={<ChatIcon />} onClick={() => setChatOpen(true)}
            sx={{ textTransform: "none" }}>
            Messages
          </Button>
        </Badge>
      </Stack>

      {error   && <Alert severity="error"   sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setSuccess(null)}>{success}</Alert>}

      {isRenewal && (
        <Alert severity="info" sx={{ mb: 2 }}>
          <strong>Renewal Trip</strong> — Identity verification and pre-trip photos are waived.
          Only mileage check and vehicle condition are required.
        </Alert>
      )}

      {/* Progress stepper */}
      <Paper sx={{ p: 3, borderRadius: 3, mb: 3 }}>
        <Stepper activeStep={activeStep} orientation="vertical">

          {/* Step 0: Identity Verification — skipped for renewal bookings */}
          {!isRenewal && <Step completed={identityDone} id="section-identity">
            <StepLabel>
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography fontWeight={600}>Identity Verification</Typography>
                {identityDone && <Chip label="Verified" color="success" size="small" icon={<VerifiedUserIcon />} />}
                {audit.identityStatus === "PENDING" && <Chip label="Required" color="warning" size="small" />}
              </Stack>
            </StepLabel>
            <StepContent>
              {!identityDone ? (
                <Stack spacing={2}>
                  <Alert severity="info">
                    You must verify your identity 24 hours before your trip. You will need your
                    driver's license and a selfie photo.
                  </Alert>
                  <Typography variant="body2" color="text.secondary">
                    This verification is powered by Stripe Identity and takes about 2 minutes.
                    Your documents are handled securely.
                  </Typography>
                  <Button variant="contained" startIcon={<VerifiedUserIcon />}
                    onClick={startIdentityVerification} sx={{ textTransform: "none", fontWeight: 600, alignSelf: "flex-start" }}>
                    Start Identity Verification
                  </Button>
                </Stack>
              ) : (
                <Alert severity="success">
                  Identity verified on {dayjs(audit.identityVerifiedAt).format("MMM D, YYYY [at] h:mm A")}
                </Alert>
              )}
            </StepContent>
          </Step>}

          {/* Step 1: Admin Pre-Trip Photos — skipped for renewal bookings */}
          {!isRenewal && <Step completed={(audit.adminPreTripPhotos?.length ?? 0) > 0}>
            <StepLabel>
              <Typography fontWeight={600}>MCR Pre-Trip Vehicle Photos</Typography>
            </StepLabel>
            <StepContent>
              {(audit.adminPreTripPhotos?.length ?? 0) === 0 ? (
                <Alert severity="info">
                  MCR Car Rental will post pre-trip vehicle photos before your trip starts.
                  Check back closer to your trip date.
                </Alert>
              ) : (
                <Box>
                  <Alert severity="success" sx={{ mb: 2 }}>
                    {(audit.adminPreTripPhotos?.length ?? 0) + contractPhotos.length} pre-trip photos posted by MCR Car Rental.
                    Please review before your trip.
                  </Alert>
                  <ImageList cols={4} gap={6}>
                    {audit.adminPreTripPhotos.map((p, i) => (
                      <ImageListItem key={i}>
                        <img src={p.url} alt={`Pre-trip ${i+1}`}
                          style={{ height: 80, objectFit: "cover", borderRadius: 6 }} />
                      </ImageListItem>
                    ))}
                  </ImageList>
                </Box>
              )}
            </StepContent>
          </Step>}

          {/* Step 2: Check-In — for renewals shows as Mileage & Condition Check */}
          <Step completed={checkinDone} active={checkinReady && !checkinDone} id="section-checkin">
            <StepLabel>
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography fontWeight={600}>Check-In</Typography>
                {checkinDone && <Chip label="Completed" color="success" size="small" />}
              </Stack>
            </StepLabel>
            <StepContent>
              {checkinDone ? (
                <Alert severity="success">
                  Checked in · {audit.checkinMileage} miles · Fuel: {audit.checkinFuelLevel}
                </Alert>
              ) : checkinReady ? (
                <Stack spacing={2}>
                  <Alert severity="success" icon={"🚗"}>
                    Your trip has started! Please complete check-in by taking photos of the vehicle.
                  </Alert>
                  <Alert severity="info">
                    Please take photos of the vehicle before starting your trip.
                    Recommended: 20 exterior, 20 interior, and dashboard photos.
                  </Alert>

                  <PhotoUploadSection label="Exterior" category="EXTERIOR"
                    photos={audit.checkinExteriorPhotos} bookingId={bookingId!}
                    onUploaded={fetchAll} recommended={20} required={5} />

                  <PhotoUploadSection label="Interior" category="INTERIOR"
                    photos={audit.checkinInteriorPhotos} bookingId={bookingId!}
                    onUploaded={fetchAll} recommended={20} required={3} />

                  <PhotoUploadSection label="Dashboard" category="DASHBOARD"
                    photos={audit.checkinDashboardPhotos} bookingId={bookingId!}
                    onUploaded={fetchAll} recommended={3} required={1} />

                  <Divider />

                  <Typography variant="subtitle2" fontWeight={600}>Vehicle Condition at Pickup</Typography>
                  <Stack direction="row" spacing={2}>
                    <TextField label="Current Mileage" type="number" size="small"
                      value={mileage} onChange={e => setMileage(e.target.value ? Number(e.target.value) : "")}
                      sx={{ flex: 1 }} />
                    <FormControl size="small" sx={{ flex: 1 }}>
                      <InputLabel>Fuel Level</InputLabel>
                      <Select value={fuelLevel} label="Fuel Level" onChange={e => setFuelLevel(e.target.value)}>
                        {FUEL_LEVELS.map(f => <MenuItem key={f} value={f}>{f.replace("_", " ")}</MenuItem>)}
                      </Select>
                    </FormControl>
                  </Stack>

                  <Button variant="contained" color="success" onClick={completeCheckin}
                    disabled={checkinLoading || !mileage || !fuelLevel}
                    sx={{ textTransform: "none", fontWeight: 600, alignSelf: "flex-start" }}>
                    {checkinLoading ? <CircularProgress size={20} color="inherit" /> : "✓ Complete Check-In"}
                  </Button>
                </Stack>
              ) : (
                <Alert severity="info">
                  Check-in will be available once your trip starts on {booking?.startDate ? new Date(booking.startDate).toLocaleDateString() : "your trip date"}.
                </Alert>
              )}
            </StepContent>
          </Step>

          {/* Step 3: During Trip */}
          <Step completed={tripEnded || tripCompleted}>
            <StepLabel><Typography fontWeight={600}>During Your Trip</Typography></StepLabel>
            <StepContent>
              <Stack spacing={2}>
                {audit.damageReports.length > 0 && (
                  <Box>
                    <Typography variant="subtitle2" fontWeight={600} mb={1}>
                      Damage Reports ({audit.damageReports.length})
                    </Typography>
                    {audit.damageReports.map(d => (
                      <Alert key={d.id} severity="warning" sx={{ mb: 1 }}>
                        {d.description} — Reported {dayjs(d.reportedAt).format("MMM D")}
                      </Alert>
                    ))}
                  </Box>
                )}

                <Stack direction="row" spacing={2} flexWrap="wrap">
                  <Button variant="outlined" color="error" startIcon={<ReportIcon />}
                    onClick={() => setDamageOpen(true)} sx={{ textTransform: "none" }}>
                    Report Damage
                  </Button>
                  {!audit.returnedEarly && (
                    <Button variant="outlined" color="warning" startIcon={<KeyboardReturnIcon />}
                      onClick={() => setEarlyOpen(true)} sx={{ textTransform: "none" }}>
                      Return Early
                    </Button>
                  )}
                  {audit.returnedEarly && (
                    <Chip label={`Early return: ${dayjs(audit.earlyReturnDate).format("MMM D")}`}
                      color="warning" icon={<KeyboardReturnIcon />} />
                  )}
                </Stack>
              </Stack>
            </StepContent>
          </Step>

          {/* Step 4: Return & Check-Out */}
          <Step completed={tripCompleted}>
            <StepLabel>
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography fontWeight={600}>Return & Check-Out</Typography>
                {tripCompleted && <Chip label="Completed" color="success" size="small" />}
              </Stack>
            </StepLabel>
            <StepContent>
              {tripCompleted ? (
                <Alert severity="success" icon={<CheckCircleIcon />}>
                  Trip completed on {dayjs(audit.checkoutCompletedAt).format("MMM D, YYYY")}.
                  Return mileage: {audit.checkoutMileage} · Fuel: {audit.checkoutFuelLevel}
                </Alert>
              ) : (
                <Stack spacing={2}>
                  <Alert severity="info">
                    Upload return photos and enter final mileage and fuel level to complete your trip.
                  </Alert>

                  {/* Checkout photo upload */}
                  <Box sx={{ p: 2, border: "1px solid", borderColor: "divider", borderRadius: 2 }}>
                    <Typography variant="subtitle2" fontWeight={600} mb={1}>
                      Return Photos ({audit.checkoutPhotos.length})
                    </Typography>
                    {audit.checkoutPhotos.length > 0 && (
                      <ImageList cols={5} gap={4} sx={{ mb: 1 }}>
                        {audit.checkoutPhotos.map((p, i) => (
                          <ImageListItem key={i}>
                            <img src={p.url} alt={`Return ${i+1}`}
                              style={{ height: 60, objectFit: "cover", borderRadius: 4 }} />
                          </ImageListItem>
                        ))}
                      </ImageList>
                    )}
                    <label htmlFor="checkout-photos">
                      <input id="checkout-photos" type="file" accept="image/*" multiple
                        style={{ display: "none" }}
                        onChange={async e => {
                          if (!e.target.files) return;
                          const fd = new FormData();
                          Array.from(e.target.files).forEach(f => fd.append("photos", f));
                          await api.post(`/api/bookings/${bookingId}/audit/checkout/photos`, fd, {
                            headers: { "Content-Type": "multipart/form-data" }
                          });
                          fetchAll();
                        }} />
                      <Button component="span" variant="outlined" size="small"
                        startIcon={<CameraAltIcon />} sx={{ textTransform: "none" }}>
                        Add Return Photos
                      </Button>
                    </label>
                  </Box>

                  <Stack direction="row" spacing={2}>
                    <TextField label="Return Mileage" type="number" size="small"
                      value={outMileage} onChange={e => setOutMileage(e.target.value ? Number(e.target.value) : "")}
                      sx={{ flex: 1 }} />
                    <FormControl size="small" sx={{ flex: 1 }}>
                      <InputLabel>Fuel Level</InputLabel>
                      <Select value={outFuel} label="Fuel Level" onChange={e => setOutFuel(e.target.value)}>
                        {FUEL_LEVELS.map(f => <MenuItem key={f} value={f}>{f.replace("_", " ")}</MenuItem>)}
                      </Select>
                    </FormControl>
                  </Stack>

                  <Button variant="contained" color="success" onClick={completeCheckout}
                    disabled={checkoutLoading || !outMileage || !outFuel || audit.checkoutPhotos.length === 0}
                    sx={{ textTransform: "none", fontWeight: 600, alignSelf: "flex-start" }}>
                    {checkoutLoading ? <CircularProgress size={20} color="inherit" /> : "✓ Complete Return & Check-Out"}
                  </Button>
                </Stack>
              )}
            </StepContent>
          </Step>
        </Stepper>
      </Paper>

      {/* Damage Report Dialog */}
      <Dialog open={damageOpen} onClose={() => setDamageOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Report Damage</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <TextField label="Describe the damage" multiline rows={3} value={damageDesc}
              onChange={e => setDamageDesc(e.target.value)} fullWidth autoFocus />
            <Box>
              <Typography variant="caption" color="text.secondary" mb={0.5} display="block">
                Photos (optional but recommended)
              </Typography>
              <label htmlFor="damage-photos">
                <input id="damage-photos" type="file" accept="image/*" multiple style={{ display: "none" }}
                  onChange={e => setDamageFiles(Array.from(e.target.files || []))} />
                <Button component="span" variant="outlined" size="small" startIcon={<CameraAltIcon />}
                  sx={{ textTransform: "none" }}>
                  Add Photos ({damageFiles.length})
                </Button>
              </label>
            </Box>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDamageOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="error" onClick={submitDamage} disabled={damageLoading}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            {damageLoading ? <CircularProgress size={20} color="inherit" /> : "Submit Report"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Early Return Dialog */}
      <Dialog open={earlyOpen} onClose={() => setEarlyOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle fontWeight={700}>Return Car Early</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={0.5}>
            <Alert severity="info">
              Your price will only decrease — you will not be charged for days you return early.
            </Alert>
            <TextField label="Return Date" type="date" value={earlyDate}
              onChange={e => setEarlyDate(e.target.value)} fullWidth
              inputProps={{ min: dayjs(booking.startDate).format("YYYY-MM-DD"),
                           max: dayjs(booking.endDate).format("YYYY-MM-DD") }}
              InputLabelProps={{ shrink: true }} />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setEarlyOpen(false)} sx={{ textTransform: "none" }}>Cancel</Button>
          <Button variant="contained" color="warning" onClick={requestEarlyReturn} disabled={earlyLoading}
            sx={{ textTransform: "none", fontWeight: 600 }}>
            {earlyLoading ? <CircularProgress size={20} color="inherit" /> : "Confirm Early Return"}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Messaging Dialog */}
      <Dialog open={chatOpen} onClose={() => setChatOpen(false)} maxWidth="sm" fullWidth
        PaperProps={{ sx: { height: "70vh", display: "flex", flexDirection: "column" } }}>
        <DialogTitle>
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Stack direction="row" spacing={1} alignItems="center">
              <ChatIcon color="primary" />
              <Typography fontWeight={700}>MCR Car Rental Support</Typography>
            </Stack>
            <IconButton onClick={() => setChatOpen(false)} size="small"><CloseIcon /></IconButton>
          </Stack>
        </DialogTitle>
        <Divider />

        {/* Messages */}
        <Box sx={{ flex: 1, overflowY: "auto", p: 2 }}>
          <Stack spacing={1.5}>
            {messages.length === 0 && (
              <Typography variant="body2" color="text.secondary" textAlign="center" mt={4}>
                No messages yet. Send a message to MCR Car Rental.
              </Typography>
            )}
            {messages.map(msg => {
              const isMe = msg.senderRole === (isAdmin ? "ADMIN" : "RENTER");
              return (
                <Stack key={msg.id} alignItems={isMe ? "flex-end" : "flex-start"}>
                  <Box sx={{
                    maxWidth: "75%", px: 2, py: 1.25,
                    borderRadius: isMe ? "16px 16px 4px 16px" : "16px 16px 16px 4px",
                    backgroundColor: isMe ? "primary.main" : "grey.100",
                    color: isMe ? "white" : "text.primary",
                  }}>
                    {!isMe && (
                      <Typography variant="caption" fontWeight={700} display="block" mb={0.25}
                        color={msg.senderRole === "ADMIN" ? "primary.main" : "text.secondary"}>
                        {msg.senderRole === "ADMIN" ? "MCR Car Rental" : "You"}
                      </Typography>
                    )}
                    <Typography variant="body2">{msg.content}</Typography>
                    <Typography variant="caption" sx={{ opacity: 0.7, display: "block", mt: 0.25 }}>
                      {dayjs(msg.sentAt).format("h:mm A")}
                    </Typography>
                  </Box>
                </Stack>
              );
            })}
            <div ref={msgEndRef} />
          </Stack>
        </Box>

        <Divider />
        <Box sx={{ p: 2 }}>
          <Stack direction="row" spacing={1}>
            <TextField fullWidth size="small" placeholder="Type a message..."
              value={msgInput} onChange={e => setMsgInput(e.target.value)}
              onKeyDown={e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); sendMessage(); }}}
              disabled={msgSending}
              sx={{ "& .MuiOutlinedInput-root": { borderRadius: 3 } }} />
            <IconButton color="primary" onClick={sendMessage} disabled={msgSending || !msgInput.trim()}
              sx={{ bgcolor: "primary.main", color: "white", "&:hover": { bgcolor: "primary.dark" },
                "&:disabled": { bgcolor: "grey.300" } }}>
              <SendIcon fontSize="small" />
            </IconButton>
          </Stack>
        </Box>
      </Dialog>
    </Box>
  );
};

export default TripAuditPage;