import React, { useState, useRef, useEffect } from "react";
import {
  Box, Typography, Paper, Stack, TextField, Button,
  Avatar, CircularProgress, Divider, Alert, Chip,
  IconButton, Accordion, AccordionSummary, AccordionDetails,
  Grid, Snackbar
} from "@mui/material";
import SendIcon           from "@mui/icons-material/Send";
import SmartToyIcon       from "@mui/icons-material/SmartToy";
import PersonIcon         from "@mui/icons-material/Person";
import ExpandMoreIcon     from "@mui/icons-material/ExpandMore";
import WhatsAppIcon       from "@mui/icons-material/WhatsApp";
import EmailIcon          from "@mui/icons-material/Email";
import LocationOnIcon     from "@mui/icons-material/LocationOn";
import AccessTimeIcon     from "@mui/icons-material/AccessTime";
import PhoneIcon          from "@mui/icons-material/Phone";
import { useAuth }        from "../auth/AuthContext";
import api                from "../api/client";

const DEFAULT_WHATSAPP = "19047186455";
const DEFAULT_EMAIL    = "support@drivemcr.com";

const SYSTEM_PROMPT = `You are Ask MCR, a friendly customer service assistant for MCR Car Rental based in Prosper, TX.

You help customers with:
- Booking questions (how to book, change dates, cancel)
- Deposit and billing questions (deposits based on risk score: Low=$100, Medium=$200, High=$300 — refunded within 5-7 business days)
- Vehicle availability (fleet: 2024 GMC Yukon Denali $145/day, 2020 Cadillac XT4 $66/day, 2024 Honda Odyssey $85/day)
- Pricing (10% discount 7+ days, 20% discount 30+ days)
- Cancellation policy (48+ hours before: full refund, within 48 hours: up to 50% fee)
- Rideshare eligibility (Uber, Lyft, DoorDash)
- Driver license requirements (min age 21, valid DL required)
- Background check questions

MCR Car Rental is located in Prosper TX, serving DFW area including Frisco, McKinney, Allen.
Website: drivemcr.com
WhatsApp: +1 (904) 718-6455

Keep responses concise and warm. If the customer needs to speak with someone directly, direct them to WhatsApp at +1 (904) 718-6455 or email support@drivemcr.com.`;

type Message = { id: string; role: "user" | "assistant"; content: string; timestamp: Date; };

const FAQ_ITEMS = [
  { q: "How does the security deposit work?", a: "A refundable security deposit is required at booking. The amount is based on your risk profile: Low risk = $100, Medium = $200, High = $300. It is fully refunded within 5–7 business days after the vehicle is returned in good condition." },
  { q: "What is your cancellation policy?", a: "Cancellations made 48+ hours before your pickup time receive a full refund. Cancellations within 48 hours may incur up to a 50% fee. Contact us as early as possible if your plans change." },
  { q: "Can I use the vehicle for Uber, Lyft or DoorDash?", a: "Yes! Several vehicles in our fleet are rideshare-eligible. Look for the 'Rideshare OK' badge on our vehicle listings. These are approved for Uber, Lyft, DoorDash, and other gig platforms." },
  { q: "What are your mileage limits?", a: "Most rentals include 250 miles per day. Excess mileage is charged at a per-mile rate shown on the vehicle listing. Contact us if you need an unlimited mileage plan for long trips." },
  { q: "Do you offer weekly or monthly rates?", a: "Yes — weekly rentals get 10% off the daily rate, and monthly rentals get 20% off. These discounts are applied automatically when you select your dates." },
  { q: "What documents do I need to rent?", a: "You need a valid driver's license (min age 21), proof of insurance or you can select coverage during booking. A background check is run during registration per FCRA guidelines." },
  { q: "Where do I pick up the vehicle?", a: "Pickup is in Prosper, TX. We also offer delivery within a certain radius for an additional fee. Exact pickup location details are provided after booking confirmation." },
  { q: "Can I extend my rental?", a: "Yes, extensions can be requested through your profile or by contacting us via WhatsApp. Extensions are subject to vehicle availability and no conflicting bookings." },
];

const ContactPage: React.FC = () => {
  const { userId } = useAuth();

  // Contact settings from backend
  const [whatsapp, setWhatsapp]     = useState(DEFAULT_WHATSAPP);
  const [supportEmail, setSupportEmail] = useState(DEFAULT_EMAIL);
  const [bizHours, setBizHours]     = useState("Mon-Sat: 8am-8pm, Sun: 10am-6pm");
  const [agentName, setAgentName]   = useState("MCR Support Team");

  useEffect(() => {
    api.get("/api/rental-settings").then(r => {
      if (r.data?.whatsappNumber)   setWhatsapp(r.data.whatsappNumber);
      if (r.data?.supportEmail)     setSupportEmail(r.data.supportEmail);
      if (r.data?.businessHours)    setBizHours(r.data.businessHours);
      if (r.data?.supportAgentName) setAgentName(r.data.supportAgentName);
    }).catch(() => {});
  }, []);

  // Contact form state
  const [formName, setFormName]       = useState("");
  const [formEmail, setFormEmail]     = useState("");
  const [formMessage, setFormMessage] = useState("");
  const [formSending, setFormSending] = useState(false);
  const [formSent, setFormSent]       = useState(false);
  const [formError, setFormError]     = useState<string | null>(null);

  // Chat state
  const [messages, setMessages]   = useState<Message[]>([{
    id: "welcome", role: "assistant",
    content: "Hi! I'm Ask MCR, your MCR Car Rental assistant. I can help with bookings, pricing, deposits, and more. What can I help you with today?",
    timestamp: new Date(),
  }]);
  const [input, setInput]         = useState("");
  const [chatLoading, setChatLoading] = useState(false);
  const [chatError, setChatError] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, chatLoading]);

  const sendContactForm = async () => {
    if (!formName.trim() || !formEmail.trim() || !formMessage.trim()) {
      setFormError("Please fill in all fields.");
      return;
    }
    setFormSending(true); setFormError(null);
    try {
      // Send via booking service support email endpoint
      await api.post("/api/auth/support/contact", {
        name: formName, email: formEmail, message: formMessage
      });
      setFormSent(true);
      setFormName(""); setFormEmail(""); setFormMessage("");
    } catch {
      // Fallback — open mailto
      window.location.href = `mailto:${supportEmail}?subject=MCR Car Rental Inquiry from ${formName}&body=${encodeURIComponent(formMessage)}`;
      setFormSent(true);
    } finally { setFormSending(false); }
  };

  const sendChatMessage = async () => {
    if (!input.trim() || chatLoading) return;
    const userMsg: Message = { id: Date.now().toString(), role: "user", content: input.trim(), timestamp: new Date() };
    setMessages(prev => [...prev, userMsg]);
    setInput(""); setChatLoading(true); setChatError(null);

    try {
      const history = [...messages, userMsg]
        .filter(m => m.role === "user" || m.role === "assistant")
        .map(m => ({ role: m.role, content: m.content }));

      const response = await fetch("https://api.anthropic.com/v1/messages", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          model: "claude-sonnet-4-20250514",
          max_tokens: 600,
          system: SYSTEM_PROMPT,
          messages: history,
        }),
      });

      if (!response.ok) throw new Error("API error");
      const data = await response.json();
      const text = data.content?.[0]?.text || "Sorry, I couldn't process that. Please try again or contact us on WhatsApp.";
      setMessages(prev => [...prev, { id: (Date.now()+1).toString(), role: "assistant", content: text, timestamp: new Date() }]);
    } catch {
      setChatError("Chat unavailable. Please reach us on WhatsApp or email below.");
    } finally { setChatLoading(false); }
  };

  return (
    <Box maxWidth={1000} mx="auto">
      {/* Hero */}
      <Box sx={{ textAlign: "center", mb: 5 }}>
        <Typography variant="h4" fontWeight={700} mb={1}>Contact MCR Car Rental</Typography>
        <Typography variant="body1" color="text.secondary">
          We're here to help. Reach us by WhatsApp, email, or use the form below.
        </Typography>
      </Box>

      <Grid container spacing={3} mb={4}>
        {/* WhatsApp */}
        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%",
            border: "2px solid #25D366", cursor: "pointer",
            "&:hover": { backgroundColor: "#f0fff4" } }}
            onClick={() => window.open(`https://wa.me/${whatsapp}?text=Hi! I have a question about MCR Car Rental.`, "_blank")}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "#25D366",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <WhatsAppIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>WhatsApp</Typography>
            <Typography variant="body2" color="text.secondary" mb={1.5}>Fastest response</Typography>
            <Button variant="contained" size="small" fullWidth
              sx={{ textTransform: "none", backgroundColor: "#25D366",
                "&:hover": { backgroundColor: "#1ea855" } }}
              onClick={e => { e.stopPropagation(); window.open(`https://wa.me/${whatsapp}?text=Hi! I have a question about MCR Car Rental.`, "_blank"); }}>
              Chat on WhatsApp
            </Button>
          </Paper>
        </Grid>

        {/* Email */}
        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%" }}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "primary.main",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <EmailIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Email</Typography>
            <Typography variant="body2" color="text.secondary" mb={1.5}>Reply within 24hrs</Typography>
            <Button variant="outlined" size="small" fullWidth
              sx={{ textTransform: "none" }}
              href={`mailto:${supportEmail}`}>
              {supportEmail}
            </Button>
          </Paper>
        </Grid>

        {/* Location */}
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

        {/* Hours */}
        <Grid item xs={12} sm={6} md={3}>
          <Paper sx={{ p: 2.5, borderRadius: 3, textAlign: "center", height: "100%" }}>
            <Box sx={{ width: 48, height: 48, borderRadius: "50%", backgroundColor: "warning.main",
              display: "flex", alignItems: "center", justifyContent: "center", mx: "auto", mb: 1.5 }}>
              <AccessTimeIcon sx={{ color: "white", fontSize: 26 }} />
            </Box>
            <Typography variant="subtitle1" fontWeight={700} mb={0.5}>Hours</Typography>
            <Typography variant="body2" color="text.secondary">Mon–Sat: 8am – 8pm</Typography>
            <Typography variant="body2" color="text.secondary">Sunday: 10am – 6pm</Typography>
            <Typography variant="caption" color="success.main" display="block" mt={1} fontWeight={600}>
              Online booking 24/7
            </Typography>
          </Paper>
        </Grid>
      </Grid>

      <Grid container spacing={3} mb={4}>
        {/* Contact Form */}
        <Grid item xs={12} md={6}>
          <Paper sx={{ p: 3, borderRadius: 3, height: "100%" }}>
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
                  placeholder="Tell us about your rental needs, questions, or how we can help..." />
                {formError && <Alert severity="error" sx={{ py: 0.5 }}>{formError}</Alert>}
                <Button variant="contained" onClick={sendContactForm}
                  disabled={formSending}
                  sx={{ textTransform: "none", fontWeight: 700, borderRadius: 2, py: 1.2 }}>
                  {formSending ? <CircularProgress size={20} color="inherit" /> : "Send Message"}
                </Button>
                <Button variant="outlined" startIcon={<WhatsAppIcon />} fullWidth
                  onClick={() => window.open(`https://wa.me/${whatsapp}?text=Hi! I have a question about MCR Car Rental.`, "_blank")}
                  sx={{ textTransform: "none", borderColor: "#25D366", color: "#25D366",
                    "&:hover": { backgroundColor: "#f0fff4", borderColor: "#25D366" } }}>
                  Or chat on WhatsApp — fastest response
                </Button>
              </Stack>
            )}
          </Paper>
        </Grid>

        {/* AI Chat */}
        <Grid item xs={12} md={6}>
          <Paper sx={{ borderRadius: 3, overflow: "hidden", border: "1px solid",
            borderColor: "divider", display: "flex", flexDirection: "column", height: 460 }}>
            {/* Chat header */}
            <Stack direction="row" alignItems="center" spacing={1.5} px={2} py={1.5}
              sx={{ borderBottom: "1px solid", borderColor: "divider", backgroundColor: "grey.50" }}>
              <Avatar sx={{ bgcolor: "primary.main", width: 36, height: 36 }}>
                <SmartToyIcon sx={{ fontSize: 20 }} />
              </Avatar>
              <Box>
                <Typography variant="subtitle2" fontWeight={700}>Ask MCR</Typography>
                <Stack direction="row" alignItems="center" spacing={0.5}>
                  <Box sx={{ width: 7, height: 7, borderRadius: "50%", backgroundColor: "success.main" }} />
                  <Typography variant="caption" color="text.secondary">AI Assistant · Replies instantly</Typography>
                </Stack>
              </Box>
            </Stack>

            {/* Quick chips */}
            <Stack direction="row" spacing={0.5} flexWrap="wrap" px={1.5} pt={1} pb={0.5}>
              {["Deposit info", "Cancel booking", "Vehicle availability", "Rideshare OK?"].map(t => (
                <Chip key={t} label={t} size="small" variant="outlined" clickable
                  onClick={() => setInput(t)} sx={{ mb: 0.5, fontSize: "0.7rem" }} />
              ))}
            </Stack>

            {/* Messages */}
            <Box sx={{ flex: 1, overflowY: "auto", px: 2, py: 1 }}>
              <Stack spacing={1.5}>
                {messages.map(msg => (
                  <Stack key={msg.id} direction="row" spacing={1}
                    alignItems="flex-start"
                    justifyContent={msg.role === "user" ? "flex-end" : "flex-start"}>
                    {msg.role === "assistant" && (
                      <Avatar sx={{ bgcolor: "primary.main", width: 28, height: 28, mt: 0.25 }}>
                        <SmartToyIcon sx={{ fontSize: 16 }} />
                      </Avatar>
                    )}
                    <Box sx={{
                      maxWidth: "78%", px: 1.5, py: 1, fontSize: 13,
                      borderRadius: msg.role === "user" ? "12px 12px 2px 12px" : "12px 12px 12px 2px",
                      backgroundColor: msg.role === "user" ? "primary.main" : "grey.100",
                      color: msg.role === "user" ? "white" : "text.primary",
                    }}>
                      {msg.content.split("\n").map((line, i) => (
                        <Typography key={i} variant="body2" sx={{ fontSize: 13, lineHeight: 1.6 }}>{line}</Typography>
                      ))}
                    </Box>
                    {msg.role === "user" && (
                      <Avatar sx={{ bgcolor: "grey.400", width: 28, height: 28, mt: 0.25 }}>
                        <PersonIcon sx={{ fontSize: 16 }} />
                      </Avatar>
                    )}
                  </Stack>
                ))}
                {chatLoading && (
                  <Stack direction="row" spacing={1} alignItems="center">
                    <Avatar sx={{ bgcolor: "primary.main", width: 28, height: 28 }}>
                      <SmartToyIcon sx={{ fontSize: 16 }} />
                    </Avatar>
                    <Box sx={{ px: 1.5, py: 1, borderRadius: "12px 12px 12px 2px", backgroundColor: "grey.100" }}>
                      <Stack direction="row" spacing={0.5} alignItems="center">
                        <CircularProgress size={10} />
                        <Typography variant="caption" color="text.secondary">Typing...</Typography>
                      </Stack>
                    </Box>
                  </Stack>
                )}
                {chatError && (
                  <Alert severity="warning" sx={{ py: 0.5, fontSize: 12 }}>
                    {chatError}
                    <Button size="small" sx={{ ml: 1, textTransform: "none", fontSize: 12 }}
                      onClick={() => window.open(`https://wa.me/${whatsapp}`, "_blank")}>
                      WhatsApp us
                    </Button>
                  </Alert>
                )}
                <div ref={bottomRef} />
              </Stack>
            </Box>

            <Divider />
            <Box sx={{ p: 1.5 }}>
              <Stack direction="row" spacing={1} alignItems="flex-end">
                <TextField fullWidth multiline maxRows={2} size="small"
                  placeholder="Type your question..."
                  value={input} onChange={e => setInput(e.target.value)}
                  disabled={chatLoading}
                  onKeyDown={e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); sendChatMessage(); } }}
                  sx={{ "& .MuiOutlinedInput-root": { borderRadius: 2, fontSize: 13 } }} />
                <IconButton color="primary" onClick={sendChatMessage}
                  disabled={chatLoading || !input.trim()}
                  sx={{ bgcolor: "primary.main", color: "white", width: 36, height: 36,
                    "&:hover": { bgcolor: "primary.dark" },
                    "&:disabled": { bgcolor: "grey.300" } }}>
                  <SendIcon sx={{ fontSize: 16 }} />
                </IconButton>
              </Stack>
            </Box>
          </Paper>
        </Grid>
      </Grid>

      {/* FAQ */}
      <Box mb={4}>
        <Typography variant="h6" fontWeight={700} mb={2}>Frequently Asked Questions</Typography>
        {FAQ_ITEMS.map((item, i) => (
          <Accordion key={i} sx={{ borderRadius: "8px !important", mb: 1,
            "&:before": { display: "none" },
            border: "1px solid", borderColor: "divider" }} disableGutters>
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
            onClick={() => window.open(`https://wa.me/${whatsapp}?text=Hi! I have a question about MCR Car Rental.`, "_blank")}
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
