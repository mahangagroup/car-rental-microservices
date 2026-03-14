package com.mcr.rental.vehicle;

import com.mcr.rental.vehicle.model.Vehicle;
import com.mcr.rental.vehicle.repo.VehicleRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DataSeeder implements ApplicationRunner {

  private final VehicleRepository repo;

  public DataSeeder(VehicleRepository repo) {
    this.repo = repo;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (repo.count() == 0) {
      Vehicle v1 = new Vehicle();
      v1.setMake("Toyota");
      v1.setModel("Corolla");
      v1.setYear(2020);
      v1.setPlate("ABC-123");
      v1.setStatus("AVAILABLE");
      v1.setDailyRate(BigDecimal.valueOf(50));
      v1.setLocation("Depot A");

      Vehicle v2 = new Vehicle();
      v2.setMake("Tesla");
      v2.setModel("Model 3");
      v2.setYear(2022);
      v2.setPlate("EV-001");
      v2.setStatus("AVAILABLE");
      v2.setDailyRate(BigDecimal.valueOf(120));
      v2.setLocation("Depot B");

      repo.save(v1);
      repo.save(v2);

      System.out.println("Seeded sample vehicles.");
    }
  }
}
