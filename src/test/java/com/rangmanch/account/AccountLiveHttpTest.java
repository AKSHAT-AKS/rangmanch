package com.rangmanch.account;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

/** AI-assisted real HTTP integration test; no mocked servlet or browser. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:account-live-http;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "server.servlet.session.cookie.secure=false"
})
@ActiveProfiles("account-http")
class AccountLiveHttpTest {
    @LocalServerPort int port;
    @Autowired AccountRegistration registration;
    @Autowired AccountRepository accounts;
    @Autowired ObjectMapper mapper;

    @Test
    void realHttpLoginAndLogoutRespectIndependentCookieJars() throws Exception {
        Long id = registration.register("synthetic.live.http", "synthetic-live-password");
        try {
            var jar = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            var client = HttpClient.newBuilder().cookieHandler(jar).build();
            var outsider = HttpClient.newHttpClient();
            assertEquals(401, get(client, "/account/me").statusCode());
            var bootstrap = get(client, "/account/csrf");
            assertEquals(200, bootstrap.statusCode());
            String token = mapper.readTree(bootstrap.body()).get("token").asText();
            String anonymous = sessionId(jar);
            assertEquals(204, post(client, "/account/login", token,
                "username=synthetic.live.http&password=synthetic-live-password").statusCode());
            assertNotEquals(anonymous, sessionId(jar));
            var identity = get(client, "/account/me");
            assertEquals(200, identity.statusCode());
            assertEquals(id.longValue(), mapper.readTree(identity.body()).get("accountId").asLong());
            assertEquals(401, get(outsider, "/account/me").statusCode());
            assertEquals(200, get(client, "/account/watchlist").statusCode());
            assertEquals(403, post(client, "/account/logout", token, "").statusCode());
            var fresh = get(client, "/account/csrf");
            assertEquals(200, fresh.statusCode());
            assertEquals(204, post(client, "/account/logout",
                mapper.readTree(fresh.body()).get("token").asText(), "").statusCode());
            assertEquals(401, get(client, "/account/me").statusCode());
        } finally {
            accounts.deleteById(id);
        }
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
        named = "RANGMANCH_LIVE_BROWSER", matches = "true")
    void chromiumUsesDisposableSpringServer() throws Exception {
        String username = "synthetic.live.browser";
        String password = "synthetic-browser-password";
        Long id = registration.register(username, password);
        Process child = null;
        try {
            var builder = new ProcessBuilder("python", "tests/account_live_browser.py",
                "--origin", "http://127.0.0.1:" + port).inheritIO();
            builder.environment().put("RANGMANCH_TEST_USERNAME", username);
            builder.environment().put("RANGMANCH_TEST_PASSWORD", password);
            child = builder.start();
            assertTrue(child.waitFor(90, java.util.concurrent.TimeUnit.SECONDS),
                "Live Chromium test timed out");
            assertEquals(0, child.exitValue(), "Live Chromium test failed");
        } finally {
            if (child != null && child.isAlive()) {
                child.destroyForcibly();
                child.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
            }
            accounts.deleteById(id);
        }
    }

    private String sessionId(CookieManager jar) {
        return jar.getCookieStore().getCookies().stream()
            .filter(cookie -> cookie.getName().equals("JSESSIONID"))
            .findFirst().orElseThrow().getValue();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(java.time.Duration.ofSeconds(10));
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        return client.send(request(path).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(HttpClient client, String path, String token, String body)
        throws Exception {
        return client.send(request(path).header("X-CSRF-TOKEN", token)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
