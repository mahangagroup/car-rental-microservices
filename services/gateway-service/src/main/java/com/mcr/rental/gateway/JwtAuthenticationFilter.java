package com.mcr.rental.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
public class JwtAuthenticationFilter implements GlobalFilter {

    private final JwtUtil jwtUtil;

    public JwtAuthenticationFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        if (isPublicPath(path)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);
        if (!jwtUtil.isValid(token)) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        Jws<Claims> jws = jwtUtil.parseToken(token);
        String userId = jws.getBody().getSubject();
        List<String> roles = jws.getBody().get("roles", List.class);
        String primaryRole = (roles != null && !roles.isEmpty()) ? roles.get(0) : null;

        ServerWebExchange mutated = exchange.mutate()
            .request(r -> r.headers(h -> {
                h.add("X-User-Id", userId);
                if (primaryRole != null) h.add("X-User-Role", primaryRole);
            }))
            .build();

        return chain.filter(mutated);
    }

    private boolean isGetRequest(ServerWebExchange exchange) {
        return exchange.getRequest().getMethod() == org.springframework.http.HttpMethod.GET;
    }

    private boolean isPublicPath(String path) {
        return path.startsWith("/api/auth/login")
            || path.startsWith("/api/auth/register")
            || path.startsWith("/api/auth/refresh")
            || path.startsWith("/api/auth/verify-email")
            || path.startsWith("/api/auth/delegates/accept")
            || (path.startsWith("/api/vehicles") && isGetRequest(exchange))
            || path.equals("/api/bookings/active-vehicle-ids")
            || path.matches("/api/bookings/vehicle/.*/booked-dates")
            || path.startsWith("/api/webhooks")
            || path.startsWith("/api/auth/admin/users")
            || path.startsWith("/api/promo-codes/validate")
            || path.startsWith("/api/reviews")
            || path.equals("/api/bookings/active-vehicle-ids")
            || path.matches("/api/bookings/vehicle/.*/booked-dates")
            || path.startsWith("/api/webhooks")
            || path.startsWith("/api/auth/admin/users")
            || path.startsWith("/api/promo-codes/validate")
            || path.startsWith("/api/reviews")
            || path.startsWith("/assets/")
            || path.equals("/")
            || path.equals("/index.html")
            || path.endsWith(".js")
            || path.endsWith(".css")
            || path.endsWith(".html")
            || path.endsWith(".ico")
            || path.endsWith(".png")
            || path.endsWith(".jpg")
            || path.endsWith(".svg")
            || path.endsWith(".woff")
            || path.endsWith(".woff2")
            || path.endsWith(".ttf")
            || !path.startsWith("/api/");
    }
}
