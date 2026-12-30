package com.rangmanch.account;

import org.springframework.stereotype.Service;

/** Internal registration only; no public endpoint or session creation. */
@Service
class AccountRegistration {
    private final AccountRepository accounts;
    private final AccountCredentials credentials;

    AccountRegistration(AccountRepository accounts, AccountCredentials credentials) {
        this.accounts = accounts;
        this.credentials = credentials;
    }

    public Long register(String login, String password) {
        // Hash before entering the repository's write transaction.
        Account account = credentials.create(login, password);
        // The unique database constraint arbitrates concurrent duplicate logins.
        // Let integrity failures propagate; never continue a failed transaction.
        return accounts.saveAndFlush(account).getId();
    }
}
