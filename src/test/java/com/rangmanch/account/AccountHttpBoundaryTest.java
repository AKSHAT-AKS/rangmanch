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
