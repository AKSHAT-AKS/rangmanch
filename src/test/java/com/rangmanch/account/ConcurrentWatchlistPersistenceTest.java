package com.rangmanch.account;

import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** AI-assisted test of the persistence protocol, not an HTTP or service test. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConcurrentWatchlistPersistenceTest {
    @Autowired AccountRepository accounts;
    @Autowired AccountWatchlistRepository watchlists;
    @Autowired PlatformTransactionManager manager;

    @Test
    void concurrentMembershipChecksUnderAccountLockInsertOnlyOnce() throws Exception {
        Long owner = accounts.saveAndFlush(
            new Account("synthetic.concurrent.watch", "synthetic-encoded-value")).getId();
        var workers = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            Future<Boolean> first = workers.submit(() -> insert(start, owner));
            Future<Boolean> second = workers.submit(() -> insert(start, owner));
            boolean a = first.get(20, TimeUnit.SECONDS);
            boolean b = second.get(20, TimeUnit.SECONDS);
            assertTrue(a ^ b, "exactly one transaction should insert");
            assertEquals(List.of(7L), watchlists.findTitleIds(owner));
        } finally {
            workers.shutdownNow();
            if (workers.awaitTermination(20, TimeUnit.SECONDS)) {
                new TransactionTemplate(manager).executeWithoutResult(status -> {
                    accounts.lockById(owner).orElseThrow();
                    watchlists.removeTitle(owner, 7L);
                    accounts.deleteById(owner);
                });
            } else {
                fail("watchlist workers did not terminate");
            }
        }
    }

    private boolean insert(CyclicBarrier start, Long owner) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        var transaction = new TransactionTemplate(manager);
        transaction.setIsolationLevel(TransactionTemplate.ISOLATION_READ_COMMITTED);
        return Boolean.TRUE.equals(transaction.execute(status -> {
            Account account = accounts.lockById(owner).orElseThrow();
            if (watchlists.existsByAccount_IdAndTitleId(owner, 7L)) {
                return false;
            }
            watchlists.save(new AccountWatchlistEntry(account, 7L));
            return true;
        }));
    }
}
