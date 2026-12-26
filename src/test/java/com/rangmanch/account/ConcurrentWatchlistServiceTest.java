package com.rangmanch.account;

import com.rangmanch.title.Title;
import com.rangmanch.title.TitleType;
import com.rangmanch.title.TitleRepository;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** AI-assisted integration test of the actual service proxy and committed database state. */
@DataJpaTest
@Import(AccountWatchlistService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConcurrentWatchlistServiceTest {
    @Autowired AccountRepository accounts;
    @Autowired TitleRepository titles;
    @Autowired AccountWatchlistService service;

    private UsernamePasswordAuthenticationToken auth(Long owner) {
        return UsernamePasswordAuthenticationToken.authenticated(owner, null,
            List.of(new SimpleGrantedAuthority("ROLE_ACCOUNT")));
    }

    @Test
    void concurrentAddsAreIdempotentAndRemovalIsOwnerScoped() throws Exception {
        Long title = titles.saveAndFlush(new Title("Synthetic service concurrency fixture",
            TitleType.MOVIE, 2020, "Synthetic", "Test fixture")).getId();
        Long first = accounts.saveAndFlush(new Account("synthetic.service.first", "synthetic-encoded-value")).getId();
        Long second = accounts.saveAndFlush(new Account("synthetic.service.second", "synthetic-encoded-value")).getId();
        var workers = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            Callable<Void> add = () -> {
                start.await(10, TimeUnit.SECONDS);
                service.add(auth(first), title);
                return null;
            };
            Future<Void> a = workers.submit(add);
            Future<Void> b = workers.submit(add);
            a.get(20, TimeUnit.SECONDS);
            b.get(20, TimeUnit.SECONDS);
            assertEquals(List.of(title), service.list(auth(first)));
            service.add(auth(second), title);
            service.remove(auth(first), title);
            service.remove(auth(first), title);
            assertTrue(service.list(auth(first)).isEmpty());
            assertEquals(List.of(title), service.list(auth(second)));
        } finally {
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(20, TimeUnit.SECONDS));
            service.remove(auth(first), title);
            service.remove(auth(second), title);
            accounts.deleteById(first);
            accounts.deleteById(second);
            titles.deleteById(title);
        }
    }

    @Test
    void competingAddAndRemovePreserveMembershipInvariant() throws Exception {
        Long title = titles.saveAndFlush(new Title("Synthetic competing mutation fixture",
            TitleType.MOVIE, 2020, "Synthetic", "Test fixture")).getId();
        Long owner = accounts.saveAndFlush(new Account("synthetic.service.race", "synthetic-encoded-value")).getId();
        var workers = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 5; round++) {
                service.remove(auth(owner), title);
                var start = new CyclicBarrier(2);
                Future<Void> add = workers.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    service.add(auth(owner), title);
                    return null;
                });
                Future<Void> remove = workers.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    service.remove(auth(owner), title);
                    return null;
                });
                add.get(20, TimeUnit.SECONDS);
                remove.get(20, TimeUnit.SECONDS);
                // Either serial order is legal; duplicates and failed transactions are not.
                List<Long> result = service.list(auth(owner));
                assertTrue(result.isEmpty() || result.equals(List.of(title)));
                // A subsequent mutation must still work after both transactions finish.
                service.add(auth(owner), title);
                assertEquals(List.of(title), service.list(auth(owner)));
            }
        } finally {
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(20, TimeUnit.SECONDS));
            service.remove(auth(owner), title);
            accounts.deleteById(owner);
            titles.deleteById(title);
        }
    }
}
