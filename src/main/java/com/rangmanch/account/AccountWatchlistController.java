package com.rangmanch.account;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;

/** AI-assisted HTTP boundary; ownership is derived by the service, never from request parameters. */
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
    // Routes remain denied by the account filter chain until HTTP security tests are added.
    @PutMapping("/account/watchlist/{titleId}")
    ResponseEntity<Void> add(Authentication authentication, @PathVariable Long titleId) {
        try {
            watchlists.add(authentication, titleId);
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid title ID");
        } catch (java.util.NoSuchElementException unknown) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown title");
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/account/watchlist/{titleId}")
    ResponseEntity<Void> remove(Authentication authentication, @PathVariable Long titleId) {
        try {
            watchlists.remove(authentication, titleId);
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid title ID");
        }
        return ResponseEntity.noContent().build();
    }
}
