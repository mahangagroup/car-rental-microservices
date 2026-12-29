import { useEffect, useMemo, useState } from "react";
import { Link as RouterLink } from "react-router-dom";
import {
  Accordion, AccordionDetails, AccordionSummary, Box, Button, Container, Slider, Typography,
} from "@mui/material";
import ExpandMoreIcon from "@mui/icons-material/ExpandMore";

// What MCR keeps and what the card processor charges (matches the host payout ledger).
const MCR_SHARE = 0.15;
const CARD_PCT = 0.029;
const CARD_FLAT = 0.3;

const money = (v: number) =>
  v.toLocaleString("en-US", { style: "currency", currency: "USD", maximumFractionDigits: 0 });

const NAVY = "#0B1F3A";
const GOLD = "#FFC53D";

const FAQ: { q: string; a: string }[] = [
  {
    q: "What does it cost me?",
    a: "Nothing to list and no monthly fee. MCR only earns when you do: we keep 15% of each trip, after the trip is booked and paid. The card processor charges about 2.9% plus 30 cents per trip. You keep the rest.",
  },
  {
    q: "When do I get paid?",
    a: "3 days after each trip ends, straight to your bank account through Stripe. You can follow every trip and payout in your host dashboard.",
  },
  {
    q: "Who rents my car? Are renters checked?",
    a: "Every renter is screened before they drive. We review their driver's license and run a background check, and we only release the car to approved renters.",
  },
  {
    q: "Do I need insurance on my car?",
    a: "Yes. Your car must be insured, and your policy must allow it to be rented out. Some personal policies exclude rentals, so check with your insurance company before you list, and ask whether you need a rental or commercial policy. MCR is not an insurance company and does not insure your car.",
  },
  {
    q: "Do renters need insurance?",
    a: "Yes. Renters must have their own insurance before they drive. If a renter does not, we work with you to put coverage in place before the trip is approved.",
  },
  {
    q: "What happens if a renter damages my car?",
    a: "Damage is handled through the renter's insurance and your own policy. Tell us right away, and we will give you the trip record and renter details you need for the claim.",
  },
  {
    q: "Which cars qualify?",
    a: "Most cars under 10 years old and under 150,000 miles. SUVs, trucks, minivans and luxury cars are in the highest demand across the DFW area.",
  },
  {
    q: "Can MCR clean and prepare the car for me?",
    a: "Yes. Full service is available on request: MCR cleans and preps your car for every trip and keeps 30% of each booking instead of 15%. Many hosts start on the standard plan and add it later.",
  },
  {
    q: "How long does it take to start?",
    a: "Applying takes a few minutes. Add your car, set your daily price and submit. We review each application and let you know when your car is approved to go live.",
  },
];

export default function HostLandingPage() {
  const [rate, setRate] = useState(66);
  const [days, setDays] = useState(3);
  const [trips, setTrips] = useState(5);

  useEffect(() => {
    const prev = document.title;
    document.title = "Earn money with your car in DFW | MCR Car Rental";
    return () => { document.title = prev; };
  }, []);

  const calc = useMemo(() => {
    const gross = rate * days;
    const perTrip = Math.max(0, gross * (1 - MCR_SHARE - CARD_PCT) - CARD_FLAT);
    return { gross, perTrip, month: perTrip * trips, year: perTrip * trips * 12 };
  }, [rate, days, trips]);

  const cta = (label: string) => (
    <Button
      component={RouterLink}
      to="/register?ref=host"
      variant="contained"
      size="large"
      sx={{ bgcolor: GOLD, color: NAVY, fontWeight: 700, px: 4, py: 1.5, "&:hover": { bgcolor: "#ffd45f" } }}
    >
      {label}
    </Button>
  );

  return (
    <Box>
      {/* Hero */}
      <Box sx={{ bgcolor: NAVY, color: "#fff", py: { xs: 7, md: 10 } }}>
        <Container maxWidth="md">
          <Typography sx={{ letterSpacing: 2, fontWeight: 700, color: "#9FB3C8", mb: 2 }}>
            MCR CAR RENTAL · BECOME A HOST
          </Typography>
          <Typography component="h1" sx={{ fontWeight: 800, fontSize: { xs: 36, md: 56 }, lineHeight: 1.08, mb: 2 }}>
            Your car is parked.<br />It could be paying you.
          </Typography>
          <Typography sx={{ fontSize: { xs: 18, md: 22 }, color: "#D5DEE8", maxWidth: 640, mb: 4 }}>
            List your car with MCR in the Dallas–Fort Worth area. We find and screen the renters and handle the
            bookings. You keep <b style={{ color: GOLD }}>85%</b> of every trip, before card processing.
          </Typography>
          {cta("List your car")}
          <Typography sx={{ mt: 2, color: "#9FB3C8", fontSize: 14 }}>
            No listing fee. No monthly fee. MCR only earns when you do, after a trip is booked and paid.
          </Typography>
        </Container>
      </Box>

      {/* Calculator */}
      <Container maxWidth="md" sx={{ py: { xs: 6, md: 8 } }}>
        <Typography component="h2" sx={{ fontWeight: 800, fontSize: { xs: 26, md: 34 }, mb: 1 }}>
          What could your car earn?
        </Typography>
        <Typography color="text.secondary" sx={{ mb: 4 }}>
          Move the sliders to match your car. Earnings are after MCR's 15% and card processing.
        </Typography>

        <Box sx={{ display: "grid", gridTemplateColumns: { xs: "1fr", md: "1fr 1fr" }, gap: 4 }}>
          <Box>
            <Typography sx={{ fontWeight: 600 }}>Your daily price: {money(rate)}</Typography>
            <Slider value={rate} min={30} max={250} step={5} onChange={(_, v) => setRate(v as number)} sx={{ mb: 3 }} />
            <Typography sx={{ fontWeight: 600 }}>Average trip length: {days} {days === 1 ? "day" : "days"}</Typography>
            <Slider value={days} min={1} max={14} step={1} onChange={(_, v) => setDays(v as number)} sx={{ mb: 3 }} />
            <Typography sx={{ fontWeight: 600 }}>Trips per month: {trips}</Typography>
            <Slider value={trips} min={1} max={12} step={1} onChange={(_, v) => setTrips(v as number)} />
          </Box>

          <Box sx={{ bgcolor: NAVY, color: "#fff", borderRadius: 3, p: 4 }}>
            <Typography sx={{ color: "#9FB3C8" }}>You could take home about</Typography>
            <Typography sx={{ fontWeight: 800, fontSize: 52, color: GOLD, lineHeight: 1.1 }}>
              {money(calc.month)}<span style={{ fontSize: 20, color: "#D5DEE8" }}> / month</span>
            </Typography>
            <Typography sx={{ color: "#D5DEE8", mt: 1 }}>
              {money(calc.perTrip)} per {days}-day trip · about {money(calc.year)} a year
            </Typography>
            <Typography sx={{ color: "#9FB3C8", fontSize: 13, mt: 3 }}>
              An estimate, not a guarantee. Actual earnings depend on your car, your price and how often it is booked.
              Not included: your own costs such as fuel for delivery, cleaning, wear and your insurance.
            </Typography>
          </Box>
        </Box>
      </Container>

      {/* How it works */}
      <Box sx={{ bgcolor: "#F4F7FA", py: { xs: 6, md: 8 } }}>
        <Container maxWidth="md">
          <Typography component="h2" sx={{ fontWeight: 800, fontSize: { xs: 26, md: 34 }, mb: 4 }}>
            How it works
          </Typography>
          <Box sx={{ display: "grid", gridTemplateColumns: { xs: "1fr", md: "repeat(3, 1fr)" }, gap: 4 }}>
            {[
              ["1", "Apply online", "Add your car, your daily price and your proof of insurance. It takes a few minutes."],
              ["2", "We list it and book renters", "MCR screens every renter and handles the booking. Follow every trip in your host dashboard."],
              ["3", "Get paid", "Your earnings are paid to your bank 3 days after each trip ends."],
            ].map(([n, t, d]) => (
              <Box key={n}>
                <Typography sx={{ fontWeight: 800, fontSize: 40, color: "#E0A800", lineHeight: 1 }}>{n}</Typography>
                <Typography sx={{ fontWeight: 700, fontSize: 20, mb: 0.5 }}>{t}</Typography>
                <Typography color="text.secondary">{d}</Typography>
              </Box>
            ))}
          </Box>
        </Container>
      </Box>

      {/* Who qualifies */}
      <Container maxWidth="md" sx={{ py: { xs: 6, md: 8 } }}>
        <Typography component="h2" sx={{ fontWeight: 800, fontSize: { xs: 26, md: 34 }, mb: 2 }}>
          Which cars do well
        </Typography>
        <Typography sx={{ fontSize: 18, mb: 1 }}>
          Most cars under 10 years old and under 150,000 miles qualify.
        </Typography>
        <Typography color="text.secondary">
          SUVs, trucks, minivans and luxury cars are in the highest demand in Prosper, Frisco, Plano and across the
          DFW area. Not sure about yours? Apply anyway and we will tell you honestly if it is a fit.
        </Typography>
      </Container>

      {/* FAQ */}
      <Box sx={{ bgcolor: "#F4F7FA", py: { xs: 6, md: 8 } }}>
        <Container maxWidth="md">
          <Typography component="h2" sx={{ fontWeight: 800, fontSize: { xs: 26, md: 34 }, mb: 3 }}>
            Questions hosts ask
          </Typography>
          {FAQ.map((f) => (
            <Accordion key={f.q} disableGutters elevation={0} sx={{ border: "1px solid #DCE3EA", "&:not(:last-child)": { borderBottom: 0 } }}>
              <AccordionSummary expandIcon={<ExpandMoreIcon />}>
                <Typography sx={{ fontWeight: 600 }}>{f.q}</Typography>
              </AccordionSummary>
              <AccordionDetails>
                <Typography color="text.secondary">{f.a}</Typography>
              </AccordionDetails>
            </Accordion>
          ))}
        </Container>
      </Box>

      {/* Final CTA */}
      <Box sx={{ bgcolor: NAVY, color: "#fff", py: { xs: 6, md: 8 }, textAlign: "center" }}>
        <Container maxWidth="sm">
          <Typography component="h2" sx={{ fontWeight: 800, fontSize: { xs: 28, md: 38 }, mb: 2 }}>
            Ready to put your car to work?
          </Typography>
          <Typography sx={{ color: "#D5DEE8", mb: 4 }}>
            Questions first? Call or text (469) 215-5413.
          </Typography>
          {cta("List your car")}
        </Container>
      </Box>
    </Box>
  );
}
