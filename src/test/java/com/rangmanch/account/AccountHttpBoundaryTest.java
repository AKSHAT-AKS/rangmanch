package com.rangmanch.account;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** AI-assisted regression tests exercising the actual servlet filter chain. */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:account-http-boundary;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@ActiveProfiles("account-http")
@AutoConfigureMockMvc
class AccountHttpBoundaryTest {
    @Autowired MockMvc mvc;

    @Test
    void anonymousAccountIdentityRequiresAuthentication() throws Exception {
        mvc.perform(get("/account/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedIdentityReturnsOnlyAccountIdAndIsNotCacheable() throws Exception {
        var context = org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
        context.setAuthentication(org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
            42L, null, java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ACCOUNT"))));
        var session = new org.springframework.mock.web.MockHttpSession();
        session.setAttribute(org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        mvc.perform(get("/account/me").session(session))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(content().json("{\"accountId\":42}", true));
    }

    @Test
    void csrfBootstrapIsNonCacheableAndBoundToSession() throws Exception {
        var result = mvc.perform(get("/account/csrf"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) result.getRequest().getSession(false);
        org.junit.jupiter.api.Assertions.assertNotNull(session);
        var token = new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(result.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/account/login").session(session)
            .header("X-CSRF-TOKEN", token)
            .param("username", "synthetic.nonexistent")
            .param("password", "synthetic-password"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/account/login")
            .header("X-CSRF-TOKEN", token)
            .param("username", "synthetic.nonexistent")
            .param("password", "synthetic-password"))
            .andExpect(status().isForbidden());
    }

    @Autowired AccountRegistration registration;
    @Autowired AccountRepository accounts;

    @Test
    void persistedAccountLoginRotatesSessionAndLogoutRevokesIdentity() throws Exception {
        String login = "synthetic.http.lifecycle";
        String password = "synthetic-lifecycle-password";
        Long id = registration.register(login, password);
        try {
            var bootstrap = mvc.perform(get("/account/csrf"))
                .andExpect(status().isOk()).andReturn();
            var session = (org.springframework.mock.web.MockHttpSession)
                bootstrap.getRequest().getSession(false);
            org.junit.jupiter.api.Assertions.assertNotNull(session);
            String anonymousId = session.getId();
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            String oldToken = mapper.readTree(bootstrap.getResponse().getContentAsString())
                .get("token").asText();

            var authenticated = mvc.perform(post("/account/login").session(session)
                .header("X-CSRF-TOKEN", oldToken)
                .param("username", login).param("password", password))
                .andExpect(status().isNoContent()).andReturn();
            var loggedIn = (org.springframework.mock.web.MockHttpSession)
                authenticated.getRequest().getSession(false);
            org.junit.jupiter.api.Assertions.assertNotNull(loggedIn);
            org.junit.jupiter.api.Assertions.assertNotEquals(anonymousId, loggedIn.getId());
            mvc.perform(get("/account/me").session(loggedIn))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(id.intValue()));

            mvc.perform(post("/account/logout").session(loggedIn)
                .header("X-CSRF-TOKEN", oldToken))
                .andExpect(status().isForbidden());
            var refreshed = mvc.perform(get("/account/csrf").session(loggedIn))
                .andExpect(status().isOk()).andReturn();
            String freshToken = mapper.readTree(refreshed.getResponse().getContentAsString())
                .get("token").asText();
            mvc.perform(post("/account/logout").session(loggedIn)
                .header("X-CSRF-TOKEN", freshToken))
                .andExpect(status().isNoContent());
            org.junit.jupiter.api.Assertions.assertTrue(loggedIn.isInvalid());
            mvc.perform(get("/account/me")).andExpect(status().isUnauthorized());
        } finally {
            accounts.deleteById(id);
        }
    }

    @Test
    void independentSessionsKeepTheirOwnIdentityAndLogoutIsLocal() throws Exception {
        String password = "synthetic-isolation-password";
        Long first = registration.register("synthetic.isolation.first", password);
        try {
            Long second = registration.register("synthetic.isolation.second", password);
            try {
                var a = loginSession("synthetic.isolation.first", password);
                var b = loginSession("synthetic.isolation.second", password);
                org.junit.jupiter.api.Assertions.assertNotEquals(a.getId(), b.getId());
                mvc.perform(get("/account/me").session(a))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.accountId").value(first.intValue()));
                mvc.perform(get("/account/me").session(b))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.accountId").value(second.intValue()));
                mvc.perform(get("/account/me")).andExpect(status().isUnauthorized());
                var tokenResponse = mvc.perform(get("/account/csrf").session(a))
                    .andExpect(status().isOk()).andReturn();
                String token = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(tokenResponse.getResponse().getContentAsString()).get("token").asText();
                mvc.perform(post("/account/logout").session(a).header("X-CSRF-TOKEN", token))
                    .andExpect(status().isNoContent());
                org.junit.jupiter.api.Assertions.assertTrue(a.isInvalid());
                mvc.perform(get("/account/me").session(b))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.accountId").value(second.intValue()));
            } finally {
                accounts.deleteById(second);
            }
        } finally {
            accounts.deleteById(first);
        }
    }

    private org.springframework.mock.web.MockHttpSession loginSession(String login, String password) throws Exception {
        var bootstrap = mvc.perform(get("/account/csrf")).andExpect(status().isOk()).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) bootstrap.getRequest().getSession(false);
        org.junit.jupiter.api.Assertions.assertNotNull(session);
        String token = new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(bootstrap.getResponse().getContentAsString()).get("token").asText();
        var result = mvc.perform(post("/account/login").session(session)
            .header("X-CSRF-TOKEN", token).param("username", login).param("password", password))
            .andExpect(status().isNoContent()).andReturn();
        return (org.springframework.mock.web.MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void loginWithoutCsrfIsRejectedBeforeAuthentication() throws Exception {
        mvc.perform(post("/account/login")
            .param("username", "synthetic.user")
            .param("password", "synthetic-password"))
            .andExpect(status().isForbidden());
    }

    @Test
    void logoutWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/account/logout")).andExpect(status().isForbidden());
    }

    @Test
    void publicHomeRemainsAccessibleWithAccountProfileEnabled() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
    }
    @Autowired AccountWatchlistRepository watchlists;
    @Autowired com.rangmanch.title.TitleRepository titles;

    @Test
    void anonymousWatchlistMutationsRequireAuthenticationEvenWithValidCsrf() throws Exception {
        Long title = titles.saveAndFlush(new com.rangmanch.title.Title(
            "Synthetic anonymous mutation fixture", com.rangmanch.title.TitleType.MOVIE,
            2020, "Synthetic", "Test fixture")).getId();
        try {
            var bootstrap = mvc.perform(get("/account/csrf"))
                .andExpect(status().isOk()).andReturn();
            var session = (org.springframework.mock.web.MockHttpSession)
                bootstrap.getRequest().getSession(false);
            org.junit.jupiter.api.Assertions.assertNotNull(session);
            String token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(bootstrap.getResponse().getContentAsString()).get("token").asText();
            mvc.perform(put("/account/watchlist/" + title).session(session))
                .andExpect(status().isForbidden());
            mvc.perform(delete("/account/watchlist/" + title).session(session))
                .andExpect(status().isForbidden());
            mvc.perform(put("/account/watchlist/" + title).session(session)
                .header("X-CSRF-TOKEN", token))
                .andExpect(status().isUnauthorized());
            mvc.perform(delete("/account/watchlist/" + title).session(session)
                .header("X-CSRF-TOKEN", token))
                .andExpect(status().isUnauthorized());
        } finally {
            titles.deleteById(title);
        }
    }

    @Test
    void watchlistReadIsOwnerScopedAndIgnoresSpoofedOwner() throws Exception {
        String password = "synthetic-watchlist-password";
        Long first = registration.register("synthetic.watchlist.first", password);
        try {
            Long second = registration.register("synthetic.watchlist.second", password);
            try {
                watchlists.save(new AccountWatchlistEntry(accounts.findById(first).orElseThrow(), 12L));
                watchlists.save(new AccountWatchlistEntry(accounts.findById(first).orElseThrow(), 3L));
                watchlists.save(new AccountWatchlistEntry(accounts.findById(second).orElseThrow(), 99L));
                var a = loginSession("synthetic.watchlist.first", password);
                var b = loginSession("synthetic.watchlist.second", password);
                mvc.perform(get("/account/watchlist")).andExpect(status().isUnauthorized());
                mvc.perform(get("/account/watchlist").session(a).param("accountId", second.toString()))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(content().json("[3,12]", true));
                mvc.perform(get("/account/watchlist").session(b))
                    .andExpect(status().isOk()).andExpect(content().json("[99]", true));
                var csrf = mvc.perform(get("/account/csrf").session(a))
                    .andExpect(status().isOk()).andReturn();
                String token = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(csrf.getResponse().getContentAsString()).get("token").asText();
                // Missing CSRF tokens must still prevent item mutations.
                mvc.perform(put("/account/watchlist/99").session(a))
                    .andExpect(status().isForbidden());
                mvc.perform(delete("/account/watchlist/99").session(a))
                    .andExpect(status().isForbidden());
                mvc.perform(put("/account/watchlist/0").session(a).header("X-CSRF-TOKEN", token))
                    .andExpect(status().isBadRequest());
                mvc.perform(delete("/account/watchlist/99").session(a).header("X-CSRF-TOKEN", token)
                    .param("accountId", second.toString()))
                    .andExpect(status().isNoContent());
                mvc.perform(get("/account/watchlist").session(a))
                    .andExpect(content().json("[3,12]", true));
                mvc.perform(get("/account/watchlist").session(b))
                    .andExpect(content().json("[99]", true));
                Long title = titles.saveAndFlush(new com.rangmanch.title.Title(
                    "Synthetic HTTP mutation fixture", com.rangmanch.title.TitleType.MOVIE,
                    2020, "Synthetic", "Test fixture")).getId();
                try {
                    for (int i = 0; i < 2; i++) {
                        mvc.perform(put("/account/watchlist/" + title).session(a)
                            .header("X-CSRF-TOKEN", token).param("accountId", second.toString()))
                            .andExpect(status().isNoContent());
                    }
                    org.junit.jupiter.api.Assertions.assertTrue(
                        watchlists.existsByAccount_IdAndTitleId(first, title));
                    org.junit.jupiter.api.Assertions.assertFalse(
                        watchlists.existsByAccount_IdAndTitleId(second, title));
                    for (int i = 0; i < 2; i++) {
                        mvc.perform(delete("/account/watchlist/" + title).session(a)
                            .header("X-CSRF-TOKEN", token)).andExpect(status().isNoContent());
                    }
                    org.junit.jupiter.api.Assertions.assertFalse(
                        watchlists.existsByAccount_IdAndTitleId(first, title));
                } finally {
                    watchlists.removeTitle(first, title);
                    watchlists.removeTitle(second, title);
                    titles.deleteById(title);
                }
                mvc.perform(post("/account/watchlist").session(a).header("X-CSRF-TOKEN", token))
                    .andExpect(status().isForbidden());
                mvc.perform(delete("/account/watchlist").session(a).header("X-CSRF-TOKEN", token))
                    .andExpect(status().isForbidden());
            } finally {
                watchlists.removeTitle(second, 99L);
                accounts.deleteById(second);
            }
        } finally {
            watchlists.removeTitle(first, 12L);
            watchlists.removeTitle(first, 3L);
            accounts.deleteById(first);
        }
    }

}
