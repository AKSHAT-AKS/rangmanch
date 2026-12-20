package com.rangmanch.account;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** AI-assisted regression tests for the framework boundary before HTTP wiring. */
class AccountProviderManagerTest {
    private final AccountLoginGate gate = mock(AccountLoginGate.class);
    private final ProviderManager manager = new ProviderManager(
        List.of(new AccountAuthenticationProvider(gate)));

    @Test
    void managerReturnsVerifiedIdentityWithoutCredentials() {
        when(gate.authenticate("synthetic.user", "synthetic-password"))
            .thenReturn(Optional.of(42L));
        var result = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
            "synthetic.user", "synthetic-password"));
        assertTrue(result.isAuthenticated());
        assertEquals(42L, result.getPrincipal());
        assertNull(result.getCredentials());
        assertEquals(1, result.getAuthorities().size());
        assertEquals("ROLE_ACCOUNT", result.getAuthorities().iterator().next().getAuthority());
        verify(gate).authenticate("synthetic.user", "synthetic-password");
    }

    @Test
    void managerPreservesCredentialFailureAndTemporaryOverload() {
        when(gate.authenticate("synthetic.user", "synthetic-password"))
            .thenReturn(Optional.empty()).thenThrow(new AccountLoginGate.Busy());
        assertThrows(BadCredentialsException.class, () -> manager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated("synthetic.user", "synthetic-password")));
        assertThrows(AuthenticationServiceException.class, () -> manager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated("synthetic.user", "synthetic-password")));
        verify(gate, times(2)).authenticate("synthetic.user", "synthetic-password");
    }

    @Test
    void managerRejectsUnsupportedTokenWithoutCredentialWork() {
        assertThrows(ProviderNotFoundException.class, () -> manager.authenticate(
            new TestingAuthenticationToken("synthetic", "password")));
        verifyNoInteractions(gate);
    }
}
