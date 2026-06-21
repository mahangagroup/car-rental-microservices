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

  public java.util.List<VehicleDto> getVehiclesByHost(String hostId) {
    try {
      VehicleDto[] vehicles = webClient.get()
          .uri("/api/vehicles?hostId=" + hostId)
          .retrieve()
          .bodyToMono(VehicleDto[].class)
          .block();
      return vehicles != null ? java.util.Arrays.asList(vehicles) : java.util.List.of();
    } catch (Exception e) {
      System.err.println("Failed to fetch host vehicles: " + e.getMessage());
      return java.util.List.of();
    }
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
