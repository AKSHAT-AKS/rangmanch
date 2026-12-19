package com.rangmanch.account;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "user_accounts", uniqueConstraints =
    @UniqueConstraint(name = "uk_account_login", columnNames = "login"))
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80, updatable = false)
    private String login;

    @JsonIgnore // Never expose credentials even with private-field JSON visibility.
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    protected Account() {}

    // Package-private: account creation must go through the hashing service.
    Account(String login, String passwordHash) {
        this.login = normalizeLogin(login);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        if (passwordHash.isBlank() || passwordHash.length() > 255) {
            throw new IllegalArgumentException("Invalid encoded password");
        }
    }

    public static String normalizeLogin(String login) {
        String normalized = Objects.requireNonNull(login).strip().toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z0-9][a-z0-9._-]{2,79}")) {
            throw new IllegalArgumentException("Invalid login");
        }
        return normalized;
    }

    public Long getId() { return id; }
    public String getLogin() { return login; }
    // Deliberately no public password getter or setter.
    String passwordHash() { return passwordHash; }
}
