package com.ashwin.jsf.idp.controller;

import com.ashwin.jsf.idp.security.AccessTokens;
import com.ashwin.jsf.idp.service.GrantService;
import com.ashwin.jsf.idp.service.GrantService.*;
import jakarta.servlet.http.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/oauth2")
public class OAuthController {
    private final GrantService grants;
    private final AccessTokens tokens;

    public OAuthController(GrantService grants, AccessTokens tokens) {
        this.grants = grants;
        this.tokens = tokens;
    }

    @ExceptionHandler(Failure.class)
    ResponseEntity<?> failure(Failure f) {
        var response = ResponseEntity.status(f.error.equals("invalid_client") ? 401 : 400);
        if (f.error.equals("invalid_client")) response.header("WWW-Authenticate", "Basic realm=\"oauth2\"");
        return response.cacheControl(CacheControl.noStore()).body(Map.of("error", f.error));
    }

    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8); }

    private ResponseEntity<Void> redirect(String target) {
        return ResponseEntity.status(303).location(URI.create(target)).cacheControl(CacheControl.noStore()).build();
    }

    private String callback(String uri, String state, String key, String value) {
        return uri + (uri.contains("?") ? "&" : "?") + key + "=" + encode(value) + "&state=" + encode(state);
    }

    @SuppressWarnings("unchecked")
    private Map<String,Pending> requests(HttpSession session) {
        var pending = (Map<String,Pending>) session.getAttribute("oauth.pending");
        if (pending == null) {
            pending = new LinkedHashMap<>();
            session.setAttribute("oauth.pending", pending);
        }
        pending.values().removeIf(r -> !r.expires().isAfter(Instant.now()));
        return pending;
    }

    private Pending get(HttpSession session, String id, boolean consume) {
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            var pending = requests(session);
            var result = consume ? pending.remove(id) : pending.get(id);
            if (result == null) throw new Failure("invalid_request");
            return result;
        }
    }

    @GetMapping("/authorize")
    ResponseEntity<?> authorize(@RequestParam Map<String,String> form, HttpServletRequest request, Principal user) {
        unique(request);
        String uri = form.get("redirect_uri");
        var client = grants.trusted(form.get("client_id"), uri);
        Pending pending;
        try {
            pending = grants.pending(client, form);
        } catch (Failure f) {
            String state = form.getOrDefault("state","");
            return redirect(callback(uri, state.length() <= 512 ? state : "", "error", f.error));
        }
        var session = request.getSession();
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            var saved = requests(session);
            if (saved.size() >= 8) throw new Failure("invalid_request");
            saved.put(pending.id(), pending);
        }
        return redirect((user == null ? "/login.html" : "/consent.html") + "?request_id=" + pending.id());
    }

    @GetMapping("/consent")
    Map<String,Object> consent(@RequestParam("request_id") String id, HttpSession session) {
        var pending = get(session, id, false);
        var client = grants.trusted(pending.client(), pending.callback());
        return Map.of("requestId", id, "clientName", client.name(), "scopes", pending.scope().split(" "));
    }

    @PostMapping("/consent")
    ResponseEntity<?> decide(@RequestParam("request_id") String id, @RequestParam String decision, HttpSession session, Principal user) {
        if (!Set.of("approve","deny").contains(decision)) throw new Failure("invalid_request");
        var pending = get(session, id, true);
        String code = grants.decide(user.getName(), pending, decision.equals("approve"));
        return redirect(callback(pending.callback(), pending.state(), code == null ? "error" : "code", code == null ? "access_denied" : code));
    }

    private static void unique(HttpServletRequest request) {
        if (request.getParameterMap().values().stream().anyMatch(v -> v.length != 1)) throw new Failure("invalid_request");
    }

    private String client(HttpServletRequest request, Map<String,String> form) {
        if (request.getQueryString() != null) throw new Failure("invalid_request");
        unique(request);
        String header = request.getHeader("Authorization");
        if (header == null) return grants.authenticate(form.get("client_id"), form.get("client_secret"));
        if (!header.startsWith("Basic ") || form.containsKey("client_id") || form.containsKey("client_secret")) {
            throw new Failure("invalid_client");
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(header.substring(6)), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", 2);
            if (parts.length != 2) throw new Failure("invalid_client");
            return grants.authenticate(URLDecoder.decode(parts[0], StandardCharsets.UTF_8), URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        } catch (IllegalArgumentException invalid) { throw new Failure("invalid_client"); }
    }

    @PostMapping(value="/token", consumes=MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    Map<String,Object> token(HttpServletRequest request, @RequestParam Map<String,String> form) {
        String id = client(request, form);
        return switch (form.getOrDefault("grant_type","")) {
            case "authorization_code" -> grants.exchange(id, form.getOrDefault("code",""), form.get("redirect_uri"), form.getOrDefault("code_verifier",""));
            case "refresh_token" -> grants.rotate(id, form.getOrDefault("refresh_token",""));
            default -> throw new Failure("unsupported_grant_type");
        };
    }

    @PostMapping(value="/revoke", consumes=MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    void revoke(HttpServletRequest request, @RequestParam Map<String,String> form) {
        grants.revoke(client(request, form), form.getOrDefault("token",""));
    }

    @PostMapping(value="/introspect", consumes=MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    Map<String,Object> introspect(HttpServletRequest request, @RequestParam Map<String,String> form) {
        String id = client(request, form);
        try {
            var c = tokens.verify(form.getOrDefault("token",""));
            if (id.equals(c.aud())) return Map.of("active", true, "aud", id, "scope", c.scope(), "sub", c.sub(), "exp", c.exp(), "jti", c.jti());
        } catch (IllegalArgumentException | NoSuchElementException invalid) {
            return Map.of("active", false);
        }
        return Map.of("active", false);
    }
}
