package com.auction.config;

import com.auction.model.UserRole;
import com.auction.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Elevates the configured livebid.admin.email to ADMIN on startup if they exist in the DB.
// New admins are handled at first login via UserService.findOrCreateUser.
@Configuration
public class AdminBootstrapConfig {

    @Value("${livebid.admin.email:}")
    private String adminEmail;

    @Bean
    public ApplicationRunner elevateAdmin(UserRepository userRepository) {
        return args -> {
            if (adminEmail == null || adminEmail.isBlank()) return;

            userRepository.findByEmail(adminEmail).ifPresent(user -> {
                if (user.getRole() != UserRole.ADMIN) {
                    user.setRole(UserRole.ADMIN);
                    userRepository.save(user);
                }
            });
        };
    }
}
