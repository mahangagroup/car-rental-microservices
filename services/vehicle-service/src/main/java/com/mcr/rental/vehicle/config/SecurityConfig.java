package com.mcr.rental.vehicle.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/vehicles/**").permitAll()
                // Allow internal service calls to blocked-dates (turo-sync webhook)
                .requestMatchers(HttpMethod.POST, "/api/vehicles/**/blocked-dates").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/api/vehicles/*/blocked-dates/*").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/vehicles/**").hasAuthority("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/vehicles/**").hasAuthority("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/vehicles/**").hasAuthority("ADMIN")
                .anyRequest().permitAll()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}