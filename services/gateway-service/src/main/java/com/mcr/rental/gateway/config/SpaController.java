package com.mcr.rental.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * Serves index.html for all SPA client-side routes so that deep-links and
 * browser refreshes work correctly. Static asset requests (files with
 * extensions) are handled by StaticResourceConfig before reaching here.
 */
@Configuration
public class SpaController {

    private static final Resource INDEX = new ClassPathResource("static/index.html");

    @Bean
    @Order(1)
    public RouterFunction<ServerResponse> spaRouter() {
        return RouterFunctions.route()
            // Root
            .GET("/", this::serveIndex)
            // Single-segment paths without a file extension: /login /vehicles /admin /contact
            .GET("/{path:[^\\.]*}", this::serveIndex)
            // /vehicles/<id>
            .GET("/vehicles/{id:[^\\.]+}", this::serveIndex)
            // /admin/* — all admin sub-pages
            .GET("/admin/{path:[^\\.]*}", this::serveIndex)
            .GET("/admin/{path:[^\\.]*}/{sub:[^\\.]*}", this::serveIndex)
            // /bookings/* — booking detail and nested pages
            .GET("/bookings/{id:[^\\.]+}", this::serveIndex)
            .GET("/bookings/{id:[^\\.]+}/{path:[^\\.]*}", this::serveIndex)
            // /book/* — booking flow
            .GET("/book/{path:[^\\.]*}", this::serveIndex)
            .GET("/book/{path:[^\\.]*}/{sub:[^\\.]*}", this::serveIndex)
            // /sign-contract/*
            .GET("/sign-contract/{path:[^\\.]*}", this::serveIndex)
            .GET("/sign-contract/{path:[^\\.]*}/{sub:[^\\.]*}", this::serveIndex)
            .build();
    }

    private Mono<ServerResponse> serveIndex(ServerRequest request) {
        return ServerResponse.ok()
                .contentType(MediaType.TEXT_HTML)
                .bodyValue(INDEX);
    }
}
