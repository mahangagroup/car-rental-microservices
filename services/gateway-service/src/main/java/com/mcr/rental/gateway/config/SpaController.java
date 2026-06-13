package com.mcr.rental.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * SPA fallback controller: serves index.html for any GET request that is not
 * an API call (/api/**) and does not look like a static asset (has no file
 * extension). This enables client-side routing for all React Router paths.
 */
@Configuration
public class SpaController {

    @Bean
    @Order(1)
    public RouterFunction<ServerResponse> spaRouter() {
        Resource index = new ClassPathResource("static/index.html");

        // Match any GET path that:
        //   • does NOT start with /api/
        //   • does NOT contain a dot in the last path segment (i.e. not a file)
        return RouterFunctions.route(
            RequestPredicates.GET("/**").and(request -> {
                String path = request.path();
                // Let /api/** pass through to the gateway proxy routes
                if (path.startsWith("/api/")) return false;
                // Let static assets (*.js, *.css, *.png, *.ico, etc.) be served
                // by the StaticResourceConfig handler instead
                String lastSegment = path.substring(path.lastIndexOf('/') + 1);
                return !lastSegment.contains(".");
            }),
            request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index)
        );
    }
}
