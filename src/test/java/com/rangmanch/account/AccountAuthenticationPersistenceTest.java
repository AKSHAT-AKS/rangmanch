package com.rangmanch.account;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/** AI-assisted integration coverage using synthetic accounts and real BCrypt. */
@DataJpaTest
@Import({AccountRegistration.class, AccountAuthentication.class, AccountCredentials.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AccountAuthenticationPersistenceTest {
    @Autowired AccountRegistration registration;
    @Autowired AccountAuthentication authentication;
    @Autowired AccountRepository accounts;

    @Test
    void authenticatesCommittedAccountAndRejectsWrongIdentityOrPassword() {
        String login = "synthetic.auth.persistence";
        String password = "synthetic-password-alpha";
        String otherLogin = "synthetic.auth.other";
        String otherPassword = "synthetic-password-beta";
        try {
            Long id = registration.register(login, password);
            Long otherId = registration.register(otherLogin, otherPassword);
            assertNotEquals(id, otherId);
            assertEquals(id, authentication.authenticate(" SYNTHETIC.AUTH.PERSISTENCE ", password).orElseThrow());
            assertEquals(otherId, authentication.authenticate(otherLogin, otherPassword).orElseThrow());
            assertTrue(authentication.authenticate(login, otherPassword).isEmpty());
            assertTrue(authentication.authenticate(otherLogin, password).isEmpty());
            assertTrue(authentication.authenticate("synthetic.auth.missing", password).isEmpty());

            accounts.delete(accounts.findByLogin(login).orElseThrow());
            assertTrue(authentication.authenticate(login, password).isEmpty());
            assertEquals(otherId, authentication.authenticate(otherLogin, otherPassword).orElseThrow());
        } finally {
            accounts.findByLogin(login).ifPresent(accounts::delete);
            accounts.findByLogin(otherLogin).ifPresent(accounts::delete);
        }
    }
}
