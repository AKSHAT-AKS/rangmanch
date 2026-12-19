package com.rangmanch.account;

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
class AccountRegistrationTest {
    @Autowired AccountRegistration registration;
    @Autowired AccountRepository accounts;
    @Autowired AccountCredentials credentials;

    @Test
    void registersHashedAccountAndRejectsDuplicateWithoutOverwriting() {
        String login = "synthetic.registration";
        String password = "synthetic-password-one";
        try {
            Long id = registration.register(" SYNTHETIC.REGISTRATION ", password);
            Account saved = accounts.findByLogin(login).orElseThrow();
            assertEquals(id, saved.getId());
            assertNotEquals(password, saved.passwordHash());
            assertTrue(credentials.matches(saved, password));

            assertThrows(DataIntegrityViolationException.class,
                () -> registration.register(login, "synthetic-password-two"));

            Account unchanged = accounts.findByLogin(login).orElseThrow();
            assertEquals(id, unchanged.getId());
            assertEquals(saved.passwordHash(), unchanged.passwordHash());
        } finally {
            accounts.findByLogin(login).ifPresent(accounts::delete);
        }
    }

    @Test
    void invalidPasswordDoesNotCreateAccount() {
        assertThrows(IllegalArgumentException.class,
            () -> registration.register("synthetic.invalid", "short"));
        assertTrue(accounts.findByLogin("synthetic.invalid").isEmpty());
    }
}
