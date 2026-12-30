package com.rangmanch.account;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** Internal credential boundary; not an HTTP authentication endpoint. */
@Component
class AccountCredentials {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    Account create(String login, String password) {
        String normalized = Account.normalizeLogin(login);
        if (!valid(password) || password.codePointCount(0, password.length()) < 12) {
            throw new IllegalArgumentException("Password must contain at least 12 characters and at most 72 UTF-8 bytes");
        }
        return new Account(normalized, encoder.encode(password));
    }

    boolean matches(Account account, String password) {
        return account != null && valid(password)
            && encoder.matches(password, account.passwordHash());
    }

    private boolean valid(String password) {
        return password != null && !password.isBlank()
            && password.length() <= 72
            && StandardCharsets.UTF_8.newEncoder().canEncode(password)
            && password.getBytes(StandardCharsets.UTF_8).length <= 72
            && password.indexOf(0) < 0;
    }
}
