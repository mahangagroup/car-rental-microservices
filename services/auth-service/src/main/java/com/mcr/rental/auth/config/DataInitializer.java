package com.mcr.rental.auth.config;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DataInitializer implements ApplicationRunner {

    @Value("${admin.email:admin@example.com}")
    private String adminEmail;

    @Value("${admin.password:Password123!}")
    private String adminPassword;

    @Value("${admin.name:Admin}")
    private String adminName;

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder) {
        this.userRepository  = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String encodedPassword = passwordEncoder.encode(adminPassword);

        // First check if any ADMIN user exists
        boolean adminExists = userRepository.findAll().stream()
            .anyMatch(u -> u.getRoles() != null && u.getRoles().contains("ADMIN"));

        if (adminExists) {
            // Update the existing admin by email
            userRepository.findByEmail(adminEmail).ifPresent(existing -> {
                existing.setPasswordHash(encodedPassword);
                existing.setEmailVerified(true);
                userRepository.save(existing);
                System.out.println("[DataInitializer] Updated admin user: " + adminEmail);
            });
        } else {
            // No admin exists — create one
            User admin = new User(adminEmail, encodedPassword, List.of("ADMIN"), adminName, "");
            admin.setEmailVerified(true);
            userRepository.save(admin);
            System.out.println("[DataInitializer] Seeded admin user: " + adminEmail);
        }
    }
}
