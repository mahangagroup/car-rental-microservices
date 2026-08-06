package com.mcr.rental.booking.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // ── Public endpoints ──────────────────────────────────────
                .requestMatchers(HttpMethod.GET,  "/api/bookings/active-vehicle-ids").permitAll()
                .requestMatchers(HttpMethod.GET,  "/api/bookings/vehicle/*/booked-dates").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/webhooks/turo-email").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/sms/incoming").permitAll()
                .requestMatchers(HttpMethod.GET,  "/api/webhooks/turo-email").permitAll()

                // Reviews
                .requestMatchers(HttpMethod.GET,  "/api/reviews/vehicle/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/reviews").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/reviews/**").hasAuthority("ADMIN")

                // Referrals
                .requestMatchers(HttpMethod.GET,  "/api/referrals/my-code").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/referrals/validate/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/referrals/apply").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/contractors/apply").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/contractors/dl-upload").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/contractors/me").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/contractors/my-tasks").authenticated()
                .requestMatchers(HttpMethod.PUT,  "/api/contractors/tasks/*/start").authenticated()
                .requestMatchers(HttpMethod.PUT,  "/api/contractors/tasks/*/complete").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/contractors/approved").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.GET,  "/api/admin/contractors/**").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/admin/contractors/**").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.PUT,  "/api/admin/contractors/**").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.DELETE, "/api/admin/contractors/**").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.GET,  "/api/referrals").hasAuthority("ADMIN")

                // Rental settings
                .requestMatchers(HttpMethod.GET,  "/api/rental-settings").permitAll()
                .requestMatchers(HttpMethod.GET,  "/api/rental-settings/pickup-times").permitAll()
                .requestMatchers(HttpMethod.PUT,  "/api/rental-settings").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")

                // DL upload and review
                .requestMatchers(HttpMethod.GET,  "/api/bookings/dl-check").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/bookings/*/dl-upload").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/bookings/*/dl-approve").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/bookings/*/dl-reject").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.GET,  "/api/webhooks/turo-email").permitAll()

                // ── Authenticated customer endpoints ──────────────────────
                .requestMatchers(HttpMethod.POST, "/api/bookings").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/bookings/user/**").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/bookings/{id}").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/bookings/{id}/cancel").authenticated()

                // ── Admin/delegate endpoints ──────────────────────────────
                .requestMatchers(HttpMethod.GET,  "/api/bookings").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER", "DELEGATE_FINANCIAL")
                .requestMatchers(HttpMethod.POST, "/api/bookings/{id}/approve").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER", "DELEGATE_FINANCIAL")
                .requestMatchers(HttpMethod.POST, "/api/bookings/{id}/reject").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER", "DELEGATE_FINANCIAL")

                // ── Payments ──────────────────────────────────────────────
                .requestMatchers(HttpMethod.POST, "/api/payments/cash/submit").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/payments/cash/booking/**").authenticated()
                .requestMatchers(HttpMethod.GET,  "/api/payments/cash/pending").hasAnyAuthority("ADMIN","DELEGATE_FINANCIAL","DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.GET,  "/api/payments/cash/all").hasAnyAuthority("ADMIN","DELEGATE_FINANCIAL","DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/payments/cash/*/approve").hasAnyAuthority("ADMIN","DELEGATE_FINANCIAL","DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/payments/cash/*/reject").hasAnyAuthority("ADMIN","DELEGATE_FINANCIAL","DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/payments/send-deposit-request/**").hasAnyAuthority("ADMIN", "DELEGATE_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/payments/create-intent").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/payments/payout").hasAnyAuthority("ADMIN", "DELEGATE_FINANCIAL")
                .requestMatchers(HttpMethod.GET,  "/api/payments/history").hasAnyAuthority("ADMIN", "DELEGATE_FINANCIAL")
                .requestMatchers(HttpMethod.GET,  "/api/payments/balance").hasAnyAuthority("ADMIN", "DELEGATE_FINANCIAL")

                // Contract signing — public
                .requestMatchers(HttpMethod.GET,  "/api/contracts/sign/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/contracts/sign/**").permitAll()
                .requestMatchers(HttpMethod.GET,  "/api/admin/bookings/*/contract/html").authenticated()
                .anyRequest().permitAll()
            )
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
