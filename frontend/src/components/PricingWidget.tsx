import React, { useState, useEffect } from "react";
import axios from "axios";
import {
  Box, Typography, Stack, Chip, Divider, CircularProgress,
  Alert, Card, CardContent
} from "@mui/material";
import LocalOfferIcon    from "@mui/icons-material/LocalOffer";
import EventIcon         from "@mui/icons-material/Event";
import AttachMoneyIcon   from "@mui/icons-material/AttachMoney";

type PricingQuote = {
  vehicleClass:       string;
  platform:           string;
  days:               number;
  duration:           string;
  baseDailyRate:      number;
  subtotal:           number;
  seasonalRate:       string;
  seasonalMultiplier: number;
  subtotalWithMarkup: number;
  tax:                number;
  total:              number;
  depositRequired:    number;
  savingsVsDaily:     number | null;
};

type Props = {
  vehicleClass: string;   // ECONOMY, MIDSIZE, SUV, etc.
  startDate:    string;   // YYYY-MM-DD
  endDate:      string;   // YYYY-MM-DD
  platform?:    string;   // MCR (default), TURO, OUTDOORSY
  onPriceLoad?: (quote: PricingQuote) => void;
};

const PricingWidget: React.FC<Props> = ({
  vehicleClass, startDate, endDate,
  platform = "MCR", onPriceLoad
}) => {
  const [quote,   setQuote]   = useState<PricingQuote | null>(null);
  const [loading, setLoading] = useState(false);
  const [error,   setError]   = useState<string | null>(null);

  useEffect(() => {
    if (!vehicleClass || !startDate || !endDate) return;
    if (startDate >= endDate) return;

    setLoading(true); setError(null);
    axios.get("/api/pricing/quote", {
      params: { vehicleClass, startDate, endDate, platform }
    })
      .then(r => {
        setQuote(r.data);
        onPriceLoad?.(r.data);
      })
      .catch(() => setError("Could not calculate price. Please try again."))
      .finally(() => setLoading(false));
  }, [vehicleClass, startDate, endDate, platform]);

  if (!startDate || !endDate) return null;

  if (loading) return (
    <Box display="flex" justifyContent="center" py={3}>
      <CircularProgress size={28} sx={{ color: "#C9A84C" }} />
    </Box>
  );

  if (error) return <Alert severity="error">{error}</Alert>;
  if (!quote) return null;

  const isDiscounted   = quote.savingsVsDaily && quote.savingsVsDaily > 0;
  const isSeasonal     = quote.seasonalMultiplier !== 1.0;
  const isHighSeason   = quote.seasonalMultiplier > 1.0;
  const isLowSeason    = quote.seasonalMultiplier < 1.0;

  return (
    <Card sx={{
      backgroundColor: "#1a1a1a",
      border: "1px solid rgba(201,168,76,0.3)",
      borderRadius: 2,
    }}>
      <CardContent sx={{ p: 2.5 }}>

        {/* Duration */}
        <Stack direction="row" alignItems="center" spacing={1} mb={2}>
          <EventIcon sx={{ fontSize: 18, color: "text.secondary" }} />
          <Typography variant="body2" color="text.secondary">
            {quote.duration}
          </Typography>
          {isDiscounted && (
            <Chip
              icon={<LocalOfferIcon sx={{ fontSize: "0.8rem !important" }} />}
              label={`Save $${quote.savingsVsDaily?.toFixed(0)} vs daily`}
              size="small"
              sx={{ backgroundColor: "rgba(46,125,50,0.2)", color: "#66bb6a",
                border: "1px solid rgba(46,125,50,0.4)", fontSize: "0.7rem" }}
            />
          )}
        </Stack>

        {/* Seasonal banner */}
        {isSeasonal && (
          <Alert
            severity={isHighSeason ? "warning" : "info"}
            sx={{ mb: 2, py: 0.5, fontSize: "0.8rem" }}
          >
            {isHighSeason
              ? `🔥 ${quote.seasonalRate} pricing (+${Math.round((quote.seasonalMultiplier - 1) * 100)}%)`
              : `💡 ${quote.seasonalRate} — low season discount (${Math.round((1 - quote.seasonalMultiplier) * 100)}% off)`
            }
          </Alert>
        )}

        {/* Price breakdown */}
        <Stack spacing={1}>
          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">
              Base rate
            </Typography>
            <Typography variant="body2">
              ${quote.baseDailyRate}/day × {quote.days} days
            </Typography>
          </Stack>

          {isDiscounted && (
            <Stack direction="row" justifyContent="space-between">
              <Typography variant="body2" color="text.secondary">
                {quote.days >= 28 ? "Monthly" : "Weekly"} rate applied
              </Typography>
              <Typography variant="body2" sx={{ color: "#66bb6a" }}>
                -${quote.savingsVsDaily?.toFixed(2)}
              </Typography>
            </Stack>
          )}

          {isSeasonal && (
            <Stack direction="row" justifyContent="space-between">
              <Typography variant="body2" color="text.secondary">
                Seasonal adjustment
              </Typography>
              <Typography variant="body2"
                sx={{ color: isHighSeason ? "#ffa726" : "#66bb6a" }}>
                {isHighSeason ? "+" : "-"}
                {Math.abs(Math.round((quote.seasonalMultiplier - 1) * 100))}%
              </Typography>
            </Stack>
          )}

          <Stack direction="row" justifyContent="space-between">
            <Typography variant="body2" color="text.secondary">
              Tax & fees (8.25%)
            </Typography>
            <Typography variant="body2">
              ${quote.tax.toFixed(2)}
            </Typography>
          </Stack>

          <Divider sx={{ my: 0.5 }} />

          {/* Total */}
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Typography fontWeight={700}>Total</Typography>
            <Typography variant="h5" fontWeight={800} sx={{ color: "#C9A84C" }}>
              ${quote.total.toFixed(2)}
            </Typography>
          </Stack>

          {/* Deposit */}
          <Box sx={{
            backgroundColor: "rgba(201,168,76,0.08)",
            border: "1px solid rgba(201,168,76,0.2)",
            borderRadius: 1.5, p: 1.5, mt: 0.5
          }}>
            <Stack direction="row" justifyContent="space-between" alignItems="center">
              <Stack>
                <Typography variant="body2" fontWeight={600}>
                  Due at booking
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  Refundable deposit
                </Typography>
              </Stack>
              <Typography variant="h6" fontWeight={700} sx={{ color: "#C9A84C" }}>
                ${quote.depositRequired.toFixed(2)}
              </Typography>
            </Stack>
          </Box>

          {/* Per day breakdown */}
          <Typography variant="caption" color="text.secondary" textAlign="center" mt={0.5}>
            ${(quote.total / quote.days).toFixed(2)}/day effective rate
          </Typography>
        </Stack>
      </CardContent>
    </Card>
  );
};

export default PricingWidget;
