package com.auction.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;
    private String email;

    @Column(unique = true)
    private String googleSubId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role = UserRole.USER;

    public User() {}

    public User(String username, String email) {
        this.username = username;
        this.email = email;
        this.role = UserRole.USER;
    }

    public User(String username, String email, String googleSubId) {
        this.username = username;
        this.email = email;
        this.googleSubId = googleSubId;
        this.role = UserRole.USER;
    }

    // ── Getters / Setters ────────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getGoogleSubId() { return googleSubId; }
    public void setGoogleSubId(String googleSubId) { this.googleSubId = googleSubId; }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
}
