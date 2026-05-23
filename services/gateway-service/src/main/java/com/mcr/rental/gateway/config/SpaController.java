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
            // Only match paths without file extensions (not .js .css .png etc)
            // and not starting with /api or /assets
            .GET("/{path:[^\\.]*}", request -> {
                String path = request.pathVariable("path");
                if (path.startsWith("api") || path.startsWith("assets")) {
                    return ServerResponse.notFound().build();
                }
                return ServerResponse.ok()
                    .contentType(org.springframework.http.MediaType.TEXT_HTML)
                    .bodyValue(index);
            })
            // Nested paths like /admin/financials — exclude api and assets
            .GET("/{segment:[^\\.]*}/{path:[^\\.]*}", request -> {
                String segment = request.pathVariable("segment");
                if (segment.equals("api") || segment.equals("assets")) {
                    return ServerResponse.notFound().build();
                }
                return ServerResponse.ok()
                    .contentType(org.springframework.http.MediaType.TEXT_HTML)
                    .bodyValue(index);
            })
            .build();
    }
}
