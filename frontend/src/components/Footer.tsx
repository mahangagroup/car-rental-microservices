import React from "react";
import { Box, Typography, Stack, Link, Divider, Chip } from "@mui/material";
import { Link as RouterLink } from "react-router-dom";
import SmartToyIcon from "@mui/icons-material/SmartToy";

const Footer: React.FC = () => {
  const year = new Date().getFullYear();

  return (
    <Box
      component="footer"
      sx={{
        mt: "auto",
        py: 3,
        px: 4,
        backgroundColor: "#1a1a2e",
        color: "rgba(255,255,255,0.7)",
      }}
    >
      <Stack
        direction={{ xs: "column", sm: "row" }}
        justifyContent="space-between"
        alignItems={{ xs: "center", sm: "flex-start" }}
        spacing={2}
        mb={2}
      >
        {/* Brand */}
        <Box>
          <Typography variant="subtitle1" fontWeight={700} color="white">
            MCR Car Rental
          </Typography>
          <Typography variant="caption" color="rgba(255,255,255,0.5)">
            Premium vehicles for every journey
          </Typography>
        </Box>

        {/* Links */}
        <Stack direction="row" spacing={3} flexWrap="wrap" justifyContent="center">
          <Link
            component={RouterLink}
            to="/privacy-policy"
            color="rgba(255,255,255,0.7)"
            underline="hover"
            variant="caption"
          >
            Privacy Policy
          </Link>
          <Link
            component={RouterLink}
            to="/terms"
            color="rgba(255,255,255,0.7)"
            underline="hover"
            variant="caption"
          >
            Terms & Conditions
          </Link>
          <Link
            component={RouterLink}
            to="/contact"
            color="rgba(255,255,255,0.7)"
            underline="hover"
            variant="caption"
            sx={{ display: "flex", alignItems: "center", gap: 0.5 }}
          >
            <SmartToyIcon sx={{ fontSize: 13 }} />
            Ask MCR
          </Link>
          <Link
            component={RouterLink}
            to="/become-a-host"
            color="rgba(255,255,255,0.4)"
            underline="hover"
            variant="caption"
          >
            List your car with MCR
          </Link>
          <Link
            component={RouterLink}
            to="/contractor/apply"
            color="rgba(255,255,255,0.4)"
            underline="hover"
            variant="caption"
          >
            Become a Contractor
          </Link>
          <Link
            href="/cohost.html"
            color="rgba(255,255,255,0.4)"
            underline="hover"
            variant="caption"
          >
            Co-Host with MCR
          </Link>
        </Stack>
      </Stack>

      <Divider sx={{ borderColor: "rgba(255,255,255,0.1)", mb: 2 }} />

      <Stack
        direction={{ xs: "column", sm: "row" }}
        justifyContent="space-between"
        alignItems="center"
        spacing={1}
      >
        <Typography variant="caption" color="rgba(255,255,255,0.4)">
          © {year} MCR Car Rental. All rights reserved.
        </Typography>
        <Typography variant="caption" color="rgba(255,255,255,0.4)">
          By using our services you agree to our{" "}
          <Link component={RouterLink} to="/terms" color="rgba(255,255,255,0.6)" underline="hover">
            Terms & Conditions
          </Link>{" "}
          and{" "}
          <Link component={RouterLink} to="/privacy-policy" color="rgba(255,255,255,0.6)" underline="hover">
            Privacy Policy
          </Link>.
        </Typography>
      </Stack>
    </Box>
  );
};

export default Footer;