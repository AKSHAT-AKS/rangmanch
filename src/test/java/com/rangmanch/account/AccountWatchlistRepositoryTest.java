package com.rangmanch.account;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** AI-assisted regression coverage with synthetic accounts. */
@DataJpaTest
class AccountWatchlistRepositoryTest {
    @Autowired EntityManager em;
    @Autowired AccountWatchlistRepository watchlists;

    private Long owner(String login) {
        var account = new Account(login, "synthetic-encoded-value");
        em.persist(account);
        return account.getId();
    }

    @Test
    void removalIsScopedToOwnerAndTitleAndCanBeRepeated() {
        Long first = owner("synthetic.repo.first");
        Long second = owner("synthetic.repo.second");
        watchlists.save(new AccountWatchlistEntry(em.getReference(Account.class, first), 2L));
        watchlists.save(new AccountWatchlistEntry(em.getReference(Account.class, first), 1L));
        watchlists.save(new AccountWatchlistEntry(em.getReference(Account.class, second), 1L));
        watchlists.save(new AccountWatchlistEntry(em.getReference(Account.class, second), 3L));
        em.flush();
        assertEquals(List.of(1L, 2L), watchlists.findTitleIds(first));
        assertEquals(0, watchlists.removeTitle(first, 3L));
        assertEquals(1, watchlists.removeTitle(first, 1L));
        assertEquals(0, watchlists.removeTitle(first, 1L));
        assertEquals(List.of(2L), watchlists.findTitleIds(first));
        assertEquals(List.of(1L, 3L), watchlists.findTitleIds(second));
    }
}
