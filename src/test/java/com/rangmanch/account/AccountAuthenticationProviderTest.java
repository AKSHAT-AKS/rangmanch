package com.rangmanch.account;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountAuthenticationProviderTest {
    private final AccountLoginGate gate = mock(AccountLoginGate.class);
    private final AccountAuthenticationProvider provider = new AccountAuthenticationProvider(gate);

    @Test
    void successfulTokenContainsOnlyVerifiedIdentityAndNoPassword() {
        when(gate.authenticate("synthetic.user", "synthetic-password")).thenReturn(Optional.of(42L));
        var result = provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
            "synthetic.user", "synthetic-password"));
        assertTrue(result.isAuthenticated());
        assertEquals(42L, result.getPrincipal());
        assertNull(result.getCredentials());
        assertEquals("ROLE_ACCOUNT", result.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void invalidCredentialsAndOverloadAreDistinctFailures() {
        var request = UsernamePasswordAuthenticationToken.unauthenticated("synthetic.user", "synthetic-password");
        when(gate.authenticate("synthetic.user", "synthetic-password"))
            .thenReturn(Optional.empty()).thenThrow(new AccountLoginGate.Busy());
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(request));
        assertThrows(AuthenticationServiceException.class, () -> provider.authenticate(request));
    }

    @Test
    void unsupportedAndMalformedTokensDoNotReachGate() {
        assertFalse(provider.supports(TestingAuthenticationToken.class));
        assertNull(provider.authenticate(new TestingAuthenticationToken("synthetic", "password")));
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(42L, "synthetic-password")));
        verifyNoInteractions(gate);
    }
}
