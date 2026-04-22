package com.mcr.rental.auth.config;

import com.mcr.rental.auth.model.User;
import com.mcr.rental.auth.repo.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs on application startup and ensures the seeded admin account exists.
 * This allows the documented credentials (admin@example.com / Password123!)
 * to work immediately after deployment without any manual database setup.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final String ADMIN_EMAIL    = "admin@example.com";
    private static final String ADMIN_PASSWORD = "Password123!";
    private static final String ADMIN_NAME     = "Admin";

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder) {
        this.userRepository  = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String encodedPassword = passwordEncoder.encode(ADMIN_PASSWORD);

        userRepository.findByEmail(ADMIN_EMAIL).ifPresentOrElse(
            existing -> {
                existing.setPasswordHash(encodedPassword);
                existing.setEmailVerified(true);
                userRepository.save(existing);
                System.out.println("[DataInitializer] Updated admin user credentials: " + ADMIN_EMAIL);
            },
            () -> {
                User admin = new User(
                    ADMIN_EMAIL,
                    encodedPassword,
                    List.of("ADMIN"),
                    ADMIN_NAME,
                    ""
                );
                admin.setEmailVerified(true);
                userRepository.save(admin);
                System.out.println("[DataInitializer] Seeded admin user: " + ADMIN_EMAIL);
            }
        );
    }
}
