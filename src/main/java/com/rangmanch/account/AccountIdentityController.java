package com.rangmanch.account;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** AI-assisted account identity endpoint; enabled only with the account security chain. */
@RestController
@Profile("account-http")
class AccountIdentityController {
    record Identity(Long accountId) {}

    @GetMapping("/account/me")
    ResponseEntity<Identity> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Long id)) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Identity(id));
    }
}
