package com.rangmanch.account;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import static org.junit.jupiter.api.Assertions.*;

/** AI-assisted database constraint and owner-scoping tests using synthetic rows. */
@DataJpaTest
class AccountWatchlistPersistenceTest {
    @Autowired EntityManager em;

    private Account account(String login) {
        var account = new Account(login, "synthetic-encoded-value");
        em.persist(account);
        return account;
    }

    @Test
    void sameTitleCanBelongToDifferentAccountsAndQueriesRemainScoped() {
        var first = account("synthetic.watch.first");
        var second = account("synthetic.watch.second");
        em.persist(new AccountWatchlistEntry(first, 1L));
        em.persist(new AccountWatchlistEntry(second, 1L));
        em.persist(new AccountWatchlistEntry(second, 2L));
        em.flush();
        em.clear();
        var titles = em.createQuery(
            "select w.titleId from AccountWatchlistEntry w where w.account.id = :owner order by w.titleId", Long.class);
        assertEquals(java.util.List.of(1L), titles.setParameter("owner", first.getId()).getResultList());
        assertEquals(java.util.List.of(1L, 2L), titles.setParameter("owner", second.getId()).getResultList());
    }

    @Test
    void duplicateTitleForSameAccountIsRejectedByDatabase() {
        var owner = account("synthetic.watch.duplicate");
        em.persist(new AccountWatchlistEntry(owner, 1L));
        em.flush();
        assertThrows(PersistenceException.class, () -> {
            em.persist(new AccountWatchlistEntry(owner, 1L));
            em.flush();
        });
    }

    @Test
    void invalidTitleIsRejectedBeforePersistence() {
        var owner = account("synthetic.watch.invalid");
        assertThrows(IllegalArgumentException.class, () -> new AccountWatchlistEntry(owner, 0L));
        assertThrows(IllegalArgumentException.class, () -> new AccountWatchlistEntry(owner, null));
    }
}
