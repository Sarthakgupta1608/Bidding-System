package com.auction.config;

import com.auction.model.UserRole;
import com.auction.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.CrossOriginOpenerPolicyHeaderWriter;

import java.util.Collection;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
    private String jwkSetUri;

    @Value("${livebid.admin.email:}")
    private String adminEmail;

    private final UserRepository userRepository;

    public SecurityConfig(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            // COOP required for Google GSI popup flow
            .headers(headers -> headers
                .crossOriginOpenerPolicy(coop -> coop
                    .policy(CrossOriginOpenerPolicyHeaderWriter.CrossOriginOpenerPolicy.SAME_ORIGIN_ALLOW_POPUPS)
                )
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/index.html", "/auction.html", "/admin.html",
                                 "/style.css", "/app.js", "/marketplace.js",
                                 "/auth.js", "/admin.js", "/favicon.ico").permitAll()
                .requestMatchers("/ws/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auctions", "/api/auctions/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/metrics/**",
                                 "/actuator/prometheus").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/auctions/*/end").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/auctions/create").hasRole("ADMIN")
                .requestMatchers("/api/users/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/**").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/**").authenticated()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt
                    .decoder(jwtDecoder())
                    .jwtAuthenticationConverter(jwtAuthenticationConverter())
                )
            );

        return http.build();
    }

    /**
     * Resolves Spring Security authorities from the DB using the JWT sub claim.
     * Google JWTs carry no custom roles — we look them up from PostgreSQL.
     * Three-tier: DB lookup → admin email fallback (pre-first-login) → ROLE_USER default.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::resolveAuthoritiesFromDb);
        return converter;
    }

    private Collection<GrantedAuthority> resolveAuthoritiesFromDb(Jwt jwt) {
        String sub = jwt.getSubject();
        if (sub == null) return authority(UserRole.USER);

        var maybeUser = userRepository.findByGoogleSubId(sub);
        if (maybeUser.isPresent()) {
            return authority(maybeUser.get().getRole());
        }

        String jwtEmail = jwt.getClaimAsString("email");
        if (adminEmail != null && !adminEmail.isBlank() && adminEmail.equalsIgnoreCase(jwtEmail)) {
            return authority(UserRole.ADMIN);
        }

        return authority(UserRole.USER);
    }

    private static Collection<GrantedAuthority> authority(UserRole role) {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
    }
}
