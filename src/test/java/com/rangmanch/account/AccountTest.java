package com.rangmanch.account;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountTest {
    @Test
    void normalizesLoginConsistently() {
        assertEquals("demo.user", Account.normalizeLogin("  DEMO.User  "));
    }

    @Test
    void normalizesAsciiLoginIndependentOfDefaultLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("identity", Account.normalizeLogin("IDENTITY"));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void rejectsNullLoginExplicitly() {
        assertThrows(NullPointerException.class, () -> Account.normalizeLogin(null));
    }

    @Test
    void rejectsInvalidLogins() {
        for (String login : new String[]{"", "ab", "demo user", "../demo", "démouser", "demоuser", "a".repeat(81)}) {
            assertThrows(IllegalArgumentException.class, () -> Account.normalizeLogin(login));
        }
    }

    @Test
    void rejectsBlankEncodedPassword() {
        assertThrows(IllegalArgumentException.class, () -> new Account("demo", " "));
    }
}
