import React from "react";
import { AppBar, Toolbar, Typography, Button, Container, Box,
  IconButton, Badge, Popover, List, ListItem, ListItemText,
  ListItemButton, Divider, CircularProgress,
  ToggleButton, ToggleButtonGroup } from "@mui/material";
import NotificationsIcon from "@mui/icons-material/Notifications";
import { useAuth } from "../auth/AuthContext";
import { Link as RouterLink, useNavigate, useLocation } from "react-router-dom";
import { useState, useEffect, useCallback } from "react";
import api from "../api/client";
import Footer from "../components/Footer";

type Props = {
  children: React.ReactNode;
  onLogout?: () => void;
  isAuthenticated: boolean;
  centered?: boolean;
};

const MainLayout: React.FC<Props> = ({ children, onLogout, isAuthenticated, centered = false }) => {
  const { roles } = useAuth();
  const isAdmin = roles?.includes("ADMIN");
  const [hostStatus, setHostStatus] = useState<string|null>(null);
  const [notifAnchor, setNotifAnchor]   = useState<null | HTMLElement>(null);
  const [notifications, setNotifications] = useState<any[]>([]);
  const [notifLoading, setNotifLoading]   = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const [view, setView] = useState<"renter" | "host">(() => {
    try { return localStorage.getItem("mcr_view") === "host" ? "host" : "renter"; } catch { return "renter"; }
  });
  const isHostApproved = hostStatus === "APPROVED";
  const activeView = isHostApproved ? view : "renter";
  const switchView = (v: "renter" | "host" | null) => {
    if (!v) return;
    setView(v);
    try { localStorage.setItem("mcr_view", v); } catch {}
    navigate(v === "host" ? "/host/dashboard" : "/");
  };
  useEffect(() => {
    if (location.pathname.startsWith("/host")) setView("host");
  }, [location.pathname]);

  useEffect(() => {
    if (!isAuthenticated) { setHostStatus(null); return; }
    // Host status check — endpoint may not exist, fail silently
    api.get("/api/auth/hosts/me")
      .then(r => setHostStatus(r.data?.status ?? null))
      .catch(() => setHostStatus(null));
  }, [isAuthenticated]);

  const fetchNotifications = useCallback(async () => {
    if (!isAuthenticated) return;
    setNotifLoading(true);
    try {
      const r = await api.get("/api/bookings/notifications");
      setNotifications(Array.isArray(r.data) ? r.data : []);
    } catch { setNotifications([]); }
    finally { setNotifLoading(false); }
  }, [isAuthenticated]);

  useEffect(() => {
    fetchNotifications();
    const interval = setInterval(fetchNotifications, 60000);
    return () => clearInterval(interval);
  }, [fetchNotifications]);

  const unreadCount = notifications.filter((n: any) => !n.read).length;

  return (
    <Box sx={{ display: "flex", flexDirection: "column", minHeight: "100vh" }}>
      <AppBar position="static" color="primary">
        <Toolbar>
          <Typography variant="h6" sx={{ flexGrow: 1 }}>
            MCR Car Rental
          </Typography>
          {activeView === "host" ? (
            <Button color="inherit" component={RouterLink} to="/host/dashboard">
              Host dashboard
            </Button>
          ) : (
            <>
              <Button color="inherit" component={RouterLink} to="/">
                Home
              </Button>
              <Button color="inherit" component={RouterLink} to="/vehicles">
                Browse cars
              </Button>
              {hostStatus === "PENDING" ? (
                <Button color="inherit" disabled sx={{ opacity: 0.8 }}>
                  Host application pending
                </Button>
              ) : hostStatus === null ? (
                <Button color="inherit" component={RouterLink} to="/become-a-host">
                  List your car
                </Button>
              ) : null}
            </>
          )}
          {isAuthenticated && isHostApproved && (
            <ToggleButtonGroup exclusive size="small" value={activeView}
              onChange={(_e, v) => switchView(v)} aria-label="Switch view"
              sx={{ mx: 1, "& .MuiToggleButton-root": { color: "#fff", borderColor: "rgba(255,255,255,.5)", textTransform: "none", px: 1.5, py: 0.25 },
                    "& .Mui-selected": { backgroundColor: "rgba(255,255,255,.28) !important", fontWeight: 700 } }}>
              <ToggleButton value="renter">Renter</ToggleButton>
              <ToggleButton value="host">Host</ToggleButton>
            </ToggleButtonGroup>
          )}


          {isAdmin && (
            <Button color="inherit" component={RouterLink} to="/admin">
              Admin
            </Button>
          )}
          {isAuthenticated && (
            <Button color="inherit" component={RouterLink} to="/profile">
              Profile
            </Button>
          )}
          {!isAuthenticated && (
            <>
              <Button color="inherit" component={RouterLink} to="/login">
                Login
              </Button>
              <Button color="inherit" component={RouterLink} to="/register">
                Register
              </Button>
            </>
          )}
          {isAuthenticated && (
            <>
              <IconButton color="inherit" onClick={e => { setNotifAnchor(e.currentTarget); fetchNotifications(); }}
                aria-label="Notifications">
                <Badge badgeContent={unreadCount} color="error" max={9}>
                  <NotificationsIcon />
                </Badge>
              </IconButton>
              <Popover open={Boolean(notifAnchor)} anchorEl={notifAnchor}
                onClose={() => setNotifAnchor(null)}
                anchorOrigin={{ vertical: "bottom", horizontal: "right" }}
                transformOrigin={{ vertical: "top", horizontal: "right" }}>
                <Box sx={{ width: 320, maxHeight: 400, overflow: "auto" }}>
                  <Box sx={{ p: 2, borderBottom: "1px solid", borderColor: "divider",
                    display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                    <Typography variant="subtitle2" fontWeight={700}>Notifications</Typography>
                    {unreadCount > 0 && (
                      <Button size="small" sx={{ textTransform: "none", fontSize: "0.75rem" }}
                        onClick={async () => {
                          await api.post("/api/bookings/notifications/read-all").catch(() => {});
                          fetchNotifications();
                        }}>
                        Mark all read
                      </Button>
                    )}
                  </Box>
                  {notifLoading ? (
                    <Box display="flex" justifyContent="center" p={3}>
                      <CircularProgress size={24} />
                    </Box>
                  ) : notifications.length === 0 ? (
                    <Box p={3} textAlign="center">
                      <Typography variant="body2" color="text.secondary">No notifications</Typography>
                    </Box>
                  ) : (
                    <List dense disablePadding>
                      {notifications.map((n: any, i: number) => (
                        <React.Fragment key={n.id || i}>
                          <ListItemButton
                            sx={{ backgroundColor: n.read ? "transparent" : "action.hover" }}
                            onClick={async () => {
                              if (!n.read) {
                                await api.patch(`/api/bookings/notifications/${n.id}/read`).catch(() => {});
                                fetchNotifications();
                              }
                              setNotifAnchor(null);
                              if (n.bookingId) {
                                navigate(isAdmin
                                  ? `/admin/bookings/${n.bookingId}`
                                  : `/bookings/${n.bookingId}/audit`);
                              }
                            }}>
                            <ListItemText
                              primary={<Typography variant="body2" fontWeight={n.read ? 400 : 700}>{n.title}</Typography>}
                              secondary={<Typography variant="caption" color="text.secondary">
                                {n.body} · {n.createdAt ? new Date(n.createdAt).toLocaleString([], { month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" }) : ""}
                              </Typography>}
                            />
                            {!n.read && <Box sx={{ width: 8, height: 8, borderRadius: "50%", backgroundColor: "primary.main", flexShrink: 0, ml: 1 }} />}
                          </ListItemButton>
                          {i < notifications.length - 1 && <Divider />}
                        </React.Fragment>
                      ))}
                    </List>
                  )}
                </Box>
              </Popover>
            </>
          )}
          {isAuthenticated && (
            <Button color="inherit" onClick={onLogout}>
              Logout
            </Button>
          )}
        </Toolbar>
      </AppBar>

      <Box sx={{ flex: 1 }}>
        {centered ? (
          <Box sx={{
            display: "flex",
            justifyContent: "center",
            alignItems: "center",
            minHeight: "calc(100vh - 64px - 100px)",
            px: 2,
            backgroundColor: "#f5f5f5",
          }}>
            {children}
          </Box>
        ) : (
          <Box sx={{ py: 4 }}>
            <Container maxWidth="lg">{children}</Container>
          </Box>
        )}
      </Box>

      <Footer />
    </Box>

  );
};

export default MainLayout;