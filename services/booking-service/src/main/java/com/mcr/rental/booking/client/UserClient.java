package com.mcr.rental.booking.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Component
public class UserClient {

    private final WebClient webClient;

    public UserClient(@Value("${auth.service.url:http://auth-service.railway.internal:80}") String baseUrl) {
        this.webClient = WebClient.builder()
            .baseUrl(baseUrl)
            .build();
    }

    public String getUserEmail(String userId) {
        try {
            Map response = webClient.get()
                .uri("/api/auth/admin/users/{id}", userId)
                .retrieve()
                .bodyToMono(Map.class)
                .onErrorResume(e -> Mono.empty())
                .block();
            if (response != null && response.containsKey("email")) {
                return response.get("email").toString();
            }
        } catch (Exception e) {
            System.err.println("Failed to fetch user email for " + userId + ": " + e.getMessage());
        }
        return null;
    }
}
