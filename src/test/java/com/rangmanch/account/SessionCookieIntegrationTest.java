package com.rangmanch.account;

import jakarta.servlet.SessionTrackingMode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:session-cookie-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "server.servlet.session.cookie.secure=true"
})
@Import(SessionCookieIntegrationTest.ProbeConfiguration.class)
class SessionCookieIntegrationTest {
    @Autowired TestRestTemplate http;

    @Test
    void embeddedServerEnforcesSessionCookiePolicy() {
        var response = http.getForEntity("/__test/session-cookie", String.class);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("cookie-only:900", response.getBody());
        var cookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertNotNull(cookies);
        String cookie = cookies.stream()
            .filter(value -> value.startsWith("JSESSIONID="))
            .findFirst().orElseThrow();
        var attributes = Arrays.stream(cookie.split(";"))
            .skip(1).map(String::trim).map(value -> value.toLowerCase(Locale.ROOT))
            .toList();
        assertTrue(attributes.contains("httponly"));
        assertTrue(attributes.contains("secure"));
        assertTrue(attributes.contains("samesite=lax"));
    }

    @Test
    void urlSessionIdentifierCannotResumeExistingSession() {
        var first = http.getForEntity("/__test/session-cookie", String.class);
        assertEquals(200, first.getStatusCode().value());
        String original = sessionId(first.getHeaders());

        var second = http.getForEntity(
            "/__test/session-cookie;jsessionid=" + original, String.class);
        assertEquals(200, second.getStatusCode().value());
        assertNotEquals(original, sessionId(second.getHeaders()),
            "URL session identifiers must not resume an existing session");
    }

    private static String sessionId(HttpHeaders headers) {
        var cookies = headers.get(HttpHeaders.SET_COOKIE);
        assertNotNull(cookies);
        return cookies.stream()
            .filter(value -> value.startsWith("JSESSIONID="))
            .map(value -> value.split(";", 2)[0].substring("JSESSIONID=".length()))
            .findFirst().orElseThrow();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProbeConfiguration {
        @Bean Probe sessionCookieProbe() { return new Probe(); }
    }

    @RestController
    static class Probe {
        @GetMapping("/__test/session-cookie")
        String session(HttpServletRequest request, HttpServletResponse response) {
            var session = request.getSession(true);
            boolean cookieOnly = request.getServletContext().getEffectiveSessionTrackingModes()
                .equals(Set.of(SessionTrackingMode.COOKIE));
            return (cookieOnly ? "cookie-only:" : "unexpected-tracking:")
                + session.getMaxInactiveInterval();
        }
    }
}
