package com.rangmanch.account;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** AI-assisted endpoint for same-origin clients; refresh after login and logout. */
@RestController
@Profile("account-http")
class AccountCsrfController {
    record TokenResponse(String headerName, String token) {}

    @GetMapping("/account/csrf")
    ResponseEntity<TokenResponse> csrf(CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(new TokenResponse(token.getHeaderName(), token.getToken()));
    }
}
