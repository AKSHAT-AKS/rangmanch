package com.rangmanch.account;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class AccountPersistenceTest {
    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AccountRepository accounts;

    @Test
    void accountLockFindsExistingRowAndReturnsEmptyForMissingRow() {
        Account account = new Account("lock.demo", "synthetic-encoded-value");
        entityManager.persist(account);
        entityManager.flush();
        Long id = account.getId();
        entityManager.clear();

        assertEquals(id, accounts.lockById(id).orElseThrow().getId());
        assertTrue(accounts.lockById(Long.MAX_VALUE).isEmpty());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional(
        propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void accountLockRequiresCallerTransaction() {
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
            () -> accounts.lockById(1L));
    }

    @Test
    void persistsNormalizedLoginAndGeneratedIdentity() {
        Account account = new Account("  DEMO.User  ", "synthetic-encoded-value");
        entityManager.persist(account);
        entityManager.flush();
        Long id = account.getId();
        assertNotNull(id);
        entityManager.clear();

        Account loaded = entityManager.find(Account.class, id);
        assertEquals("demo.user", loaded.getLogin());
        assertEquals("synthetic-encoded-value", loaded.passwordHash());
    }

    @Test
    void databaseRejectsDuplicateNormalizedLogin() {
        entityManager.persist(new Account("demo.user", "synthetic-encoded-one"));
        entityManager.flush();
        assertThrows(jakarta.persistence.PersistenceException.class, () -> {
            entityManager.persist(new Account(" DEMO.USER ", "synthetic-encoded-two"));
            entityManager.flush();
        });
    }
}
