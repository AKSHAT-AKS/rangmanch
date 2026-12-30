package com.rangmanch.account;

import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** AI-assisted controller contract tests; filter-chain authorization is tested separately. */
class AccountWatchlistControllerTest {
    private final AccountWatchlistService service = mock(AccountWatchlistService.class);
    private final AccountWatchlistController controller = new AccountWatchlistController(service);
    private final UsernamePasswordAuthenticationToken principal =
        UsernamePasswordAuthenticationToken.authenticated(42L, null,
            List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT")));

    @Test
    void successfulMutationsDelegateAuthenticatedPrincipalAndReturnNoContent() {
        assertEquals(204, controller.add(principal, 7L).getStatusCode().value());
        assertEquals(204, controller.remove(principal, 7L).getStatusCode().value());
        verify(service).add(principal, 7L);
        verify(service).remove(principal, 7L);
        verifyNoMoreInteractions(service);
    }

    @Test
    void invalidIdsMapToBadRequest() {
        doThrow(new IllegalArgumentException()).when(service).add(principal, 0L);
        doThrow(new IllegalArgumentException()).when(service).remove(principal, 0L);
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> controller.add(principal, 0L)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> controller.remove(principal, 0L)).getStatusCode().value());
    }

    @Test
    void unknownCatalogueTitleMapsToNotFound() {
        doThrow(new NoSuchElementException()).when(service).add(principal, 999L);
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> controller.add(principal, 999L)).getStatusCode().value());
    }
}
