package com.rangmanch.account;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** AI-assisted internal boundary; no HTTP routes are exposed by this service. */
@Service
class AccountWatchlistService {
    private final AccountWatchlistRepository watchlists;
    private final AccountRepository accounts;

    AccountWatchlistService(AccountWatchlistRepository watchlists, AccountRepository accounts) {
        this.watchlists = watchlists;
        this.accounts = accounts;
    }

    List<Long> list(Authentication authentication) {
        return watchlists.findTitleIds(owner(authentication));
    }

    @Transactional
    public void remove(Authentication authentication, Long titleId) {
        Long accountId = owner(authentication);
        if (titleId == null || titleId <= 0) {
            throw new IllegalArgumentException("Invalid title ID");
        }
        // No existence disclosure: missing and other-owner entries are both no-ops.
        if (accounts.lockById(accountId).isPresent()) {
            watchlists.removeTitle(accountId, titleId);
        }
    }

    private Long owner(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Long id) || id <= 0
                || authentication.getAuthorities().stream()
                    .noneMatch(authority -> "ROLE_ACCOUNT".equals(authority.getAuthority()))) {
            throw new AccessDeniedException("Account authentication required");
        }
        return id;
    }
}
