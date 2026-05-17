// Add this component to frontend/src/components/TuroBanner.tsx

import React, { useState } from "react";
import {
  Box, Typography, Button, Stack, Dialog,
  DialogContent, DialogTitle, IconButton, Chip
} from "@mui/material";
import CloseIcon from "@mui/icons-material/Close";
import OpenInNewIcon from "@mui/icons-material/OpenInNew";
import QrCode2Icon from "@mui/icons-material/QrCode2";

const TURO_URL = "https://turo.com/us/en/host/31865739";
const TURO_QR  = "/turo-qr-code.png"; // place the QR image in frontend/public/

const TuroBanner: React.FC = () => {
  const [qrOpen, setQrOpen] = useState(false);

  return (
    <>
      <Box sx={{
        mt: 4, mb: 3,
        background: "linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%)",
        borderRadius: 3,
        overflow: "hidden",
        position: "relative",
        border: "1px solid rgba(255,255,255,0.08)",
        boxShadow: "0 8px 32px rgba(0,0,0,0.2)",
      }}>
        {/* Decorative circle */}
        <Box sx={{
          position: "absolute", top: -40, right: -40,
          width: 200, height: 200, borderRadius: "50%",
          background: "rgba(0,193,255,0.06)",
          pointerEvents: "none",
        }} />

        <Stack direction={{ xs: "column", sm: "row" }}
          alignItems={{ xs: "flex-start", sm: "center" }}
          justifyContent="space-between"
          spacing={2} sx={{ px: 3, py: 2.5 }}>

          {/* Left — text */}
          <Stack direction="row" alignItems="center" spacing={2}>
            {/* Turo-style T logo */}
            <Box sx={{
              width: 44, height: 44, borderRadius: 2,
              background: "linear-gradient(135deg, #00c1ff, #0090ff)",
              display: "flex", alignItems: "center", justifyContent: "center",
              flexShrink: 0, boxShadow: "0 4px 12px rgba(0,193,255,0.3)",
            }}>
              <Typography fontWeight={900} color="white" fontSize={22} lineHeight={1}>T</Typography>
            </Box>

            <Box>
              <Stack direction="row" alignItems="center" spacing={1}>
                <Typography variant="subtitle1" fontWeight={700} color="white">
                  Also available on Turo
                </Typography>
                <Chip label="Verified Host" size="small"
                  sx={{ backgroundColor: "rgba(0,193,255,0.15)", color: "#00c1ff",
                    fontSize: "0.65rem", fontWeight: 700, height: 20,
                    border: "1px solid rgba(0,193,255,0.3)" }} />
              </Stack>
              <Typography variant="body2" color="rgba(255,255,255,0.6)" mt={0.25}>
                Prefer booking through Turo? Find our vehicles on the Turo platform.
              </Typography>
            </Box>
          </Stack>

          {/* Right — buttons */}
          <Stack direction="row" spacing={1.5} flexShrink={0}>
            <Button
              variant="outlined"
              size="small"
              startIcon={<QrCode2Icon />}
              onClick={() => setQrOpen(true)}
              sx={{
                borderColor: "rgba(255,255,255,0.25)", color: "rgba(255,255,255,0.8)",
                textTransform: "none", borderRadius: 2, fontWeight: 600,
                "&:hover": { borderColor: "#00c1ff", color: "#00c1ff",
                  backgroundColor: "rgba(0,193,255,0.08)" },
              }}>
              QR Code
            </Button>
            <Button
              variant="contained"
              size="small"
              endIcon={<OpenInNewIcon />}
              href={TURO_URL}
              target="_blank"
              rel="noopener noreferrer"
              sx={{
                background: "linear-gradient(135deg, #00c1ff, #0090ff)",
                textTransform: "none", borderRadius: 2, fontWeight: 700,
                boxShadow: "0 4px 12px rgba(0,193,255,0.3)",
                "&:hover": { background: "linear-gradient(135deg, #00d4ff, #00a8ff)",
                  boxShadow: "0 6px 16px rgba(0,193,255,0.4)" },
              }}>
              Book on Turo
            </Button>
          </Stack>
        </Stack>
      </Box>

      {/* QR Code Dialog */}
      <Dialog open={qrOpen} onClose={() => setQrOpen(false)} maxWidth="xs" fullWidth
        PaperProps={{ sx: { borderRadius: 3, overflow: "hidden" } }}>
        <DialogTitle sx={{
          background: "linear-gradient(135deg, #1a1a2e, #0f3460)",
          color: "white", pb: 1.5
        }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Stack direction="row" alignItems="center" spacing={1.5}>
              <Box sx={{
                width: 32, height: 32, borderRadius: 1,
                background: "linear-gradient(135deg, #00c1ff, #0090ff)",
                display: "flex", alignItems: "center", justifyContent: "center",
              }}>
                <Typography fontWeight={900} color="white" fontSize={16}>T</Typography>
              </Box>
              <Typography fontWeight={700}>Book on Turo</Typography>
            </Stack>
            <IconButton onClick={() => setQrOpen(false)} size="small" sx={{ color: "white" }}>
              <CloseIcon fontSize="small" />
            </IconButton>
          </Stack>
        </DialogTitle>

        <DialogContent sx={{ textAlign: "center", py: 3 }}>
          <Typography variant="body2" color="text.secondary" mb={2}>
            Scan with your phone to open our Turo listing
          </Typography>

          <Box sx={{
            display: "inline-block", p: 2, borderRadius: 2,
            border: "2px solid", borderColor: "divider",
            backgroundColor: "white",
          }}>
            <img src={TURO_QR} alt="Turo QR Code" style={{ width: 200, height: 200, display: "block" }} />
          </Box>

          <Typography variant="caption" color="text.secondary" display="block" mt={1.5}>
            Or tap the button below
          </Typography>

          <Button
            variant="contained"
            fullWidth
            href={TURO_URL}
            target="_blank"
            rel="noopener noreferrer"
            endIcon={<OpenInNewIcon />}
            sx={{
              mt: 2, borderRadius: 2, fontWeight: 700, textTransform: "none",
              background: "linear-gradient(135deg, #00c1ff, #0090ff)",
              py: 1.25,
            }}>
            Open Turo Listing
          </Button>
        </DialogContent>
      </Dialog>
    </>
  );
};

export default TuroBanner;