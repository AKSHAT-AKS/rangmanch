package com.rangmanch.account;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountAuthenticationBoundaryTest {
    @Test
    void matchingDummyCredentialNeverGrantsIdentity() {
        AccountRepository accounts = mock(AccountRepository.class);
        AccountCredentials credentials = mock(AccountCredentials.class);
        Account dummy = new Account("dummy.internal", "synthetic-hash");
        when(credentials.create(eq("dummy.internal"), anyString())).thenReturn(dummy);
        when(accounts.findByLogin("missing.user")).thenReturn(Optional.empty());
        when(credentials.matches(dummy, "synthetic-password")).thenReturn(true);

        AccountAuthentication authentication = new AccountAuthentication(accounts, credentials);

        assertTrue(authentication.authenticate(" MISSING.USER ", "synthetic-password").isEmpty());
        verify(accounts).findByLogin("missing.user");
        verify(credentials).matches(dummy, "synthetic-password");
        verifyNoMoreInteractions(accounts);
    }

    @Test
    void malformedLoginDoesNotReachRepository() {
        AccountRepository accounts = mock(AccountRepository.class);
        AccountCredentials credentials = mock(AccountCredentials.class);
        when(credentials.create(eq("dummy.internal"), anyString()))
            .thenReturn(new Account("dummy.internal", "synthetic-hash"));
        AccountAuthentication authentication = new AccountAuthentication(accounts, credentials);

        assertTrue(authentication.authenticate("../invalid", "synthetic-password").isEmpty());
        assertTrue(authentication.authenticate(null, "synthetic-password").isEmpty());
        verifyNoInteractions(accounts);
        verify(credentials, never()).matches(any(), any());
    }
}
