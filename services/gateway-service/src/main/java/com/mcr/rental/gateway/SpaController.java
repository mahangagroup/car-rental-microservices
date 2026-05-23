package com.mcr.rental.gateway;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Catch-all controller that serves index.html for all non-API routes.
 * This enables React Router client-side routing to work on direct URL access.
 */
@Controller
public class SpaController {

    @RequestMapping(value = {
        "/login", "/register", "/profile", "/contact",
        "/vehicles", "/vehicles/**", "/bookings/**",
        "/admin", "/admin/**",
        "/accept-invite", "/verify-email",
        "/privacy-policy", "/terms"
    })
    public String forward() {
        return "forward:/index.html";
    }
}
