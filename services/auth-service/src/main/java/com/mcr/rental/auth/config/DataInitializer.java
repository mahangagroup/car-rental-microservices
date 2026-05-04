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

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder) {
        this.userRepository  = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Only create admin if NO admin exists at all — never overwrite
        boolean adminExists = userRepository.findAll().stream()
            .anyMatch(u -> u.getRoles() != null && u.getRoles().contains("ADMIN"));

        if (!adminExists) {
            // Generate a random secure password on first boot
            String tempPassword = java.util.UUID.randomUUID().toString();
            User admin = new User(
                adminEmail,
                passwordEncoder.encode(tempPassword),
                List.of("ADMIN"),
                "Admin",
                ""
            );
            admin.setEmailVerified(true);
            userRepository.save(admin);
            System.out.println("[DataInitializer] Created admin: " + adminEmail);
            System.out.println("[DataInitializer] Temp password: " + tempPassword);
            System.out.println("[DataInitializer] Change this immediately via the profile page!");
        } else {
            System.out.println("[DataInitializer] Admin already exists — skipping.");
        }
    }
}
