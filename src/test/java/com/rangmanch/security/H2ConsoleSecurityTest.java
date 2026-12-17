package com.rangmanch.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.autoconfigure.h2.H2ConsoleProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:console_security_test")
class H2ConsoleSecurityTest {
    @Autowired private TestRestTemplate http;
    @Autowired private ApplicationContext context;

    @Test
    void administrationConsoleIsNotRegisteredByDefault() {
        assertThat(context.getBeansOfType(H2ConsoleProperties.class)).isEmpty();
        assertThat(http.getForEntity("/h2-console/", String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(http.getForEntity("/", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }
}
