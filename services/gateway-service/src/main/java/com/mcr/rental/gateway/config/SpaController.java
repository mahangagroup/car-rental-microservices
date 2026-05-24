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
            .GET("/{path:[^\\.]*}", request -> ServerResponse.ok()
                .contentType(org.springframework.http.MediaType.TEXT_HTML)
                .bodyValue(index))
            .build();
    }
}
