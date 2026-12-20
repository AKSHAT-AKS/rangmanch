package com.rangmanch.account;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** AI-assisted read boundary; ownership is derived by the service, never from request parameters. */
@RestController
@Profile("account-http")
class AccountWatchlistController {
    private final AccountWatchlistService watchlists;

    AccountWatchlistController(AccountWatchlistService watchlists) {
        this.watchlists = watchlists;
    }

    @GetMapping("/account/watchlist")
    ResponseEntity<List<Long>> list(Authentication authentication) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(watchlists.list(authentication));
    }
}
