import React, { useEffect, useRef, useState } from "react";
import { useParams } from "react-router-dom";
import {
  Box, Button, TextField, Typography, Stack, Alert,
  CircularProgress, Divider, Paper
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import DrawIcon        from "@mui/icons-material/Draw";
import api from "../api/client";

/**
 * ContractSignPage — /sign-contract/:token
 *
 * Customer opens this link on phone or desktop.
 * Shows the rental contract HTML + signature pad.
 * On submit: sends signedName + signatureData (base64) to backend.
 */
const ContractSignPage: React.FC = () => {
  const { token } = useParams<{ token: string }>();

  const [loading,    setLoading]    = useState(true);
  const [contract,   setContract]   = useState<any>(null);
  const [html,       setHtml]       = useState("");
  const [status,     setStatus]     = useState<"pending"|"already_signed"|"signed"|"error">("pending");
  const [signedName, setSignedName] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error,      setError]      = useState<string | null>(null);

  // Signature canvas
  const canvasRef    = useRef<HTMLCanvasElement>(null);
  const drawing      = useRef(false);
  const [hasSig, setHasSig] = useState(false);

  useEffect(() => {
    if (!token) return;
    api.get(`/api/contracts/sign/${token}`)
      .then(r => {
        setContract(r.data.contract);
        setHtml(r.data.html || "");
        setStatus(r.data.status === "already_signed" ? "already_signed" : "pending");
      })
      .catch(() => setStatus("error"))
      .finally(() => setLoading(false));
  }, [token]);

  // Canvas drawing
  const getPos = (e: any, canvas: HTMLCanvasElement) => {
    const rect = canvas.getBoundingClientRect();
    if (e.touches) {
      return {
        x: e.touches[0].clientX - rect.left,
        y: e.touches[0].clientY - rect.top
      };
    }
    return { x: e.clientX - rect.left, y: e.clientY - rect.top };
  };

  const startDraw = (e: any) => {
    drawing.current = true;
    const canvas = canvasRef.current!;
    const ctx = canvas.getContext("2d")!;
    const pos = getPos(e, canvas);
    ctx.beginPath();
    ctx.moveTo(pos.x, pos.y);
    e.preventDefault();
  };

  const draw = (e: any) => {
    if (!drawing.current) return;
    const canvas = canvasRef.current!;
    const ctx = canvas.getContext("2d")!;
    ctx.lineWidth = 2;
    ctx.lineCap = "round";
    ctx.strokeStyle = "#1a1a1a";
    const pos = getPos(e, canvas);
    ctx.lineTo(pos.x, pos.y);
    ctx.stroke();
    setHasSig(true);
    e.preventDefault();
  };

  const stopDraw = () => { drawing.current = false; };

  const clearSig = () => {
    const canvas = canvasRef.current!;
    canvas.getContext("2d")!.clearRect(0, 0, canvas.width, canvas.height);
    setHasSig(false);
  };

  const handleSubmit = async () => {
    if (!signedName.trim()) { setError("Please type your full name."); return; }
    if (!hasSig) { setError("Please draw your signature."); return; }

    const canvas = canvasRef.current!;
    const signatureData = canvas.toDataURL("image/png");

    setSubmitting(true); setError(null);
    try {
      await api.post(`/api/contracts/sign/${token}`, { signedName, signatureData });
      setStatus("signed");
    } catch (e: any) {
      setError(e?.response?.data?.error || "Failed to submit signature. Please try again.");
    } finally { setSubmitting(false); }
  };

  if (loading) return (
    <Box display="flex" justifyContent="center" alignItems="center" minHeight="100vh">
      <CircularProgress/>
    </Box>
  );

  if (status === "error") return (
    <Box sx={{ maxWidth: 500, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <Alert severity="error">Invalid or expired signing link. Please contact support@drivemcr.com</Alert>
    </Box>
  );

  if (status === "already_signed" || status === "signed") return (
    <Box sx={{ maxWidth: 600, mx: "auto", mt: 8, px: 2, textAlign: "center" }}>
      <CheckCircleIcon sx={{ fontSize: 80, color: "success.main", mb: 2 }}/>
      <Typography variant="h5" fontWeight={700} mb={1}>
        Contract Signed!
      </Typography>
      <Typography color="text.secondary" mb={2}>
        {status === "signed"
          ? "Your rental contract has been signed successfully. You'll receive a copy by email."
          : "This contract has already been signed."
        }
      </Typography>
      {contract && (
        <Paper variant="outlined" sx={{ p: 2, textAlign: "left", mt: 2 }}>
          <Typography variant="body2"><strong>Booking:</strong> #{contract.bookingId?.slice(-8).toUpperCase()}</Typography>
          <Typography variant="body2"><strong>Vehicle:</strong> {contract.vehicleName}</Typography>
          <Typography variant="body2"><strong>Signed by:</strong> {contract.signedName}</Typography>
        </Paper>
      )}
      <Typography variant="caption" color="text.secondary" display="block" mt={2}>
        MCR Car Rental · support@drivemcr.com · (940) 218-8031
      </Typography>
    </Box>
  );

  return (
    <Box sx={{ maxWidth: 800, mx: "auto", px: 2, py: 4 }}>
      {/* Header */}
      <Box sx={{ textAlign: "center", mb: 3 }}>
        <Typography variant="h5" fontWeight={800} color="primary.main">
          MCR Car Rental
        </Typography>
        <Typography variant="h6" fontWeight={600} mt={0.5}>
          Rental Agreement — Please Review & Sign
        </Typography>
        <Typography variant="body2" color="text.secondary">
          Booking #{contract?.bookingId?.slice(-8).toUpperCase()} · {contract?.vehicleName}
        </Typography>
      </Box>

      {/* Contract HTML */}
      {html && (
        <Paper variant="outlined" sx={{ p: 2, mb: 3, maxHeight: 500, overflow: "auto" }}>
          <div dangerouslySetInnerHTML={{ __html: html }}/>
        </Paper>
      )}

      <Divider sx={{ my: 3 }}/>

      {/* Signature section */}
      <Typography variant="h6" fontWeight={700} mb={2}>
        <DrawIcon sx={{ mr: 1, verticalAlign: "middle" }}/>
        Sign the Agreement
      </Typography>

      <Stack spacing={2.5}>
        <TextField
          label="Type your full legal name"
          value={signedName}
          onChange={e => setSignedName(e.target.value)}
          fullWidth
          placeholder="e.g. John Michael Smith"
          helperText="This will serve as your electronic signature"
        />

        <Box>
          <Typography variant="subtitle2" fontWeight={600} mb={1}>
            Draw your signature below:
          </Typography>
          <Box sx={{ border: "2px solid #ccc", borderRadius: 2, overflow: "hidden",
            backgroundColor: "#fafafa", touchAction: "none" }}>
            <canvas
              ref={canvasRef}
              width={Math.min(window.innerWidth - 48, 740)}
              height={160}
              onMouseDown={startDraw}
              onMouseMove={draw}
              onMouseUp={stopDraw}
              onMouseLeave={stopDraw}
              onTouchStart={startDraw}
              onTouchMove={draw}
              onTouchEnd={stopDraw}
              style={{ display: "block", cursor: "crosshair" }}
            />
          </Box>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mt={0.5}>
            <Typography variant="caption" color="text.secondary">
              Use your finger (phone) or mouse (desktop) to draw your signature
            </Typography>
            <Button size="small" onClick={clearSig} sx={{ textTransform: "none" }}>
              Clear
            </Button>
          </Stack>
        </Box>

        {error && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}

        <Alert severity="info" sx={{ fontSize: "0.8rem" }}>
          By signing below, I confirm I have read, understand, and agree to all terms and conditions
          in this rental agreement. This electronic signature is legally binding.
        </Alert>

        <Button
          fullWidth variant="contained" size="large"
          onClick={handleSubmit}
          disabled={submitting || !signedName.trim() || !hasSig}
          sx={{ py: 1.5, fontWeight: 700, fontSize: "1rem", borderRadius: 2 }}>
          {submitting
            ? <CircularProgress size={24} color="inherit"/>
            : "✅ I Agree — Submit Signed Contract"
          }
        </Button>

        <Typography variant="caption" color="text.secondary" textAlign="center">
          🔒 This signature is secured with your IP address and timestamp · MCR Car Rental
        </Typography>
      </Stack>
    </Box>
  );
};

export default ContractSignPage;
