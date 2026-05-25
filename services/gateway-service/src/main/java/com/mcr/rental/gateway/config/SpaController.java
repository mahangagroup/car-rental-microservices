package com.mcr.rental.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class SpaController {

    @Bean
    public RouterFunction<ServerResponse> spaRouter() {
        Resource index = new ClassPathResource("static/index.html");
        return RouterFunctions.route()
            .GET("/", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            // Single-level: /login /admin /vehicles /contact
            .GET("/{path:[^\\.]*}", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            // Two-level: /vehicles/abc123 /admin/financials /bookings/xyz/audit
            .GET("/vehicles/{id}", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            .GET("/admin/financials", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            .GET("/bookings/{id}/audit", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            .GET("/bookings/{id}/{path}", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            .build();
    }
}
