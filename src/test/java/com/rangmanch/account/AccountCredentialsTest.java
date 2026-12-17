package com.rangmanch.account;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountCredentialsTest {
    private final AccountCredentials credentials = new AccountCredentials();

    @Test
    void hashesWithIndependentSaltsAndVerifiesPasswords() {
        String password = "synthetic-test-password";
        Account first = credentials.create(" Demo.User ", password);
        Account second = credentials.create("demo.other", password);
        assertEquals("demo.user", first.getLogin());
        assertNotEquals(password, first.passwordHash());
        assertNotEquals(first.passwordHash(), second.passwordHash());
        assertTrue(credentials.matches(first, password));
        assertTrue(credentials.matches(second, password));
        assertFalse(credentials.matches(first, "incorrect-password"));
        assertFalse(credentials.matches(first, null));
    }

    @Test
    void rejectsInvalidPasswordsBeforeHashing() {
        for (String password : new String[] {null, "", "short", " ".repeat(12),
                "a".repeat(73), "é".repeat(37), "synthetic\0password"}) {
            assertThrows(IllegalArgumentException.class,
                () -> credentials.create("demo.user", password));
        }
    }

    @Test
    void acceptsExactByteLimitWithoutTruncating() {
        String password = "é".repeat(36);
        Account account = credentials.create("demo.user", password);
        assertTrue(credentials.matches(account, password));
        assertFalse(credentials.matches(account, password + "x"));
    }
}
