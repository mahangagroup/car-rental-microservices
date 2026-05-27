import React, { useState, useEffect } from "react";
import {
  Box, Typography, Paper, Stack, TextField, Button,
  CircularProgress, Alert, Accordion, AccordionSummary,
  AccordionDetails, Grid
} from "@mui/material";
import ExpandMoreIcon  from "@mui/icons-material/ExpandMore";
import WhatsAppIcon    from "@mui/icons-material/WhatsApp";
import EmailIcon       from "@mui/icons-material/Email";
import LocationOnIcon  from "@mui/icons-material/LocationOn";
import AccessTimeIcon  from "@mui/icons-material/AccessTime";
import api             from "../api/client";

const DEFAULT_WHATSAPP = "19047186455";
const DEFAULT_EMAIL    = "support@drivemcr.com";

const FAQ_ITEMS = [
  { q: "How does the security deposit work?", a: "A refundable security deposit is required at booking. The amount is based on your risk profile: Low risk = $100, Medium = $200, High = $300. It is fully refunded within 5–7 business days after the vehicle is returned in good condition." },
  { q: "What is your cancellation policy?", a: "Cancellations made 48+ hours before your pickup time receive a full refund. Cancellations within 48 hours may incur up to a 50% fee. Contact us as early as possible if your plans change." },
  { q: "Can I use the vehicle for Uber, Lyft or DoorDash?", a: "Yes! Several vehicles in our fleet are rideshare-eligible. Look for the 'Rideshare OK' badge on our vehicle listings. These are approved for Uber, Lyft, DoorDash, and other gig platforms." },
  { q: "What are your mileage limits?", a: "Most rentals include 250 miles per day. Excess mileage is charged at a per-mile rate shown on the vehicle listing. Contact us if you need an unlimited mileage plan for long trips." },
  { q: "Do you offer weekly or monthly rates?", a: "Yes — weekly rentals get 10% off the daily rate, and monthly rentals get 20% off. These discounts are applied automatically when you select your dates." },
  { q: "What documents do I need to rent?", a: "You need a valid driver's license (min age 21). A background check is run during registration. You can select insurance coverage during the booking process." },
  { q: "Where do I pick up the vehicle?", a: "Pickup is in Prosper, TX. We also offer delivery within a certain radius for an additional fee. Exact pickup location details are provided after booking confirmation." },
  { q: "Can I extend my rental?", a: "Yes, extensions can be requested through your profile or by contacting us via WhatsApp. Extensions are subject to vehicle availability and no conflicting bookings." },
];

const ContactPage: React.FC = () => {
  const [whatsapp, setWhatsapp]       = useState(DEFAULT_WHATSAPP);
  const [supportEmail, setSupportEmail] = useState(DEFAULT_EMAIL);
  const [bizHours, setBizHours]       = useState("Mon-Sat: 8am-8pm, Sun: 10am-6pm");

  const [formName, setFormName]       = useState("");
  const [formEmail, setFormEmail]     = useState("");
  const [formMessage, setFormMessage] = useState("");
  const [formSending, setFormSending] = useState(false);
  const [formSent, setFormSent]       = useState(false);
  const [formError, setFormError]     = useState<string | null>(null);

  useEffect(() => {
    api.get("/api/rental-settings").then(r => {
      if (r.data?.whatsappNumber) setWhatsapp(r.data.whatsappNumber);
      if (r.data?.supportEmail)   setSupportEmail(r.data.supportEmail);
      if (r.data?.businessHours)  setBizHours(r.data.businessHours);
    }).catch(() => {});
  }, []);

  const sendContactForm = async () => {
    if (!formName.trim() || !formEmail.trim() || !formMessage.trim()) {
      setFormError("Please fill in all fields."); return;
    }
    setFormSending(true); setFormError(null);
    try {
      await api.post("/api/auth/support/contact", {
        name: formName, email: formEmail, message: formMessage
      });
      setFormSent(true);
      setFormName(""); setFormEmail(""); setFormMessage("");
    } catch {
      window.location.href = `mailto:${supportEmail}?subject=MCR Car Rental Inquiry from ${formName}&body=${encodeURIComponent(formMessage)}`;
      setFormSent(true);
    } finally { setFormSending(false); }
  };

  const waLink = `https://wa.me/${whatsapp}?text=Hi! I have a question about MCR Car Rental.`;

  return (
    <Box maxWidth={1000} mx="auto">
      {/* Hero */}
      <Box sx={{ textAlign: "center", mb: 5 }}>
        <Typography variant="h4" fontWeight={700} mb={1}>Contact MCR Car Rental</Typography>
        <Typography variant="body1" color="text.secondary">
          We're here to help. Reach us by WhatsApp, email, or use the form below.
        </Typography>
      </Box>

      {/* Contact cards */}
      <Grid container spacing={3} mb={4}>
        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%",
            border: "2px solid #25D366", cursor: "pointer",
            "&:hover": { backgroundColor: "#f0fff4" } }}
            onClick={() => window.open(waLink, "_blank")}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "#25D366",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <WhatsAppIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>WhatsApp</Typography>
            <Typography variant="body2" color="text.secondary" mb={1.5}>Fastest response</Typography>
            <Button variant="contained" size="small" fullWidth
              sx={{ textTransform: "none", backgroundColor: "#25D366",
                "&:hover": { backgroundColor: "#1ea855" } }}
              onClick={e => { e.stopPropagation(); window.open(waLink, "_blank"); }}>
              Chat on WhatsApp
            </Button>
          </Paper>
        </Grid>

        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%" }}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "primary.main",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <EmailIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Email</Typography>
            <Typography variant="body2" color="text.secondary" mb={1.5}>Reply within 24hrs</Typography>
            <Button variant="outlined" size="small" fullWidth
              sx={{ textTransform: "none" }} href={`mailto:${supportEmail}`}>
              {supportEmail}
            </Button>
          </Paper>
        </Grid>

        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%" }}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "error.main",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <LocationOnIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Location</Typography>
            <Typography variant="body2" color="text.secondary">Prosper, TX 75078</Typography>
            <Typography variant="body2" color="text.secondary" mb={1.5}>Serving all DFW</Typography>
            <Button variant="outlined" size="small" fullWidth sx={{ textTransform: "none" }}
              href="https://maps.google.com/?q=Prosper,TX+75078" target="_blank">
              Get Directions
            </Button>
          </Paper>
        </Grid>

        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%" }}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "warning.main",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <AccessTimeIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Hours</Typography>
            {bizHours.split(",").map((h, i) => (
              <Typography key={i} variant="body2" color="text.secondary">{h.trim()}</Typography>
            ))}
            <Typography variant="caption" color="success.main" display="block" mt={1} fontWeight={600}>
              Online booking 24/7
            </Typography>
          </Paper>
        </Grid>
      </Grid>

      {/* Contact form — full width */}
      <Paper sx={{ p: 3, borderRadius: 3, mb: 4 }}>
        <Grid container spacing={3}>
          <Grid item xs={12} md={6}>
            <Typography variant="h6" fontWeight={700} mb={0.5}>Send us a message</Typography>
            <Typography variant="body2" color="text.secondary" mb={2.5}>
              We'll get back to you within 24 hours.
            </Typography>
            {formSent ? (
              <Alert severity="success" sx={{ borderRadius: 2 }}>
                Message sent! We'll get back to you shortly. For urgent matters, WhatsApp us directly.
              </Alert>
            ) : (
              <Stack spacing={2}>
                <TextField label="Your Name" value={formName}
                  onChange={e => setFormName(e.target.value)} size="small" fullWidth />
                <TextField label="Email Address" type="email" value={formEmail}
                  onChange={e => setFormEmail(e.target.value)} size="small" fullWidth />
                <TextField label="Message" value={formMessage}
                  onChange={e => setFormMessage(e.target.value)}
                  multiline rows={4} fullWidth
                  placeholder="Tell us about your rental needs or questions..." />
                {formError && <Alert severity="error" sx={{ py: 0.5 }}>{formError}</Alert>}
                <Button variant="contained" onClick={sendContactForm} disabled={formSending}
                  sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.2 }}>
                  {formSending ? <CircularProgress size={20} color="inherit" /> : "Send Message"}
                </Button>
                <Button variant="outlined" startIcon={<WhatsAppIcon />} fullWidth
                  onClick={() => window.open(waLink, "_blank")}
                  sx={{ textTransform: "none", borderColor: "#25D366", color: "#25D366",
                    "&:hover": { backgroundColor: "#f0fff4", borderColor: "#25D366" } }}>
                  Or chat on WhatsApp — fastest response
                </Button>
              </Stack>
            )}
          </Grid>
          <Grid item xs={12} md={6}>
            <Typography variant="h6" fontWeight={700} mb={2}>Quick Contact</Typography>
            <Stack spacing={2}>
              <Paper variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
                <Stack direction="row" alignItems="center" spacing={2}>
                  <WhatsAppIcon sx={{ color: "#25D366", fontSize: 28 }} />
                  <Box>
                    <Typography variant="body2" fontWeight={600}>WhatsApp — Fastest Response</Typography>
                    <Typography variant="caption" color="text.secondary">
                      Tap to start a conversation instantly
                    </Typography>
                  </Box>
                  <Button variant="contained" size="small" sx={{ ml: "auto", textTransform: "none",
                    backgroundColor: "#25D366", "&:hover": { backgroundColor: "#1ea855" }, whiteSpace: "nowrap" }}
                    onClick={() => window.open(waLink, "_blank")}>
                    Open Chat
                  </Button>
                </Stack>
              </Paper>
              <Paper variant="outlined" sx={{ p: 2, borderRadius: 2 }}>
                <Stack direction="row" alignItems="center" spacing={2}>
                  <EmailIcon sx={{ color: "primary.main", fontSize: 28 }} />
                  <Box>
                    <Typography variant="body2" fontWeight={600}>Email Support</Typography>
                    <Typography variant="caption" color="text.secondary">{supportEmail}</Typography>
                  </Box>
                  <Button variant="outlined" size="small" sx={{ ml: "auto", textTransform: "none", whiteSpace: "nowrap" }}
                    href={`mailto:${supportEmail}`}>
                    Send Email
                  </Button>
                </Stack>
              </Paper>
              <Box sx={{ p: 2, backgroundColor: "info.50", borderRadius: 2,
                border: "1px solid", borderColor: "info.200" }}>
                <Typography variant="body2" fontWeight={600} color="info.main" mb={0.5}>
                  Booking Questions?
                </Typography>
                <Typography variant="body2" color="text.secondary">
                  For the fastest help with an existing booking, WhatsApp us with your booking ID.
                  We respond within minutes during business hours.
                </Typography>
              </Box>
            </Stack>
          </Grid>
        </Grid>
      </Paper>

      {/* FAQ */}
      <Box mb={4}>
        <Typography variant="h6" fontWeight={700} mb={2}>Frequently Asked Questions</Typography>
        {FAQ_ITEMS.map((item, i) => (
          <Accordion key={i} disableGutters sx={{ borderRadius: "8px !important", mb: 1,
            "&:before": { display: "none" }, border: "1px solid", borderColor: "divider" }}>
            <AccordionSummary expandIcon={<ExpandMoreIcon />}>
              <Typography variant="body2" fontWeight={600}>{item.q}</Typography>
            </AccordionSummary>
            <AccordionDetails>
              <Typography variant="body2" color="text.secondary" lineHeight={1.8}>{item.a}</Typography>
            </AccordionDetails>
          </Accordion>
        ))}
      </Box>

      {/* Bottom CTA */}
      <Paper sx={{ p: 3, borderRadius: 3, textAlign: "center",
        background: "linear-gradient(135deg, #1565C0, #1976d2)", color: "white" }}>
        <Typography variant="h6" fontWeight={700} mb={0.5}>Still have questions?</Typography>
        <Typography variant="body2" sx={{ opacity: 0.85, mb: 2 }}>
          Our team is available 7 days a week. WhatsApp is the fastest way to reach us.
        </Typography>
        <Stack direction="row" spacing={2} justifyContent="center" flexWrap="wrap">
          <Button variant="contained" startIcon={<WhatsAppIcon />}
            onClick={() => window.open(waLink, "_blank")}
            sx={{ textTransform: "none", fontWeight: 700, backgroundColor: "#25D366",
              "&:hover": { backgroundColor: "#1ea855" }, borderRadius: 2 }}>
            WhatsApp Us Now
          </Button>
          <Button variant="outlined" startIcon={<EmailIcon />}
            href={`mailto:${supportEmail}`}
            sx={{ textTransform: "none", fontWeight: 700, borderColor: "white", color: "white",
              "&:hover": { backgroundColor: "rgba(255,255,255,0.1)" }, borderRadius: 2 }}>
            {supportEmail}
          </Button>
        </Stack>
      </Paper>
    </Box>
  );
};

export default ContactPage;
