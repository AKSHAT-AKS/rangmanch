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
}
