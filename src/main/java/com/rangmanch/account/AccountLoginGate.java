package com.rangmanch.account;

import java.util.Optional;
import java.util.concurrent.Semaphore;
import org.springframework.stereotype.Component;

/**
 * AI-assisted internal admission control for future HTTP login.
 * Rejects excess concurrent work without queuing or allocating per-login state.
 * This is not a per-client rate limiter.
 */
@Component
class AccountLoginGate {
    private final AccountAuthentication authentication;
    private final Semaphore permits;

    AccountLoginGate(AccountAuthentication authentication) {
        this.authentication = authentication;
        this.permits = new Semaphore(2);
    }

    Optional<Long> authenticate(String login, String password) {
        if (!permits.tryAcquire()) {
            throw new Busy();
        }
        try {
            return authentication.authenticate(login, password);
        } finally {
            permits.release();
        }
    }

    static final class Busy extends RuntimeException {
        Busy() { super("Authentication temporarily busy"); }
    }
}
