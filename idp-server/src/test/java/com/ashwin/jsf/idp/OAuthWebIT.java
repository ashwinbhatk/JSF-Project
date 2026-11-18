package com.ashwin.jsf.idp;

import com.ashwin.jsf.idp.service.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OAuthWebIT {
    @Autowired AccountService accounts;
    @Autowired ClientRegistry registry;
    @Autowired MockMvc mvc;

    @Test
    void enforcesRegistryOwnerVersionAndClientAuthentication() throws Exception {
        String callback = "http://127.0.0.1:8081/auth/callback";
        var owner = account();
        var outsider = account();
        var client = registry.create(owner, new ClientRegistry.Edit("Demo",List.of(callback),List.of("profile"),null));
        var view = client.client();
        assertThat(registry.list(outsider,0)).isEmpty();
        mvc.perform(delete("/developer/clients/" + view.clientId()).with(SecurityMockMvcRequestPostProcessors.user(outsider))
                .with(SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isNotFound());
        var edit = new ClientRegistry.Edit("Renamed", List.of(callback), List.of("profile","email"), view.version());
        assertThat(registry.update(owner, view.clientId(), edit).version()).isGreaterThan(view.version());
        assertThatThrownBy(() -> registry.update(owner, view.clientId(), edit)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        mvc.perform(get("/oauth2/authorize").param("client_id",view.clientId()).param("redirect_uri","https://example.test/"))
                .andExpect(status().isBadRequest()).andExpect(header().doesNotExist("Location"));
        mvc.perform(post("/oauth2/token").contentType("application/x-www-form-urlencoded")
                .param("grant_type","refresh_token")).andExpect(status().isUnauthorized());
        var rotated = registry.rotate(owner, view.clientId());
        mvc.perform(post("/oauth2/introspect").contentType("application/x-www-form-urlencoded")
                .with(SecurityMockMvcRequestPostProcessors.httpBasic(view.clientId(), client.secret())).param("token","unknown"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/oauth2/introspect").contentType("application/x-www-form-urlencoded")
                .with(SecurityMockMvcRequestPostProcessors.httpBasic(view.clientId(), rotated.secret())).param("token","unknown"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
    }

    private String account() {
        return accounts.register("web-test", UUID.randomUUID()+"@example.test", "Web fixture", UUID.randomUUID().toString()).sub();
    }
}
