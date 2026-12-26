package com.rangmanch.account;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Internal credential verification only; no HTTP endpoint or session issuance. */
@Service
class AccountAuthentication {
    private final AccountRepository accounts;
    private final AccountCredentials credentials;
    private final Account dummy;

    AccountAuthentication(AccountRepository accounts, AccountCredentials credentials) {
        this.accounts = accounts;
        this.credentials = credentials;
        // Match the normal BCrypt cost even when a well-formed login is unknown.
        this.dummy = credentials.create("dummy.internal", UUID.randomUUID().toString());
    }

    Optional<Long> authenticate(String login, String password) {
        if (login == null) {
            return Optional.empty();
        }
        final String normalized;
        try {
            normalized = Account.normalizeLogin(login);
        } catch (IllegalArgumentException invalidLogin) {
            return Optional.empty();
        }
        Optional<Account> account = accounts.findByLogin(normalized);
        boolean matches = credentials.matches(account.orElse(dummy), password);
        return matches ? account.map(Account::getId) : Optional.empty();
    }
}
