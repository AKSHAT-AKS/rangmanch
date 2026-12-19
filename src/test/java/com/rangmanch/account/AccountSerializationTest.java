package com.rangmanch.account;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountSerializationTest {
    @Test
    void defaultJacksonSerializationDoesNotExposePasswordHash() throws Exception {
        String hash = "synthetic-encoded-value";
        Account account = new Account(" DEMO.USER ", hash);
        ObjectMapper mapper = new ObjectMapper();
        String json = mapper.writeValueAsString(account);
        JsonNode node = mapper.readTree(json);
        assertEquals("demo.user", node.path("login").asText());
        assertFalse(node.has("passwordHash"));
        assertFalse(node.has("password_hash"));
        assertFalse(json.contains(hash));
    }
    @Test
    void privateFieldVisibilityStillExcludesStoredCredentials() throws Exception {
        String hash = "synthetic-private-field-value";
        Account account = new Account("demo.user", hash);
        ObjectMapper mapper = new ObjectMapper();
        mapper.setVisibility(PropertyAccessor.FIELD, JsonAutoDetect.Visibility.ANY);
        String json = mapper.writeValueAsString(account);
        JsonNode node = mapper.readTree(json);
        assertEquals("demo.user", node.path("login").asText());
        assertFalse(node.has("passwordHash"));
        assertFalse(json.contains(hash));
    }
}
