package com.mcr.rental.vehicle.client;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

@Component
public class ReviewClient {

  private final WebClient webClient;

  public ReviewClient() {
    this.webClient = WebClient.builder()
        .baseUrl(System.getenv().getOrDefault("BOOKING_SERVICE_URL", "http://booking-service.railway.internal:80"))
        .build();
  }

  public Double getAverageRatingForVehicle(String vehicleId) {
    Map<String, Object> summary = webClient.get()
        .uri("/api/reviews/vehicle/{vehicleId}/average", vehicleId)
        .retrieve()
        .bodyToMono(Map.class)
        .onErrorResume(e -> Mono.empty())
        .block();

    if (summary == null) return null;
    Object avg = summary.get("average");
    return (avg instanceof Number) ? ((Number) avg).doubleValue() : null;
  }
}
