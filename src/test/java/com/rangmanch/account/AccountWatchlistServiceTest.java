package com.rangmanch.account;

import java.util.List;
import com.rangmanch.title.TitleRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountWatchlistServiceTest {
    private final AccountWatchlistRepository repository = mock(AccountWatchlistRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final TitleRepository titles = mock(TitleRepository.class);
    private final AccountWatchlistService service = new AccountWatchlistService(repository, accounts, titles);

    private UsernamePasswordAuthenticationToken account(long id) {
        return UsernamePasswordAuthenticationToken.authenticated(id, null,
            List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT")));
    }

    @Test
    void operationsDeriveOwnerFromAuthentication() {
        when(repository.findTitleIds(42L)).thenReturn(List.of(7L));
        assertEquals(List.of(7L), service.list(account(42)));
        when(accounts.lockById(42L)).thenReturn(Optional.of(mock(Account.class)));
        when(accounts.lockById(43L)).thenReturn(Optional.of(mock(Account.class)));
        service.remove(account(42), 7L);
        service.remove(account(43), 7L);
        verify(repository).findTitleIds(42L);
        var order = inOrder(accounts, repository);
        order.verify(accounts).lockById(42L);
        order.verify(repository).removeTitle(42L, 7L);
        order.verify(accounts).lockById(43L);
        order.verify(repository).removeTitle(43L, 7L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsMissingUnauthenticatedOrWrongRoleBeforeDatabaseAccess() {
        assertThrows(AccessDeniedException.class, () -> service.list(null));
        assertThrows(AccessDeniedException.class, () -> service.list(
            UsernamePasswordAuthenticationToken.unauthenticated(42L, null)));
        assertThrows(AccessDeniedException.class, () -> service.remove(
            UsernamePasswordAuthenticationToken.authenticated(42L, null, List.of()), 7L));
        assertThrows(AccessDeniedException.class, () -> service.list(account(0)));
        assertThrows(AccessDeniedException.class, () -> service.list(
            UsernamePasswordAuthenticationToken.authenticated("42", null,
                List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT")))));
        verifyNoInteractions(repository, accounts);
    }

    @Test
    void missingAccountDoesNotDelete() {
        when(accounts.lockById(42L)).thenReturn(Optional.empty());
        service.remove(account(42), 7L);
        verify(accounts).lockById(42L);
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsInvalidTitleBeforeDeletion() {
        assertThrows(IllegalArgumentException.class, () -> service.remove(account(42), null));
        assertThrows(IllegalArgumentException.class, () -> service.remove(account(42), 0L));
        verifyNoInteractions(repository, accounts);
    }
    @Test
    void addChecksCatalogueAndLocksBeforeMembershipAndSave() {
        when(titles.existsById(7L)).thenReturn(true);
        when(accounts.lockById(42L)).thenReturn(Optional.of(mock(Account.class)));
        service.add(account(42), 7L);
        var order = inOrder(titles, accounts, repository);
        order.verify(titles).existsById(7L);
        order.verify(accounts).lockById(42L);
        order.verify(repository).existsByAccount_IdAndTitleId(42L, 7L);
        order.verify(repository).save(argThat(entry -> entry.getTitleId().equals(7L)));
    }

    @Test
    void existingMembershipIsNotInsertedAgain() {
        when(titles.existsById(7L)).thenReturn(true);
        when(accounts.lockById(42L)).thenReturn(Optional.of(mock(Account.class)));
        when(repository.existsByAccount_IdAndTitleId(42L, 7L)).thenReturn(true);
        service.add(account(42), 7L);
        verify(repository, never()).save(any());
    }

    @Test
    void addRejectsInvalidUnknownAndStaleIdentity() {
        assertThrows(AccessDeniedException.class, () -> service.add(null, 7L));
        assertThrows(IllegalArgumentException.class, () -> service.add(account(42), 0L));
        verifyNoInteractions(titles, accounts, repository);
        assertThrows(java.util.NoSuchElementException.class, () -> service.add(account(42), 7L));
        verifyNoInteractions(accounts, repository);
        when(titles.existsById(7L)).thenReturn(true);
        when(accounts.lockById(42L)).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.add(account(42), 7L));
        verifyNoInteractions(repository);
    }
}
