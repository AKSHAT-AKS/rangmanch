package com.rangmanch.account;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import({AccountAuthentication.class, AccountRegistration.class, AccountCredentials.class})
class AccountAuthenticationTest {
    @Autowired AccountAuthentication authentication;
    @Autowired AccountRegistration registration;

    @Test
    void verifiesPersistedCredentialsUsingNormalizedLogin() {
        String password = "synthetic-authentication-password";
        Long id = registration.register("synthetic.auth", password);
        assertEquals(id, authentication.authenticate(" SYNTHETIC.AUTH ", password).orElseThrow());
        assertTrue(authentication.authenticate("synthetic.auth", "incorrect-password").isEmpty());
        assertTrue(authentication.authenticate("synthetic.missing", password).isEmpty());
    }

    @Test
    void rejectsMalformedCredentialsWithoutReturningIdentity() {
        assertTrue(authentication.authenticate(null, "synthetic-password").isEmpty());
        assertTrue(authentication.authenticate("../invalid", "synthetic-password").isEmpty());
        registration.register("synthetic.invalid-auth", "synthetic-password");
        assertTrue(authentication.authenticate("synthetic.invalid-auth", null).isEmpty());
        assertTrue(authentication.authenticate("synthetic.invalid-auth", "a".repeat(73)).isEmpty());
    }
}
