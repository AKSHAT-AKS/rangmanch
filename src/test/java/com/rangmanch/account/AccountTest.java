package com.rangmanch.account;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountTest {
    @Test
    void normalizesLoginConsistently() {
        assertEquals("demo.user", Account.normalizeLogin("  DEMO.User  "));
    }

    @Test
    void rejectsInvalidLogins() {
        for (String login : new String[]{"", "ab", "demo user", "../demo", "a".repeat(81)}) {
            assertThrows(IllegalArgumentException.class, () -> Account.normalizeLogin(login));
        }
    }

    @Test
    void rejectsBlankEncodedPassword() {
        assertThrows(IllegalArgumentException.class, () -> new Account("demo", " "));
    }
}
