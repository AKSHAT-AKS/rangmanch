package com.rangmanch.account;

import java.util.Optional;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountLoginGateTest {
    @Test
    void rejectsExcessWorkAndRecoversAfterCompletion() throws Exception {
        AccountAuthentication authentication = mock(AccountAuthentication.class);
        CountDownLatch entered = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        when(authentication.authenticate("synthetic.user", "synthetic-password"))
            .thenAnswer(invocation -> {
                entered.countDown();
                if (!release.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("test release timed out");
                }
                return Optional.of(1L);
            });
        AccountLoginGate gate = new AccountLoginGate(authentication);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            var first = workers.submit(() -> gate.authenticate("synthetic.user", "synthetic-password"));
            var second = workers.submit(() -> gate.authenticate("synthetic.user", "synthetic-password"));
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            assertThrows(AccountLoginGate.Busy.class,
                () -> gate.authenticate("synthetic.excess", "synthetic-password"));
            verify(authentication, never()).authenticate("synthetic.excess", "synthetic-password");
            release.countDown();
            assertEquals(Optional.of(1L), first.get(5, TimeUnit.SECONDS));
            assertEquals(Optional.of(1L), second.get(5, TimeUnit.SECONDS));
            assertEquals(Optional.of(1L), gate.authenticate("synthetic.user", "synthetic-password"));
        } finally {
            release.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void releasesPermitsEvenWhenVerificationThrows() {
        AccountAuthentication authentication = mock(AccountAuthentication.class);
        when(authentication.authenticate("synthetic.user", "synthetic-password"))
            .thenThrow(new IllegalStateException("synthetic failure"))
            .thenThrow(new IllegalStateException("synthetic failure"))
            .thenReturn(Optional.empty());
        AccountLoginGate gate = new AccountLoginGate(authentication);
        for (int i = 0; i < 2; i++) {
            assertThrows(IllegalStateException.class,
                () -> gate.authenticate("synthetic.user", "synthetic-password"));
        }
        assertEquals(Optional.empty(), gate.authenticate("synthetic.user", "synthetic-password"));
    }
}
