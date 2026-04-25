package com.mcr.rental.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class SpaController {

    @Bean
    public RouterFunction<ServerResponse> spaRouter() {
        ClassPathResource index = new ClassPathResource("static/index.html");
        return RouterFunctions.resources("/**", new ClassPathResource("static/"))
            .andOther(RouterFunctions.route()
                .GET("/{path:[^\\.]*}", request -> ServerResponse.ok()
                    .bodyValue(index))
                .build());
    }
}
