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
                "a".repeat(73), "é".repeat(37), "synthetic\\0password"}) {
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

    @Test
    void countsSupplementaryCharactersRatherThanUtf16Units() {
        String symbol = new String(Character.toChars(0x1F642));
        assertThrows(IllegalArgumentException.class,
            () -> credentials.create("demo.user", symbol.repeat(11)));
        String password = symbol.repeat(18);
        Account account = credentials.create("demo.user", password);
        assertTrue(credentials.matches(account, password));
        assertFalse(credentials.matches(account, password + symbol));
        assertFalse(credentials.matches(account, symbol.repeat(17) + "abcd"));
    }

    @Test
    void rejectsUnpairedSurrogatesInsteadOfEncodingReplacementCharacters() {
        String malformed = "synthetic-password" + (char) 0xD800;
        assertThrows(IllegalArgumentException.class,
            () -> credentials.create("demo.user", malformed));
        Account account = credentials.create("demo.user", "synthetic-password?");
        assertFalse(credentials.matches(account, malformed));
    }

    @Test
    void nullAccountNeverAuthenticatesEvenWithValidPassword() {
        assertFalse(credentials.matches(null, "synthetic-test-password"));
    }
}
