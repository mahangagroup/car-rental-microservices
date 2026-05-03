package com.mcr.rental.booking.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class VehicleClient {

  private final WebClient webClient;

  public VehicleClient(@Value("${vehicle.service.url:http://vehicle-service.railway.internal:80}") String baseUrl) {
    this.webClient = WebClient.builder()
        .baseUrl(baseUrl)
        .build();
  }

  public VehicleDto getVehicleById(String id) {
    return webClient.get()
        .uri("/api/vehicles/{id}", id)
        .retrieve()
        .bodyToMono(VehicleDto.class)
        .onErrorResume(e -> Mono.empty())
        .block();
  }
}
