package com.ashwin.jsf.idp.service;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.*;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ClientRegistry {
    public record Edit(String name, List<String> redirectUris, List<String> scopes, Long version) {}
    public record View(String clientId, String name, List<String> redirectUris, List<String> scopes,
                       String status, Long version) {}
    public record Created(View client, String secret) {}
    private final ClientApplicationRepository clients;
    private final UserRepository users;
    private final ClientRedirectUriRepository redirects;
    private final ClientScopeRepository scopes;
    private final TokenFamilyRepository families;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private static final SecureRandom RANDOM = new SecureRandom();

    public ClientRegistry(ClientApplicationRepository clients, UserRepository users, ClientRedirectUriRepository redirects,
                          ClientScopeRepository scopes, TokenFamilyRepository families) {
        this.clients = clients;
        this.users = users;
        this.redirects = redirects;
        this.scopes = scopes;
        this.families = families;
    }

    public static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private User owner(String subject) {
        return users.findBySubjectId(subject).filter(u -> u.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private ClientApplication owned(String subject, String id) {
        var actor = owner(subject);
        return clients.findByClientId(id).filter(c -> actor.getRole() == UserRole.ADMIN || c.getOwner().getId().equals(actor.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public View view(ClientApplication c) {
        return new View(c.getClientId(), c.getName(), redirects.findByClientId(c.getId()).stream()
                .map(ClientRedirectUri::getRedirectUri).sorted().toList(),
                scopes.findByClientId(c.getId()).stream().map(s -> s.getId().getScope()).sorted().toList(),
                c.getStatus().name(), c.getVersion());
    }

    public List<View> list(String subject, int page) {
        var actor = owner(subject);
        var paging = PageRequest.of(Math.max(0, page), 25, org.springframework.data.domain.Sort.by("id"));
        var rows = actor.getRole() == UserRole.ADMIN ? clients.findAll(paging) : clients.findByOwnerId(actor.getId(), paging);
        return rows.map(this::view).getContent();
    }

    public Created create(String subject, Edit edit) {
        var client = new ClientApplication();
        client.setOwner(owner(subject));
        client.setStatus(AccountStatus.ACTIVE);
        String secret = randomToken();
        client.setSecretHash(passwords.encode(secret));
        return new Created(save(client, edit), secret);
    }

    public View update(String subject, String id, Edit edit) {
        var client = owned(subject, id);
        if (!Objects.equals(client.getVersion(), edit.version())) throw new ResponseStatusException(HttpStatus.CONFLICT);
        return save(client, edit);
    }

    private View save(ClientApplication client, Edit edit) {
        if (edit.name() == null || edit.name().isBlank() || edit.name().length() > 100
                || edit.redirectUris() == null || edit.redirectUris().isEmpty() || edit.redirectUris().size() > 10
                || edit.scopes() == null || !edit.scopes().contains("profile") || edit.scopes().size() > 2
                || !Set.of("profile","email").containsAll(edit.scopes())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        for (String callback : edit.redirectUris()) validateCallback(callback);
        client.setName(edit.name().strip());
        if (client.getId() != null) {
            client.touch();
            redirects.deleteAll(redirects.findByClientId(client.getId()));
            scopes.deleteAll(scopes.findByClientId(client.getId()));
            clients.flush();
        }
        clients.saveAndFlush(client);
        for (String callback : new LinkedHashSet<>(edit.redirectUris())) {
            var row = new ClientRedirectUri();
            row.setClient(client);
            row.setRedirectUri(callback);
            redirects.save(row);
        }
        for (String scope : new LinkedHashSet<>(edit.scopes())) scopes.save(new ClientScope(client, scope));
        return view(client);
    }

    static void validateCallback(String callback) {
        try {
            if (callback == null || callback.length() > 512 || callback.contains("*")) throw new IllegalArgumentException();
            URI uri = URI.create(callback);
            boolean loopback = "127.0.0.1".equals(uri.getHost()) || "[::1]".equals(uri.getHost());
            if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getFragment() != null
                    || !("https".equals(uri.getScheme()) || ("http".equals(uri.getScheme()) && loopback))) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    public Created rotate(String subject, String id) {
        var client = owned(subject, id);
        String secret = randomToken();
        client.setSecretHash(passwords.encode(secret));
        return new Created(view(clients.saveAndFlush(client)), secret);
    }

    public void disable(String subject, String id) {
        var client = owned(subject, id);
        client.setStatus(AccountStatus.DISABLED);
        families.revokeByClient(client.getId(), Instant.now());
    }
}
