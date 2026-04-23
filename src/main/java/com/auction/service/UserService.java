package com.auction.service;

import com.auction.model.User;
import com.auction.model.UserRole;
import com.auction.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    @Value("${livebid.admin.email:}")
    private String adminEmail;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User findOrCreateUser(Jwt jwt) {
        String sub = jwt.getSubject();
        return userRepository.findByGoogleSubId(sub).orElseGet(() -> {
            String email    = jwt.getClaimAsString("email");
            String name     = jwt.getClaimAsString("name");
            String username = (name != null && !name.isBlank()) ? name : email;

            User newUser = new User(username, email, sub);

            if (adminEmail != null && !adminEmail.isBlank() && adminEmail.equalsIgnoreCase(email)) {
                newUser.setRole(UserRole.ADMIN);
            }

            return userRepository.save(newUser);
        });
    }
}
