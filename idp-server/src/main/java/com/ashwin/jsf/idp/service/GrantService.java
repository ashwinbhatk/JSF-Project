package com.ashwin.jsf.idp.service;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.*;
import com.ashwin.jsf.idp.security.AccessTokens;
import java.time.Instant;
import java.util.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GrantService {
    public static class Failure extends RuntimeException {
        public final String error;
        public Failure(String error) { super(error); this.error = error; }
    }
    public record Pending(String id, String client, String callback, String state, String scope,
                          String challenge, Instant expires) {}
    private final ClientApplicationRepository clients;
    private final ClientRegistry registry;
    private final UserRepository users;
    private final AuthorizationCodeRepository codes;
    private final ConsentDecisionRepository decisions;
    private final TokenFamilyRepository families;
    private final RefreshTokenRepository refresh;
    private final AccessTokenRepository access;
    private final AccessTokens jwt;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();

    public GrantService(ClientApplicationRepository clients, ClientRegistry registry, UserRepository users,
                        AuthorizationCodeRepository codes, ConsentDecisionRepository decisions, TokenFamilyRepository families,
                        RefreshTokenRepository refresh, AccessTokenRepository access, AccessTokens jwt) {
        this.clients = clients;
        this.registry = registry;
        this.users = users;
        this.codes = codes;
        this.decisions = decisions;
        this.families = families;
        this.refresh = refresh;
        this.access = access;
        this.jwt = jwt;
    }

    private ClientApplication active(String id, String error) {
        return clients.findByClientId(id).filter(c -> c.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new Failure(error));
    }

    public String authenticate(String id, String secret) {
        var client = active(id, "invalid_client");
        if (secret == null || secret.length() > 72 || !passwords.matches(secret, client.getSecretHash())) {
            throw new Failure("invalid_client");
        }
        return client.getClientId();
    }

    public ClientRegistry.View trusted(String id, String callback) {
        if (id == null || callback == null) throw new Failure("invalid_request");
        var view = registry.view(active(id, "invalid_request"));
        if (!view.redirectUris().contains(callback)) throw new Failure("invalid_request");
        return view;
    }

    public Pending pending(ClientRegistry.View client, Map<String,String> p) {
        if (!"code".equals(p.get("response_type"))) throw new Failure("unsupported_response_type");
        String state = p.getOrDefault("state", "");
        String challenge = p.getOrDefault("code_challenge", "");
        if (state.isBlank() || state.length() > 512 || !challenge.matches("[A-Za-z0-9_-]{43}")
                || !"S256".equals(p.get("code_challenge_method"))) throw new Failure("invalid_request");
        var scope = new TreeSet<>(List.of(p.getOrDefault("scope","").split(" ", -1)));
        if (!scope.contains("profile") || !client.scopes().containsAll(scope)) throw new Failure("invalid_scope");
        return new Pending(UUID.randomUUID().toString(), client.clientId(), p.get("redirect_uri"), state,
                String.join(" ", scope), challenge, Instant.now().plusSeconds(300));
    }

    public String decide(String subject, Pending request, boolean approve) {
        var client = active(request.client(), "invalid_request");
        var view = trusted(request.client(), request.callback());
        if (!view.scopes().containsAll(List.of(request.scope().split(" ")))) throw new Failure("invalid_scope");
        var user = users.findBySubjectId(subject).filter(u -> u.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new Failure("access_denied"));
        var decision = new ConsentDecision();
        decision.setUser(user);
        decision.setClient(client);
        decision.setRequestId(request.id());
        decision.setScopes(request.scope());
        decision.setDecision(approve ? ConsentDecisionType.APPROVED : ConsentDecisionType.DENIED);
        Instant now = Instant.now();
        decision.setDecidedAt(now);
        decisions.save(decision);
        if (!approve) return null;
        String raw = ClientRegistry.randomToken();
        var code = new AuthorizationCode();
        code.setClient(client);
        code.setUser(user);
        code.setConsentDecision(decision);
        code.setRedirectUri(request.callback());
        code.setScopes(request.scope());
        code.setCodeChallenge(request.challenge());
        code.setCodeHash(AccessTokens.digest(raw));
        code.setIssuedAt(now);
        code.setExpiresAt(now.plusSeconds(60));
        codes.save(code);
        return raw;
    }

    public Map<String,Object> exchange(String client, String raw, String callback, String verifier) {
        var code = codes.findForUpdateByHash(AccessTokens.digest(raw)).orElseThrow(() -> new Failure("invalid_grant"));
        Instant now = Instant.now();
        if (!code.getClient().getClientId().equals(client) || code.getClient().getStatus() != AccountStatus.ACTIVE
                || code.getUser().getStatus() != AccountStatus.ACTIVE || !code.getRedirectUri().equals(callback)
                || code.getConsumedAt() != null || !code.getExpiresAt().isAfter(now) || !verifier.matches("[A-Za-z0-9._~-]{43,128}")
                || !code.getCodeChallenge().equals(Base64.getUrlEncoder().withoutPadding().encodeToString(AccessTokens.digest(verifier)))) {
            throw new Failure("invalid_grant");
        }
        code.setConsumedAt(now);
        var family = new TokenFamily();
        family.setUser(code.getUser());
        family.setClient(code.getClient());
        family.setScopes(code.getScopes());
        family.setExpiresAt(now.plusSeconds(604800));
        families.save(family);
        return issue(family, null, now);
    }

    @Transactional(noRollbackFor = Failure.class)
    public Map<String,Object> rotate(String client, String raw) {
        byte[] hash = AccessTokens.digest(raw);
        var family = lockedFamily(hash).orElseThrow(() -> new Failure("invalid_grant"));
        Instant now = Instant.now();
        if (!family.getClient().getClientId().equals(client) || family.getClient().getStatus() != AccountStatus.ACTIVE
                || family.getUser().getStatus() != AccountStatus.ACTIVE || family.getRevokedAt() != null
                || !family.getExpiresAt().isAfter(now)) throw new Failure("invalid_grant");
        var old = refresh.findForUpdateByHash(hash).orElseThrow(() -> new Failure("invalid_grant"));
        if (old.getConsumedAt() != null || old.getRevokedAt() != null) {
            family.setRevokedAt(now);
            throw new Failure("invalid_grant");
        }
        old.setConsumedAt(now);
        return issue(family, old, now);
    }

    private Optional<TokenFamily> lockedFamily(byte[] hash) {
        return refresh.findFamilyIdByHash(hash).flatMap(families::findForUpdateById);
    }

    private Map<String,Object> issue(TokenFamily family, RefreshToken parent, Instant now) {
        String raw = ClientRegistry.randomToken();
        var next = new RefreshToken();
        next.setFamily(family);
        next.setParentToken(parent);
        next.setTokenHash(AccessTokens.digest(raw));
        next.setIssuedAt(now);
        next.setExpiresAt(family.getExpiresAt());
        refresh.save(next);
        return Map.of("access_token", jwt.issue(family), "refresh_token", raw, "scope", family.getScopes(),
                "token_type", "Bearer", "expires_in", 300);
    }

    public void revoke(String client, String raw) {
        byte[] hash = AccessTokens.digest(raw);
        var family = lockedFamily(hash);
        if (family.isPresent()) {
            if (family.get().getClient().getClientId().equals(client)) family.get().setRevokedAt(Instant.now());
            return;
        }
        access.findByTokenHash(hash).filter(t -> t.getFamily().getClient().getClientId().equals(client))
                .ifPresent(t -> t.setRevokedAt(Instant.now()));
    }
}
