package com.ashwin.jsf.idp;

import com.ashwin.jsf.idp.service.*;
import com.ashwin.jsf.idp.security.AccessTokens;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class GrantIT {
    @Autowired AccountService accounts;
    @Autowired ClientRegistry registry;
    @Autowired GrantService grants;
    @Autowired AccessTokens jwt;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    @Test
    void serializesRacingExchangesAndCommitsFamilyRevocation() throws Exception {
        String email = "race-" + UUID.randomUUID() + "@example.test";
        var user = accounts.register("fixture", email, "Concurrency fixture", UUID.randomUUID().toString());
        try {
            String callback = "http://127.0.0.1:8081/auth/callback";
            var created = registry.create(user.sub(), new ClientRegistry.Edit("Race fixture", List.of(callback), List.of("profile"), null));
            var client = created.client();
            String id = client.clientId();
            assertThat(grants.authenticate(id, created.secret())).isEqualTo(id);
            assertThatThrownBy(() -> grants.trusted(id, callback + "/other")).isInstanceOf(GrantService.Failure.class);
            String verifier = ClientRegistry.randomToken();
            var p = Map.of("response_type","code","scope","profile","redirect_uri",callback,"state","state",
                    "code_challenge_method","S256","code_challenge",Base64.getUrlEncoder().withoutPadding().encodeToString(AccessTokens.digest(verifier)));
            assertThat(grants.decide(user.sub(), grants.pending(client, p), false)).isNull();
            String expired = grants.decide(user.sub(), grants.pending(client, p), true);
            jdbc.update("update authorization_codes set issued_at = now() - interval '2 minutes', "
                    + "expires_at = now() - interval '1 minute' where code_hash = ?", AccessTokens.digest(expired));
            assertThatThrownBy(() -> grants.exchange(id, expired, callback, verifier)).isInstanceOf(GrantService.Failure.class);
            String code = grants.decide(user.sub(), grants.pending(client, p), true);
            assertThatThrownBy(() -> grants.exchange(id, code, callback + "/other", verifier)).isInstanceOf(GrantService.Failure.class);
            assertThatThrownBy(() -> grants.exchange(id, code, callback, verifier + "x")).isInstanceOf(GrantService.Failure.class);
            var first = race(() -> grants.exchange(id, code, callback, verifier));
            String raw = (String) first.get("access_token");
            assertThat(jwt.verify(raw).aud()).isEqualTo(id);
            var rotated = race(() -> grants.rotate(id, (String) first.get("refresh_token")));
            assertThatThrownBy(() -> jwt.verify(raw)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> jwt.verify((String) rotated.get("access_token"))).isInstanceOf(IllegalArgumentException.class);
            registry.disable(user.sub(), id);
            assertThatThrownBy(() -> grants.authenticate(id, created.secret())).isInstanceOf(GrantService.Failure.class);
        } finally {
            // Concurrent transactions need committed fixtures. Delete only this run's random subject.
            tx.executeWithoutResult(status -> {
                String owner = "(select id from users where subject_id = ?)";
                String family = "(select id from token_families where user_id = " + owner + ")";
                jdbc.update("delete from access_tokens where family_id in " + family, user.sub());
                jdbc.update("delete from refresh_tokens where family_id in " + family + " and parent_token_id is not null", user.sub());
                jdbc.update("delete from refresh_tokens where family_id in " + family, user.sub());
                for (String table : List.of("token_families", "authorization_codes", "consent_decisions"))
                    jdbc.update("delete from " + table + " where user_id = " + owner, user.sub());
                for (String table : List.of("client_redirect_uris", "client_scopes"))
                    jdbc.update("delete from " + table + " where client_application_id in (select id from client_applications where owner_user_id = " + owner + ")", user.sub());
                jdbc.update("delete from client_applications where owner_user_id = " + owner, user.sub());
                jdbc.update("delete from users where subject_id = ?", user.sub());
            });
        }
    }

    private Map<String,Object> race(Callable<Map<String,Object>> operation) throws Exception {
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Map<String,Object>> contender = () -> {
                start.await(5, TimeUnit.SECONDS);
                try { return operation.call(); }
                catch (GrantService.Failure rejected) {
                    assertThat(rejected.error).isEqualTo("invalid_grant");
                    return Map.of();
                }
            };
            var a = pool.submit(contender);
            var b = pool.submit(contender);
            var outcomes = List.of(a.get(45, TimeUnit.SECONDS), b.get(45, TimeUnit.SECONDS));
            assertThat(outcomes.stream().filter(Map::isEmpty).count()).isEqualTo(1);
            return outcomes.stream().filter(r -> !r.isEmpty()).findFirst().orElseThrow();
        }
    }
}
