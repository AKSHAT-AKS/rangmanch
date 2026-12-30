package com.rangmanch.account;

import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import({AccountRegistration.class, AccountCredentials.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConcurrentAccountRegistrationTest {
    @Autowired AccountRegistration registration;
    @Autowired AccountRepository accounts;
    @Autowired AccountCredentials credentials;

    @Test
    void concurrentNormalizedDuplicatesHaveExactlyOneWinner() throws Exception {
        String login = "synthetic.concurrent";
        String first = "synthetic-password-first";
        String second = "synthetic-password-second";
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CyclicBarrier start = new CyclicBarrier(2);
        try {
            Future<Long> a = workers.submit(() -> attempt(start, " SYNTHETIC.CONCURRENT ", first));
            Future<Long> b = workers.submit(() -> attempt(start, login, second));
            Long firstId = a.get(30, TimeUnit.SECONDS);
            Long secondId = b.get(30, TimeUnit.SECONDS);
            assertTrue((firstId == null) ^ (secondId == null), "exactly one registration must succeed");
            Account saved = accounts.findByLogin(login).orElseThrow();
            assertEquals(firstId != null ? firstId : secondId, saved.getId());
            assertTrue(credentials.matches(saved, firstId != null ? first : second));
            assertFalse(credentials.matches(saved, firstId != null ? second : first));
        } finally {
            workers.shutdownNow();
            if (workers.awaitTermination(30, TimeUnit.SECONDS)) {
                accounts.findByLogin(login).ifPresent(accounts::delete);
            } else {
                fail("registration workers did not terminate");
            }
        }
    }

    private Long attempt(CyclicBarrier start, String login, String password) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            return registration.register(login, password);
        } catch (DataIntegrityViolationException duplicate) {
            return null;
        }
    }
}
