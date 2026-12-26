package com.rangmanch.account;

import java.util.List;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** AI-assisted adapter; explicitly wire into the future account-only filter chain. */
final class AccountAuthenticationProvider implements AuthenticationProvider {
    private final AccountLoginGate gate;

    AccountAuthenticationProvider(AccountLoginGate gate) {
        this.gate = gate;
    }

    @Override
    public Authentication authenticate(Authentication request) {
        if (!supports(request.getClass())) return null;
        if (!(request.getPrincipal() instanceof String login)
                || !(request.getCredentials() instanceof String password)) {
            throw new BadCredentialsException("Invalid credentials");
        }
        try {
            Long id = gate.authenticate(login, password)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
            return UsernamePasswordAuthenticationToken.authenticated(
                id, null, List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT")));
        } catch (AccountLoginGate.Busy busy) {
            throw new AuthenticationServiceException("Authentication temporarily busy");
        }
    }

    @Override
    public boolean supports(Class<?> type) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(type);
    }
}
