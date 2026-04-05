import React, { useState, useRef, useEffect } from "react";
import {
  Box, Typography, Paper, Stack, TextField, Button,
  Avatar, CircularProgress, Divider, Alert, Chip,
  IconButton, Fade, Badge
} from "@mui/material";
import SendIcon from "@mui/icons-material/Send";
import SmartToyIcon from "@mui/icons-material/SmartToy";
import PersonIcon from "@mui/icons-material/Person";
import SupportAgentIcon from "@mui/icons-material/SupportAgent";
import ArrowForwardIcon from "@mui/icons-material/ArrowForward";
import { useAuth } from "../auth/AuthContext";

// ─── Tawk.to config ─────────────────────────────────────────────────────────
// Replace these with your actual Tawk.to Property ID and Widget ID
// Found at: Tawk.to Dashboard → Administration → Chat Widget
const TAWK_PROPERTY_ID = import.meta.env.VITE_TAWK_PROPERTY_ID || "YOUR_PROPERTY_ID";
const TAWK_WIDGET_ID   = import.meta.env.VITE_TAWK_WIDGET_ID   || "YOUR_WIDGET_ID";

declare global {
  interface Window {
    Tawk_API?: {
      maximize: () => void;
      minimize: () => void;
      hideWidget: () => void;
      showWidget: () => void;
      setAttributes: (attrs: Record<string, string>, callback?: (err: any) => void) => void;
      addEvent: (event: string, metadata: Record<string, string>, callback?: (err: any) => void) => void;
      onLoad: () => void;
      onStatusChange: (status: string) => void;
    };
    Tawk_LoadStart?: Date;
  }
}

type Message = {
  id: string;
  role: "user" | "assistant" | "agent" | "system";
  content: string;
  timestamp: Date;
};

const SYSTEM_PROMPT = `You are Ask MCR, a friendly and knowledgeable customer service assistant for MCR Car Rental.

You help customers with:
- General questions about renting a car (process, requirements, eligibility)
- Booking help and modifications (how to book, change dates, cancel)
- Billing and deposit questions (how deposits work, refund timelines, pricing)
- Vehicle availability and fleet information
- Account and registration questions (background checks, risk scores, verification)

MCR Car Rental details:
- Security deposits based on risk score: Low=$100, Medium=$200, High=$300
- Deposits refunded within 5-10 business days after vehicle return
- Discounts: 10% for 7+ days, 20% for 30+ days
- Cancellations 48+ hours before rental: full refund. Within 48 hours: up to 50% fee
- Background checks run during registration per FCRA guidelines

Keep responses concise, warm and helpful. If the customer has a complex issue you cannot resolve, ask if they would like to connect with a live agent. Never make up booking IDs, prices, or specific data you don't have.`;

const ContactPage: React.FC = () => {
  const { userId, accessToken } = useAuth();

  const [messages, setMessages]         = useState<Message[]>([{
    id: "welcome",
    role: "assistant",
    content: "Hi! I'm **Ask MCR**, your MCR Car Rental assistant 🚗\n\nI can help you with bookings, billing, vehicle availability, deposits, and more. What can I help you with today?",
    timestamp: new Date(),
  }]);
  const [input, setInput]               = useState("");
  const [loading, setLoading]           = useState(false);
  const [error, setError]               = useState<string | null>(null);
  const [agentMode, setAgentMode]       = useState(false);
  const [tawkReady, setTawkReady]       = useState(false);
  const [agentOnline, setAgentOnline]   = useState(false);
  const [connecting, setConnecting]     = useState(false);

  const bottomRef = useRef<HTMLDivElement>(null);

  // ── Load Tawk.to script ──
  useEffect(() => {
    if (document.getElementById("tawk-script")) return;

    window.Tawk_API = window.Tawk_API || {} as any;
    window.Tawk_LoadStart = new Date();

    const script = document.createElement("script");
    script.id = "tawk-script";
    script.async = true;
    script.src = `https://embed.tawk.to/${TAWK_PROPERTY_ID}/${TAWK_WIDGET_ID}`;
    script.charset = "UTF-8";
    script.setAttribute("crossorigin", "*");
    document.head.appendChild(script);

    // Hide the default Tawk widget bubble — we control it ourselves
    const style = document.createElement("style");
    style.innerHTML = `#tawkchat-container { display: none !important; }`;
    document.head.appendChild(style);

    // Wait for Tawk to be ready
    const checkReady = setInterval(() => {
      if (window.Tawk_API?.maximize) {
        setTawkReady(true);
        clearInterval(checkReady);

        // Check agent availability
        if (window.Tawk_API?.onStatusChange) {
          window.Tawk_API.onStatusChange = (status: string) => {
            setAgentOnline(status === "online");
          };
        }

        // Hide default widget
        window.Tawk_API?.hideWidget?.();
      }
    }, 500);

    return () => clearInterval(checkReady);
  }, []);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, loading]);

  // ── Connect to live agent ──
  const connectToAgent = async () => {
    setConnecting(true);

    // Pass conversation context to Tawk agent
    const summary = messages
      .filter(m => m.role !== "system")
      .slice(-10) // last 10 messages for context
      .map(m => `${m.role === "user" ? "Customer" : "Ask MCR"}: ${m.content}`)
      .join("\n");

    try {
      // Set visitor attributes so agent sees context
      window.Tawk_API?.setAttributes?.({
        userId:      userId ?? "guest",
        chatSummary: summary.slice(0, 500), // Tawk has attribute limits
      });

      // Send pre-chat context as a message to the agent
      window.Tawk_API?.addEvent?.("chat_escalated", {
        reason: "Customer requested live agent",
        summary: summary.slice(0, 200),
      });
    } catch {
      // Continue even if attribute setting fails
    }

    // Add system message to chat window
    setMessages(prev => [...prev, {
      id: Date.now().toString(),
      role: "system",
      content: "🔄 Connecting you to a live agent... Please hold on.",
      timestamp: new Date(),
    }]);

    // Short delay then open Tawk
    setTimeout(() => {
      window.Tawk_API?.showWidget?.();
      window.Tawk_API?.maximize?.();
      setAgentMode(true);
      setConnecting(false);

      setMessages(prev => [...prev, {
        id: (Date.now() + 1).toString(),
        role: "agent",
        content: agentOnline
          ? "✅ You're now connected with a live MCR support agent. They can see your conversation history. How can they help you?"
          : "⏳ Our agents are currently offline. A message has been sent and an agent will respond as soon as they're available. You can continue chatting here in the meantime.",
        timestamp: new Date(),
      }]);
    }, 1500);
  };

  // ── Send AI message ──
  const sendMessage = async () => {
    if (!input.trim() || loading) return;

    const userMsg: Message = {
      id: Date.now().toString(),
      role: "user",
      content: input.trim(),
      timestamp: new Date(),
    };

    setMessages(prev => [...prev, userMsg]);
    setInput("");

    // If in agent mode, Tawk handles the conversation
    if (agentMode) {
      // Message already visible in chat; Tawk widget is open
      return;
    }

    setLoading(true);
    setError(null);

    try {
      const history = [...messages, userMsg]
        .filter(m => m.role === "user" || m.role === "assistant")
        .map(m => ({ role: m.role as "user" | "assistant", content: m.content }));

      const response = await fetch("https://api.anthropic.com/v1/messages", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          model:      "claude-sonnet-4-20250514",
          max_tokens: 1000,
          system:     SYSTEM_PROMPT,
          messages:   history,
        }),
      });

      const data = await response.json();
      const text = data.content?.[0]?.text || "I'm sorry, I couldn't process that. Please try again.";

      setMessages(prev => [...prev, {
        id: (Date.now() + 1).toString(),
        role: "assistant",
        content: text,
        timestamp: new Date(),
      }]);

      // Auto-suggest escalation if AI recommends a live agent
      if (
        text.toLowerCase().includes("live agent") ||
        text.toLowerCase().includes("human agent") ||
        text.toLowerCase().includes("connect you with")
      ) {
        setTimeout(() => {
          setMessages(prev => [...prev, {
            id: (Date.now() + 2).toString(),
            role: "system",
            content: "💬 Would you like to connect with a live agent right now?",
            timestamp: new Date(),
          }]);
        }, 600);
      }
    } catch {
      setError("Failed to get a response. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      sendMessage();
    }
  };

  const renderContent = (text: string) =>
    text.split("\n").map((line, i) => (
      <Typography key={i} variant="body2" sx={{ lineHeight: 1.7 }}>
        {line.split(/\*\*(.*?)\*\*/g).map((part, j) =>
          j % 2 === 1 ? <strong key={j}>{part}</strong> : part
        )}
      </Typography>
    ));

  const avatarForRole = (role: string) => {
    if (role === "user")      return { bg: "primary.main",  icon: <PersonIcon sx={{ fontSize: 18 }} /> };
    if (role === "agent")     return { bg: "success.main",  icon: <SupportAgentIcon sx={{ fontSize: 18 }} /> };
    return                           { bg: "primary.main",  icon: <SmartToyIcon sx={{ fontSize: 18 }} /> };
  };

  return (
    <Box maxWidth={780} mx="auto">
      {/* Header */}
      <Stack direction="row" alignItems="center" spacing={1.5} mb={2}>
        <Badge
          overlap="circular"
          anchorOrigin={{ vertical: "bottom", horizontal: "right" }}
          badgeContent={
            <Box sx={{
              width: 12, height: 12, borderRadius: "50%",
              backgroundColor: agentMode ? "success.main" : "primary.main",
              border: "2px solid white",
            }} />
          }
        >
          <Avatar sx={{ bgcolor: agentMode ? "success.main" : "primary.main", width: 48, height: 48 }}>
            {agentMode ? <SupportAgentIcon /> : <SmartToyIcon />}
          </Avatar>
        </Badge>
        <Box>
          <Typography variant="h5" fontWeight={700}>
            {agentMode ? "MCR Live Support" : "Ask MCR"}
          </Typography>
          <Stack direction="row" alignItems="center" spacing={0.5}>
            <Box sx={{
              width: 8, height: 8, borderRadius: "50%",
              backgroundColor: agentMode
                ? (agentOnline ? "success.main" : "warning.main")
                : "success.main",
            }} />
            <Typography variant="caption" color="text.secondary">
              {agentMode
                ? (agentOnline ? "Live agent connected" : "Agent will respond soon")
                : "AI Assistant · Replies instantly"}
            </Typography>
          </Stack>
        </Box>

        {/* Connect to agent button — only show when not yet in agent mode */}
        {!agentMode && (
          <Button
            variant="outlined"
            size="small"
            startIcon={connecting ? <CircularProgress size={14} /> : <SupportAgentIcon />}
            onClick={connectToAgent}
            disabled={connecting || !tawkReady}
            sx={{ ml: "auto", textTransform: "none", borderRadius: 2 }}
          >
            {connecting ? "Connecting..." : "Live Agent"}
          </Button>
        )}

        {agentMode && (
          <Chip
            icon={<SupportAgentIcon />}
            label={agentOnline ? "Agent Online" : "Agent will reply soon"}
            color={agentOnline ? "success" : "warning"}
            size="small"
            sx={{ ml: "auto", fontWeight: 600 }}
          />
        )}
      </Stack>

      {/* Quick topics — only show in AI mode */}
      {!agentMode && (
        <Stack direction="row" spacing={1} flexWrap="wrap" mb={2}>
          {["How do deposits work?", "Cancel a booking", "Vehicle availability", "Background check info"].map(t => (
            <Chip
              key={t}
              label={t}
              size="small"
              variant="outlined"
              clickable
              onClick={() => setInput(t)}
              sx={{ mb: 0.5 }}
            />
          ))}
        </Stack>
      )}

      {/* Chat window */}
      <Paper sx={{
        borderRadius: 3,
        overflow: "hidden",
        border: "1px solid",
        borderColor: agentMode ? "success.light" : "divider",
        display: "flex",
        flexDirection: "column",
        height: 520,
        transition: "border-color 0.3s",
      }}>
        {/* Messages */}
        <Box sx={{ flex: 1, overflowY: "auto", p: 2 }}>
          <Stack spacing={2}>
            {messages.map(msg => {
              const isUser   = msg.role === "user";
              const isSystem = msg.role === "system";
              const av       = avatarForRole(msg.role);

              if (isSystem) {
                return (
                  <Fade in key={msg.id}>
                    <Box textAlign="center">
                      <Typography
                        variant="caption"
                        sx={{
                          px: 2, py: 0.75, borderRadius: 3,
                          backgroundColor: "grey.100",
                          color: "text.secondary",
                          display: "inline-block",
                        }}
                      >
                        {msg.content}
                      </Typography>
                      {/* Show connect button under escalation prompt */}
                      {msg.content.includes("Would you like to connect") && !agentMode && (
                        <Box mt={1}>
                          <Button
                            variant="contained"
                            size="small"
                            endIcon={<ArrowForwardIcon />}
                            onClick={connectToAgent}
                            disabled={connecting || !tawkReady}
                            sx={{ textTransform: "none", fontWeight: 600, borderRadius: 2 }}
                          >
                            {connecting ? "Connecting..." : "Yes, connect me now"}
                          </Button>
                        </Box>
                      )}
                    </Box>
                  </Fade>
                );
              }

              return (
                <Fade in key={msg.id}>
                  <Stack
                    direction="row"
                    spacing={1.5}
                    alignItems="flex-start"
                    justifyContent={isUser ? "flex-end" : "flex-start"}
                  >
                    {!isUser && (
                      <Avatar sx={{ bgcolor: av.bg, width: 32, height: 32, mt: 0.5 }}>
                        {av.icon}
                      </Avatar>
                    )}
                    <Box sx={{
                      maxWidth: "75%",
                      p: 1.5,
                      borderRadius: isUser ? "16px 16px 4px 16px" : "16px 16px 16px 4px",
                      backgroundColor: isUser ? "primary.main" : msg.role === "agent" ? "success.50" : "grey.100",
                      color: isUser ? "white" : "text.primary",
                      border: msg.role === "agent" ? "1px solid" : "none",
                      borderColor: "success.light",
                    }}>
                      {msg.role === "agent" && (
                        <Typography variant="caption" color="success.main" fontWeight={700} display="block" mb={0.5}>
                          MCR Support Agent
                        </Typography>
                      )}
                      {renderContent(msg.content)}
                      <Typography variant="caption" sx={{ display: "block", mt: 0.5, opacity: 0.6, textAlign: isUser ? "right" : "left" }}>
                        {msg.timestamp.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}
                      </Typography>
                    </Box>
                    {isUser && (
                      <Avatar sx={{ bgcolor: "grey.400", width: 32, height: 32, mt: 0.5 }}>
                        <PersonIcon sx={{ fontSize: 18 }} />
                      </Avatar>
                    )}
                  </Stack>
                </Fade>
              );
            })}

            {loading && (
              <Stack direction="row" spacing={1.5} alignItems="center">
                <Avatar sx={{ bgcolor: "primary.main", width: 32, height: 32 }}>
                  <SmartToyIcon sx={{ fontSize: 18 }} />
                </Avatar>
                <Box sx={{ p: 1.5, borderRadius: "16px 16px 16px 4px", backgroundColor: "grey.100" }}>
                  <Stack direction="row" spacing={0.5} alignItems="center">
                    <CircularProgress size={12} />
                    <Typography variant="caption" color="text.secondary">Ask MCR is typing...</Typography>
                  </Stack>
                </Box>
              </Stack>
            )}

            {error && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}
            <div ref={bottomRef} />
          </Stack>
        </Box>

        <Divider />

        {/* Input */}
        <Box sx={{ p: 2, backgroundColor: "white" }}>
          {agentMode && (
            <Alert severity="success" sx={{ mb: 1, py: 0.5 }} icon={<SupportAgentIcon fontSize="small" />}>
              You're connected with a live agent. Use the chat widget to continue.
            </Alert>
          )}
          <Stack direction="row" spacing={1} alignItems="flex-end">
            <TextField
              fullWidth
              multiline
              maxRows={3}
              placeholder={agentMode ? "Agent chat is open in the widget..." : "Type your message..."}
              value={input}
              onChange={e => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              disabled={loading || agentMode}
              size="small"
              sx={{ "& .MuiOutlinedInput-root": { borderRadius: 3 } }}
            />
            <IconButton
              color="primary"
              onClick={sendMessage}
              disabled={loading || !input.trim() || agentMode}
              sx={{
                bgcolor: "primary.main", color: "white",
                "&:hover": { bgcolor: "primary.dark" },
                "&:disabled": { bgcolor: "grey.300" },
              }}
            >
              <SendIcon fontSize="small" />
            </IconButton>
          </Stack>
          {!agentMode && (
            <Typography variant="caption" color="text.secondary" sx={{ mt: 0.5, display: "block" }}>
              Press Enter to send · Shift+Enter for new line
            </Typography>
          )}
        </Box>
      </Paper>
    </Box>
  );
};

export default ContactPage;