package com.ashwin.jsf.idp;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.*;
import com.ashwin.jsf.idp.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ClientApplicationRepository clients;
    @Autowired TokenFamilyRepository families;
    @Autowired AccessTokens tokens;
    @Autowired SigningKeys keys;

    @Test
    void authenticatesAndRotatesSessionWhileKeepingBearerRoutesStateless() throws Exception {
        String email = "auth-" + UUID.randomUUID() + "@example.test";
        String password = UUID.randomUUID().toString();
        String body = json.writeValueAsString(Map.of("email", email, "displayName", "Demo", "password", password));
        mvc.perform(post("/auth/register").contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/auth/register").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        var user = users.findByEmail(email).orElseThrow();
        assertThat(new BCryptPasswordEncoder().matches(password, user.getPasswordHash())).isTrue();
        mvc.perform(post("/auth/login").with(csrf()).contentType("application/json")
                .content(body.replace(password, "incorrect"))).andExpect(status().isUnauthorized());
        var session = new MockHttpSession();
        String previous = session.getId();
        mvc.perform(post("/auth/login").session(session).with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isOk());
        assertThat(session.getId()).isNotEqualTo(previous);
        mvc.perform(get("/auth/session").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
        var client = new ClientApplication();
        client.setOwner(user);
        client.setName("Integration fixture");
        client.setSecretHash(user.getPasswordHash());
        client.setStatus(AccountStatus.ACTIVE);
        clients.saveAndFlush(client);
        var family = new TokenFamily();
        family.setUser(user);
        family.setClient(client);
        family.setScopes("profile");
        family.setExpiresAt(Instant.now().plusSeconds(600));
        families.saveAndFlush(family);
        String raw = tokens.issue(family);
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + raw)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value(user.getSubjectId())).andExpect(jsonPath("$.email").doesNotExist());
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + raw + "a")).andExpect(status().isUnauthorized());
        family.setRevokedAt(Instant.now());
        families.flush();
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + raw)).andExpect(status().isUnauthorized());
        var published = keys.published();
        assertThat(published).isNotEmpty().allSatisfy(k -> assertThat(k.keySet())
                .containsExactlyInAnyOrder("n", "e", "kid", "alg", "kty", "use"));
        mvc.perform(post("/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }
}
