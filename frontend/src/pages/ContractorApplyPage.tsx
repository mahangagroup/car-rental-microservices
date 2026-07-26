import React, { useRef, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, TextField,
  Checkbox, FormControlLabel, Alert, CircularProgress,
  Chip, Divider
} from "@mui/material";
import UploadIcon       from "@mui/icons-material/Upload";
import PhotoCameraIcon  from "@mui/icons-material/PhotoCamera";
import CheckCircleIcon  from "@mui/icons-material/CheckCircle";
import api from "../api/client";

const SERVICES = [
  { value: "WASH_ONLY",     label: "Car Wash" },
  { value: "PICKUP",        label: "Vehicle Pickup" },
  { value: "DELIVERY",      label: "Vehicle Delivery" },
  { value: "FULL_TURNOVER", label: "Full Turnover (Pickup + Wash + Delivery)" },
];

const ContractorApplyPage: React.FC = () => {
  const fileRef = useRef<HTMLInputElement>(null);
  const [step,        setStep]        = useState<1|2|3>(1);
  const [loading,     setLoading]     = useState(false);
  const [error,       setError]       = useState<string|null>(null);
  const [name,        setName]        = useState("");
  const [email,       setEmail]       = useState("");
  const [password,    setPassword]    = useState("");
  const [phone,       setPhone]       = useState("");
  const [cashApp,     setCashApp]     = useState("");
  const [zelle,       setZelle]       = useState("");
  const [services,    setServices]    = useState<string[]>([]);
  const [zipCodes,    setZipCodes]    = useState("");
  const [hasVehicle,  setHasVehicle]  = useState(false);
  const [vehicleDesc, setVehicleDesc] = useState("");
  const [background,  setBackground]  = useState("");
  const [userId,      setUserId]      = useState("");
  const [dlFile,      setDlFile]      = useState<File|null>(null);
  const [dlPreview,   setDlPreview]   = useState<string|null>(null);
  const [uploading,   setUploading]   = useState(false);

  const toggleService = (s: string) => {
    setServices(prev => prev.includes(s) ? prev.filter(x => x !== s) : [...prev, s]);
  };

  const submitApplication = async () => {
    if (!name || !email || !password || !phone)
      return setError("Name, email, password and phone are required");
    if (services.length === 0)
      return setError("Please select at least one service");
    setLoading(true); setError(null);
    try {
      const r = await api.post("/api/contractors/apply", {
        name, email, password, phone,
        cashAppHandle:      cashApp,
        zelleHandle:        zelle,
        services,
        zipCodes:           zipCodes.split(",").map((z: string) => z.trim()).filter(Boolean),
        hasOwnVehicle:      hasVehicle,
        vehicleDescription: vehicleDesc,
        backgroundNote:     background,
      });
      setUserId(r.data.userId || "");
      setStep(2);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to submit application");
    } finally { setLoading(false); }
  };

  const uploadDl = async () => {
    if (!dlFile) return setError("Please select a photo of your driver license");
    setUploading(true); setError(null);
    try {
      const loginRes = await api.post("/api/auth/login", { email, password });
      const token = loginRes.data.token;
      const fd = new FormData();
      fd.append("file", dlFile);
      await api.post("/api/contractors/dl-upload", fd, {
        headers: {
          "Content-Type": "multipart/form-data",
          "Authorization": "Bearer " + token,
          "X-User-Id": userId,
        }
      });
      setStep(3);
    } catch (e: any) {
      setError(e?.response?.data?.error || "Upload failed");
    } finally { setUploading(false); }
  };

  return (
    <Box sx={{ minHeight: "100vh", backgroundColor: "#f5f7fa" }}>
      <Box sx={{ background: "linear-gradient(135deg, #1565C0 0%, #1976D2 100%)",
        py: 4, px: 2, textAlign: "center", color: "white" }}>
        <Typography variant="h4" fontWeight={800} mb={0.5}>MCR Car Rental</Typography>
        <Typography variant="h6" sx={{ opacity: 0.9 }}>Contractor Application</Typography>
        <Typography variant="body2" sx={{ opacity: 0.75, mt: 0.5 }}>
          Join our team — flexible work, same-day pay
        </Typography>
      </Box>

      <Box sx={{ maxWidth: 560, mx: "auto", px: 2, pt: 3 }}>
        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>{error}</Alert>}

        {/* Step indicators */}
        <Stack direction="row" spacing={1} alignItems="center" mb={3}>
          {[{n:1,label:"Your Details"},{n:2,label:"Driver License"},{n:3,label:"Complete"}].map((s, i) => (
            <React.Fragment key={s.n}>
              <Stack alignItems="center" spacing={0.5} flex={1}>
                <Box sx={{ width: 32, height: 32, borderRadius: "50%",
                  backgroundColor: step >= s.n ? "primary.main" : "grey.300",
                  color: "white", display: "flex", alignItems: "center",
                  justifyContent: "center", fontWeight: 700, fontSize: "0.85rem" }}>
                  {step > s.n ? <CheckCircleIcon fontSize="small"/> : s.n}
                </Box>
                <Typography variant="caption"
                  color={step >= s.n ? "primary.main" : "text.disabled"}
                  fontWeight={step === s.n ? 700 : 400}>{s.label}</Typography>
              </Stack>
              {i < 2 && <Box sx={{ flex: 2, height: 2, mb: 2,
                backgroundColor: step > s.n ? "primary.main" : "grey.200", borderRadius: 1 }}/>}
            </React.Fragment>
          ))}
        </Stack>

        {step === 1 && (
          <Paper sx={{ borderRadius: 3, p: 3 }}>
            <Typography variant="h6" fontWeight={700} mb={2}>Personal Details</Typography>
            <Stack spacing={2}>
              <TextField fullWidth label="Full Name *" value={name} onChange={e => setName(e.target.value)}/>
              <TextField fullWidth label="Email Address *" type="email" value={email} onChange={e => setEmail(e.target.value)}/>
              <TextField fullWidth label="Password *" type="password" value={password}
                onChange={e => setPassword(e.target.value)}
                helperText="You will use this to log in to the contractor portal"/>
              <TextField fullWidth label="Phone Number *" value={phone} onChange={e => setPhone(e.target.value)}/>
              <Divider/>
              <Typography variant="subtitle2" fontWeight={700}>Payment Details</Typography>
              <Stack direction="row" spacing={2}>
                <TextField fullWidth label="CashApp Handle" value={cashApp}
                  onChange={e => setCashApp(e.target.value)} placeholder="$yourhandle"/>
                <TextField fullWidth label="Zelle" value={zelle}
                  onChange={e => setZelle(e.target.value)} placeholder="469-555-1234"/>
              </Stack>
              <Divider/>
              <Typography variant="subtitle2" fontWeight={700}>Services Offered *</Typography>
              <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                {SERVICES.map(s => (
                  <Chip key={s.value} label={s.label} clickable
                    color={services.includes(s.value) ? "primary" : "default"}
                    onClick={() => toggleService(s.value)}
                    sx={{ fontWeight: services.includes(s.value) ? 700 : 400 }}/>
                ))}
              </Stack>
              <TextField fullWidth label="Service Area (zip codes)" value={zipCodes}
                onChange={e => setZipCodes(e.target.value)} placeholder="75078, 75034, 75033"
                helperText="Zip codes you can cover, separated by commas"/>
              <Divider/>
              <Typography variant="subtitle2" fontWeight={700}>Your Vehicle</Typography>
              <FormControlLabel
                control={<Checkbox checked={hasVehicle} onChange={e => setHasVehicle(e.target.checked)}/>}
                label="I have my own vehicle for pickups and deliveries"/>
              {hasVehicle && (
                <TextField fullWidth label="Vehicle Description" value={vehicleDesc}
                  onChange={e => setVehicleDesc(e.target.value)}
                  placeholder="e.g. 2018 Toyota Camry Silver"/>
              )}
              <TextField fullWidth label="Tell us about yourself (optional)" multiline rows={3}
                value={background} onChange={e => setBackground(e.target.value)}
                placeholder="Experience, availability, why you want to work with MCR..."/>
              <Button variant="contained" size="large" disabled={loading} onClick={submitApplication}
                sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.5 }}>
                {loading ? <CircularProgress size={24} color="inherit"/> : "Submit Application"}
              </Button>
            </Stack>
          </Paper>
        )}

        {step === 2 && (
          <Paper sx={{ borderRadius: 3, p: 3 }}>
            <Typography variant="h6" fontWeight={700} mb={1}>Upload Driver License</Typography>
            <Typography variant="body2" color="text.secondary" mb={2}>
              Please upload a clear photo of your driver license. Required for approval.
            </Typography>
            <input ref={fileRef} type="file" accept="image/*" style={{ display: "none" }}
              onChange={e => {
                const f = e.target.files?.[0];
                if (f) { setDlFile(f); setDlPreview(URL.createObjectURL(f)); }
              }}/>
            {dlPreview ? (
              <Box sx={{ mb: 2 }}>
                <Box component="img" src={dlPreview}
                  sx={{ width: "100%", maxHeight: 200, objectFit: "cover",
                    borderRadius: 2, border: "2px solid", borderColor: "primary.main" }}/>
                <Button size="small" onClick={() => { setDlFile(null); setDlPreview(null); }}
                  sx={{ mt: 1, textTransform: "none", color: "text.secondary" }}>
                  Remove and choose different photo
                </Button>
              </Box>
            ) : (
              <Stack spacing={1} mb={2}>
                <Button fullWidth variant="outlined" size="large" startIcon={<PhotoCameraIcon/>}
                  onClick={() => { if(fileRef.current) { fileRef.current.setAttribute("capture","environment"); fileRef.current.click(); }}}
                  sx={{ textTransform: "none", borderRadius: 2, py: 1.5 }}>
                  Take Photo (Camera)
                </Button>
                <Button fullWidth variant="outlined" size="large" startIcon={<UploadIcon/>}
                  onClick={() => { if(fileRef.current) { fileRef.current.removeAttribute("capture"); fileRef.current.click(); }}}
                  sx={{ textTransform: "none", borderRadius: 2, py: 1.5 }}>
                  Upload from Gallery
                </Button>
              </Stack>
            )}
            <Alert severity="info" sx={{ mb: 2 }}>
              Make sure your name, license number, and expiry date are clearly visible.
            </Alert>
            <Button fullWidth variant="contained" size="large"
              disabled={!dlFile || uploading} onClick={uploadDl}
              sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.5 }}>
              {uploading ? <CircularProgress size={24} color="inherit"/> : "Submit Driver License"}
            </Button>
          </Paper>
        )}

        {step === 3 && (
          <Paper sx={{ borderRadius: 3, p: 4, textAlign: "center" }}>
            <Typography fontSize="4rem" mb={1}>{"🎉"}</Typography>
            <Typography variant="h5" fontWeight={800} mb={1} color="success.main">
              Application Submitted!
            </Typography>
            <Typography color="text.secondary" mb={3}>
              We will review your application and driver license within 1-2 business days.
            </Typography>
            <Alert severity="success" sx={{ textAlign: "left", mb: 2 }}>
              Application received<br/>
              Driver license uploaded<br/>
              Pending admin review
            </Alert>
            <Typography variant="body2" color="text.secondary">
              You will receive an email at <strong>{email}</strong> once approved.
              Questions? Call{" "}
              <a href="tel:+14692155413">(469) 215-5413</a> or email{" "}
              <a href="mailto:support@drivemcr.com">support@drivemcr.com</a>
            </Typography>
          </Paper>
        )}

        <Box sx={{ py: 4, textAlign: "center" }}>
          <Typography variant="caption" color="text.disabled">
            2026 MCR Car Rental
          </Typography>
        </Box>
      </Box>
    </Box>
  );
};

export default ContractorApplyPage;
