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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.jdbc.time_zone=UTC",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PersistenceMySqlIT {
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
    void usesMySql8AndTheSpecifiedDatabaseCollation() {
        assertThat(jdbc.queryForObject("SELECT VERSION()", String.class)).startsWith("8.");
        assertThat(jdbc.queryForObject("SELECT @@character_set_database", String.class)).isEqualTo("utf8mb4");
        assertThat(jdbc.queryForObject("SELECT @@collation_database", String.class)).isEqualTo("utf8mb4_unicode_ci");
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
        another.setActiveSlot((byte) 1);
        assertThatThrownBy(() -> keys.saveAndFlush(another)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void requiresPrivateMaterialOnTheActiveKey() {
        var key = activeKey();
        assertThatThrownBy(() -> jdbc.update("UPDATE signing_keys SET private_key_ciphertext = NULL WHERE id = ?",
                key.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    private SigningKey activeKey() {
        return keys.findActiveForUpdate().orElseGet(() -> {
            var key = signingKey();
            key.setStatus(SigningKeyStatus.ACTIVE);
            key.setActiveSlot((byte) 1);
            return keys.saveAndFlush(key);
        });
    }

    private static User user() {
        var user = new User();
        user.setEmail(UUID.randomUUID() + "@example.test");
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

    private static SigningKey signingKey() {
        var key = new SigningKey();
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
