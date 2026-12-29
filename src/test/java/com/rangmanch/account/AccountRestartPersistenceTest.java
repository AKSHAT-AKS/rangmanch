package com.rangmanch.account;

import com.rangmanch.RangmanchApplication;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

/** AI-assisted regression: closing the application must not erase account data. */
class AccountRestartPersistenceTest {
    @TempDir Path directory;

    @Test
    void accountAndPasswordHashSurviveApplicationRestart() {
        String url = System.getenv().getOrDefault("RANGMANCH_TEST_JDBC_URL",
            "jdbc:h2:file:" + directory.resolve("accounts").toAbsolutePath());
        String password = "synthetic-restart-password";
        Long id;
        String hash;
        try (var first = start(url)) {
            id = first.getBean(AccountRegistration.class).register("synthetic.restart", password);
            hash = first.getBean(AccountRepository.class).findById(id).orElseThrow().passwordHash();
            assertNotEquals(password, hash);
        }
        try (var second = start(url)) {
            var repository = second.getBean(AccountRepository.class);
            var restored = repository.findByLogin("synthetic.restart").orElseThrow();
            assertEquals(id, restored.getId());
            assertEquals(hash, restored.passwordHash());
            assertTrue(new BCryptPasswordEncoder().matches(password, restored.passwordHash()));
            assertFalse(new BCryptPasswordEncoder().matches("wrong-password", restored.passwordHash()));
        }
    }

    private ConfigurableApplicationContext start(String url) {
        return new SpringApplicationBuilder(RangmanchApplication.class)
            .web(WebApplicationType.NONE)
            .run("--spring.datasource.url=" + url,
                "--spring.datasource.username=" + System.getenv().getOrDefault("RANGMANCH_TEST_DB_USER", "sa"),
                "--spring.datasource.password=" + System.getenv().getOrDefault("RANGMANCH_TEST_DB_PASSWORD", ""),
                "--spring.jpa.hibernate.ddl-auto=update",
                "--spring.h2.console.enabled=false");
    }
}
