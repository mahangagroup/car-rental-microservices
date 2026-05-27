import React, { useEffect, useState } from "react";
import {
  Box, Typography, Paper, Stack, Button, Chip, Alert,
  CircularProgress, Divider, Snackbar, Table, TableBody,
  TableCell, TableHead, TableRow, TableContainer
} from "@mui/material";
import ContentCopyIcon  from "@mui/icons-material/ContentCopy";
import WhatsAppIcon     from "@mui/icons-material/WhatsApp";
import FacebookIcon     from "@mui/icons-material/Facebook";
import ShareIcon        from "@mui/icons-material/Share";
import EmojiEventsIcon  from "@mui/icons-material/EmojiEvents";
import PeopleIcon       from "@mui/icons-material/People";
import AttachMoneyIcon  from "@mui/icons-material/AttachMoney";
import api              from "../api/client";
import dayjs            from "dayjs";

type ReferralUse = {
  bookingId: string;
  newUserEmail: string;
  discountGiven: number;
  creditEarned: number;
  creditCode: string;
  usedAt: string;
};

type ReferralData = {
  eligible: boolean;
  message?: string;
  referralCode?: string;
  shareUrl?: string;
  shareMessage?: string;
  totalUses?: number;
  totalEarned?: number;
  uses?: ReferralUse[];
};

const ReferralCard: React.FC = () => {
  const [data, setData]     = useState<ReferralData | null>(null);
  const [loading, setLoading] = useState(true);
  const [copied, setCopied]   = useState(false);

  useEffect(() => {
    api.get("/api/referrals/my-code")
      .then(r => setData(r.data))
      .catch(() => setData({ eligible: false, message: "Unable to load referral data." }))
      .finally(() => setLoading(false));
  }, []);

  const copyLink = () => {
    if (!data?.shareUrl) return;
    navigator.clipboard.writeText(data.shareUrl);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const shareWhatsApp = () =>
    window.open(`https://wa.me/?text=${encodeURIComponent(data?.shareMessage || "")}`, "_blank");

  const shareFacebook = () =>
    window.open(`https://www.facebook.com/sharer/sharer.php?u=${encodeURIComponent(data?.shareUrl || "")}`, "_blank");

  const nativeShare = async () => {
    if (navigator.share && data) {
      await navigator.share({ title: "MCR Car Rental — 10% off", text: data.shareMessage, url: data.shareUrl });
    } else { copyLink(); }
  };

  if (loading) return <Box display="flex" justifyContent="center" p={3}><CircularProgress size={24} /></Box>;

  if (!data?.eligible) {
    return (
      <Paper sx={{ p: 3, borderRadius: 3, border: "1px solid", borderColor: "divider" }}>
        <Stack direction="row" alignItems="center" spacing={1.5} mb={1}>
          <EmojiEventsIcon color="disabled" />
          <Typography variant="subtitle1" fontWeight={700} color="text.secondary">
            Referral Program
          </Typography>
        </Stack>
        <Alert severity="info" sx={{ mt: 1 }}>
          {data?.message || "Complete your first booking to unlock your personal referral code!"}
        </Alert>
      </Paper>
    );
  }

  return (
    <Paper sx={{ p: 3, borderRadius: 3, border: "2px solid", borderColor: "primary.main" }}>
      {/* Header */}
      <Stack direction="row" alignItems="center" spacing={1.5} mb={2}>
        <Box sx={{ p: 1, borderRadius: 2, backgroundColor: "primary.main" }}>
          <EmojiEventsIcon sx={{ color: "white", fontSize: 20 }} />
        </Box>
        <Box>
          <Typography variant="subtitle1" fontWeight={700}>Referral Program</Typography>
          <Typography variant="caption" color="text.secondary">
            Share your code — earn $credits when friends book
          </Typography>
        </Box>
      </Stack>

      {/* Stats */}
      <Stack direction="row" spacing={2} mb={2}>
        <Box sx={{ flex: 1, p: 1.5, backgroundColor: "primary.50", borderRadius: 2, textAlign: "center" }}>
          <Stack direction="row" alignItems="center" justifyContent="center" spacing={0.5}>
            <PeopleIcon sx={{ fontSize: 16, color: "primary.main" }} />
            <Typography variant="h5" fontWeight={800} color="primary.main">
              {data.totalUses || 0}
            </Typography>
          </Stack>
          <Typography variant="caption" color="text.secondary">Friends Referred</Typography>
        </Box>
        <Box sx={{ flex: 1, p: 1.5, backgroundColor: "success.50", borderRadius: 2, textAlign: "center" }}>
          <Stack direction="row" alignItems="center" justifyContent="center" spacing={0.5}>
            <AttachMoneyIcon sx={{ fontSize: 16, color: "success.main" }} />
            <Typography variant="h5" fontWeight={800} color="success.main">
              ${(data.totalEarned || 0).toFixed(0)}
            </Typography>
          </Stack>
          <Typography variant="caption" color="text.secondary">Credits Earned</Typography>
        </Box>
        <Box sx={{ flex: 1, p: 1.5, backgroundColor: "warning.50", borderRadius: 2, textAlign: "center" }}>
          <Typography variant="h5" fontWeight={800} color="warning.main">10%</Typography>
          <Typography variant="caption" color="text.secondary">Friend Gets Off</Typography>
        </Box>
      </Stack>

      {/* Referral code display */}
      <Box sx={{ p: 2, backgroundColor: "grey.50", borderRadius: 2, mb: 2,
        border: "2px dashed", borderColor: "primary.main", textAlign: "center" }}>
        <Typography variant="caption" color="text.secondary" display="block" mb={0.5}>
          Your Referral Code
        </Typography>
        <Typography variant="h5" fontWeight={900} color="primary.main" letterSpacing={2}>
          {data.referralCode}
        </Typography>
        <Typography variant="caption" color="text.secondary" display="block" mt={0.5}
          sx={{ fontFamily: "monospace", fontSize: "0.7rem", wordBreak: "break-all" }}>
          {data.shareUrl}
        </Typography>
      </Box>

      {/* How it works */}
      <Box sx={{ p: 2, backgroundColor: "info.50", borderRadius: 2, mb: 2 }}>
        <Typography variant="caption" fontWeight={700} color="info.main" display="block" mb={0.5}>
          HOW IT WORKS
        </Typography>
        <Typography variant="caption" color="text.secondary">
          1. Share your code with friends &nbsp;→&nbsp;
          2. They get <strong>10% off</strong> their booking &nbsp;→&nbsp;
          3. You earn <strong>5% credit</strong> (min $10) on their booking total
        </Typography>
      </Box>

      {/* Share buttons */}
      <Stack spacing={1}>
        <Button fullWidth variant="contained" startIcon={<ContentCopyIcon />}
          onClick={copyLink}
          sx={{ textTransform: "none", fontWeight: 700 }}>
          {copied ? "✓ Link Copied!" : "Copy Referral Link"}
        </Button>
        <Stack direction="row" spacing={1}>
          <Button fullWidth variant="outlined" startIcon={<WhatsAppIcon />}
            onClick={shareWhatsApp}
            sx={{ textTransform: "none",
              borderColor: "#25D366", color: "#25D366",
              "&:hover": { backgroundColor: "#f0fff4", borderColor: "#25D366" } }}>
            WhatsApp
          </Button>
          <Button fullWidth variant="outlined" startIcon={<FacebookIcon />}
            onClick={shareFacebook}
            sx={{ textTransform: "none",
              borderColor: "#1877F2", color: "#1877F2",
              "&:hover": { backgroundColor: "#f0f4ff", borderColor: "#1877F2" } }}>
            Facebook
          </Button>
          <Button fullWidth variant="outlined" startIcon={<ShareIcon />}
            onClick={nativeShare}
            sx={{ textTransform: "none" }}>
            More
          </Button>
        </Stack>
      </Stack>

      {/* Referral history */}
      {data.uses && data.uses.length > 0 && (
        <>
          <Divider sx={{ my: 2 }} />
          <Typography variant="subtitle2" fontWeight={700} mb={1}>
            Referral History
          </Typography>
          <TableContainer>
            <Table size="small">
              <TableHead sx={{ backgroundColor: "grey.50" }}>
                <TableRow>
                  <TableCell><strong>Date</strong></TableCell>
                  <TableCell><strong>Friend</strong></TableCell>
                  <TableCell align="right"><strong>Your Credit</strong></TableCell>
                  <TableCell><strong>Credit Code</strong></TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {data.uses.map((use, i) => (
                  <TableRow key={i}>
                    <TableCell>
                      <Typography variant="caption">
                        {dayjs(use.usedAt).format("MMM DD, YYYY")}
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Typography variant="caption">
                        {use.newUserEmail?.split("@")[0]}
                      </Typography>
                    </TableCell>
                    <TableCell align="right">
                      <Typography variant="caption" color="success.main" fontWeight={700}>
                        +${use.creditEarned.toFixed(2)}
                      </Typography>
                    </TableCell>
                    <TableCell>
                      <Chip label={use.creditCode} size="small"
                        sx={{ fontSize: "0.65rem", fontFamily: "monospace" }} />
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        </>
      )}

      <Snackbar open={copied} autoHideDuration={2000} onClose={() => setCopied(false)}
        message="✓ Referral link copied!" anchorOrigin={{ vertical: "bottom", horizontal: "center" }} />
    </Paper>
  );
};

export default ReferralCard;
