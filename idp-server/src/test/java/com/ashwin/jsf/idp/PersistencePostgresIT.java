package com.ashwin.jsf.idp;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.*;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.AfterTransaction;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(showSql = false, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.jdbc.time_zone=UTC",
        "spring.sql.init.mode=never",
        "spring.jpa.show-sql=false",
        "spring.datasource.hikari.maximum-pool-size=1"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PersistencePostgresIT {
    private final String fixturePrefix = "jsf-it-" + UUID.randomUUID();
    private final Set<String> fixtureKeyIds = new HashSet<>();

    @AfterTransaction
    void confirmsAllOwnedRowsWereRolledBack() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email LIKE ?", Long.class,
                fixturePrefix + "%")).isZero();
        for (String kid : fixtureKeyIds) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM signing_keys WHERE kid = ?", Long.class, kid)).isZero();
        }
    }

    @Autowired UserRepository users;
    @Autowired ClientApplicationRepository clients;
    @Autowired ClientRedirectUriRepository redirects;
    @Autowired ClientScopeRepository scopes;
    @Autowired ConsentDecisionRepository consents;
    @Autowired AuthorizationCodeRepository codes;
    @Autowired TokenFamilyRepository families;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired SigningKeyRepository keys;
    @Autowired AccessTokenRepository accessTokens;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    @Test
    void usesPostgresAndThePrivateApplicationSchema() {
        assertThat(jdbc.queryForObject("SELECT version()", String.class)).startsWith("PostgreSQL");
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo("postgres");
        assertThat(jdbc.queryForObject("SELECT current_schema()", String.class)).isEqualTo("jsf_sso");
    }

    @Test
    void roundTripsTheWholeGrantGraphAndLockQueries() {
        var now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        var user = users.saveAndFlush(user());
        var client = clients.saveAndFlush(client(user));
        var redirect = new ClientRedirectUri();
        redirect.setClient(client);
        redirect.setRedirectUri("http://127.0.0.1:8081/auth/callback");
        redirects.save(redirect);
        scopes.save(new ClientScope(client, "profile"));

        var consent = new ConsentDecision();
        consent.setRequestId(UUID.randomUUID().toString());
        consent.setUser(user);
        consent.setClient(client);
        consent.setScopes("profile");
        consent.setDecision(ConsentDecisionType.APPROVED);
        consent.setDecidedAt(now);
        consents.save(consent);

        var code = new AuthorizationCode();
        code.setCodeHash(digest());
        code.setUser(user);
        code.setClient(client);
        code.setConsentDecision(consent);
        code.setRedirectUri(redirect.getRedirectUri());
        code.setScopes("profile");
        code.setCodeChallenge("a".repeat(43));
        code.setIssuedAt(now);
        code.setExpiresAt(now.plusSeconds(60));
        codes.save(code);

        var family = new TokenFamily();
        family.setUser(user);
        family.setClient(client);
        family.setScopes("profile");
        family.setExpiresAt(now.plusSeconds(604800));
        families.save(family);

        var refresh = new RefreshToken();
        refresh.setTokenHash(digest());
        refresh.setFamily(family);
        refresh.setIssuedAt(now);
        refresh.setExpiresAt(family.getExpiresAt());
        refreshTokens.save(refresh);
        var key = keys.save(signingKey());
        var access = new AccessToken();
        access.setJti(UUID.randomUUID().toString());
        access.setTokenHash(digest());
        access.setFamily(family);
        access.setSigningKey(key);
        access.setIssuedAt(now);
        access.setExpiresAt(now.plusSeconds(300));
        accessTokens.saveAndFlush(access);
        entityManager.clear();

        assertThat(codes.findForUpdateByHash(code.getCodeHash()).orElseThrow().getIssuedAt()).isEqualTo(now);
        assertThat(families.findForUpdateById(family.getId()).orElseThrow().getVersion()).isZero();
        assertThat(refreshTokens.findFamilyIdByHash(refresh.getTokenHash())).contains(family.getId());
        assertThat(refreshTokens.findForUpdateByHash(refresh.getTokenHash()).orElseThrow().getId()).isEqualTo(refresh.getId());
        assertThat(accessTokens.findByJti(access.getJti()).orElseThrow().getTokenHash()).isEqualTo(access.getTokenHash());
        assertThat(scopes.findByClientId(client.getId())).hasSize(1);
        assertThat(users.findBySubjectId(user.getSubjectId()).orElseThrow().getEmail()).isEqualTo(user.getEmail());
        assertThat(clients.findByClientId(client.getClientId()).orElseThrow().getId()).isEqualTo(client.getId());
        assertThat(redirects.findByClientId(client.getId())).hasSize(1);
        assertThat(consents.findByRequestId(consent.getRequestId()).orElseThrow().getDecision())
                .isEqualTo(ConsentDecisionType.APPROVED);
        assertThat(keys.findByKid(key.getKid()).orElseThrow().getPublicKeyDer()).isEqualTo(key.getPublicKeyDer());
    }

    @Test
    void rejectsDuplicateNormalizedEmail() {
        var first = users.saveAndFlush(user());
        var duplicate = user();
        duplicate.setEmail(first.getEmail());
        assertThatThrownBy(() -> users.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsUnknownUserRolesAtTheDatabaseBoundary() {
        var user = users.saveAndFlush(user());
        assertThatThrownBy(() -> jdbc.update("UPDATE users SET role = 'ROOT' WHERE id = ?", user.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void preventsDeletingUsersReferencedByClients() {
        var user = users.saveAndFlush(user());
        clients.saveAndFlush(client(user));
        assertThatThrownBy(() -> jdbc.update("DELETE FROM users WHERE id = ?", user.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsCaseDistinctCallbackPathsButRejectsExactDuplicates() {
        var client = clients.saveAndFlush(client(users.saveAndFlush(user())));
        for (String path : new String[]{"/callback", "/Callback"}) {
            var redirect = new ClientRedirectUri();
            redirect.setClient(client);
            redirect.setRedirectUri("http://127.0.0.1:8081" + path);
            redirects.saveAndFlush(redirect);
        }
        var duplicate = new ClientRedirectUri();
        duplicate.setClient(client);
        duplicate.setRedirectUri("http://127.0.0.1:8081/callback");
        assertThatThrownBy(() -> redirects.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enforcesOneActiveKey() {
        activeKey();
        var another = signingKey();
        another.setStatus(SigningKeyStatus.ACTIVE);
        another.setActiveSlot(true);
        assertThatThrownBy(() -> keys.saveAndFlush(another)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void requiresPrivateMaterialOnAnActiveKey() {
        var key = signingKey();
        key.setStatus(SigningKeyStatus.ACTIVE);
        key.setActiveSlot(true);
        key.setPrivateKeyCiphertext(null);
        assertThatThrownBy(() -> keys.saveAndFlush(key)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void activeKey() {
        // Never modify or lock a collaborator's active key.
        var active = jdbc.queryForObject("SELECT count(*) FROM signing_keys WHERE active_slot IS TRUE", Long.class);
        if (active == 0) {
            var key = signingKey();
            key.setStatus(SigningKeyStatus.ACTIVE);
            key.setActiveSlot(true);
            keys.saveAndFlush(key);
        }
    }

    private User user() {
        var user = new User();
        user.setEmail(fixturePrefix + "-" + UUID.randomUUID() + "@example.test");
        user.setDisplayName("Persistence test");
        user.setPasswordHash("x".repeat(60));
        user.setRole(UserRole.USER);
        user.setStatus(AccountStatus.ACTIVE);
        return user;
    }

    private static ClientApplication client(User owner) {
        var client = new ClientApplication();
        client.setOwner(owner);
        client.setName("Persistence test client");
        client.setSecretHash("x".repeat(60));
        client.setStatus(AccountStatus.ACTIVE);
        return client;
    }

    private SigningKey signingKey() {
        var key = new SigningKey();
        fixtureKeyIds.add(key.getKid());
        key.setAlgorithm("RS256");
        key.setPublicKeyDer(new byte[]{1});
        key.setPrivateKeyCiphertext(new byte[]{2});
        key.setEncryptionIv(new byte[12]);
        key.setEncryptionKeyVersion("test-only");
        key.setStatus(SigningKeyStatus.VERIFY_ONLY);
        return key;
    }

    private static byte[] digest() {
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        return bytes;
    }
}
