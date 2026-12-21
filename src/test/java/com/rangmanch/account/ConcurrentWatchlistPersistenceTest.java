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

    @Test
    void concurrentInsertionsForDifferentOwnersRemainIsolated() throws Exception {
        Long firstOwner = accounts.saveAndFlush(
            new Account("synthetic.watch.first", "synthetic-encoded-value")).getId();
        Long secondOwner = accounts.saveAndFlush(
            new Account("synthetic.watch.second", "synthetic-encoded-value")).getId();
        var workers = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            Future<Boolean> first = workers.submit(() -> insert(start, firstOwner));
            Future<Boolean> second = workers.submit(() -> insert(start, secondOwner));
            assertTrue(first.get(20, TimeUnit.SECONDS));
            assertTrue(second.get(20, TimeUnit.SECONDS));
            assertEquals(List.of(7L), watchlists.findTitleIds(firstOwner));
            assertEquals(List.of(7L), watchlists.findTitleIds(secondOwner));
            new TransactionTemplate(manager).executeWithoutResult(status -> {
                accounts.lockById(firstOwner).orElseThrow();
                assertEquals(1, watchlists.removeTitle(firstOwner, 7L));
            });
            assertTrue(watchlists.findTitleIds(firstOwner).isEmpty());
            assertEquals(List.of(7L), watchlists.findTitleIds(secondOwner));
        } finally {
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(20, TimeUnit.SECONDS));
            for (Long owner : List.of(firstOwner, secondOwner)) {
                new TransactionTemplate(manager).executeWithoutResult(status -> {
                    accounts.lockById(owner).orElseThrow();
                    watchlists.removeTitle(owner, 7L);
                    accounts.deleteById(owner);
                });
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
