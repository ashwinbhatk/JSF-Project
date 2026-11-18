package com.ashwin.jsf.portal.service;

import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.WebUtils;

@Service
public class OAuthClient {
    private record Pending(String verifier, Instant expires) {}
    private record Tokens(String access, String refresh) {}
    private final String issuer, client, secret, callback;
    private final RestTemplate http;
    private final SecureRandom random = new SecureRandom();

    public OAuthClient(@Value("${IDP_ISSUER:http://127.0.0.1:8080}") String issuer,
                       @Value("${OAUTH_CLIENT_ID}") String client, @Value("${OAUTH_CLIENT_SECRET}") String secret,
                       @Value("${OAUTH_REDIRECT_URI}") String callback) {
        this.issuer = issuer;
        this.client = client;
        this.secret = secret;
        this.callback = callback;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(10000);
        http = new RestTemplate(factory);
    }

    private String randomValue() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @SuppressWarnings("unchecked")
    private Map<String,Pending> requests(HttpSession session) {
        var requests = (Map<String,Pending>) session.getAttribute("requests");
        if (requests == null) {
            requests = new LinkedHashMap<>();
            session.setAttribute("requests", requests);
        }
        requests.values().removeIf(p -> !p.expires().isAfter(Instant.now()));
        return requests;
    }

    public URI login(HttpSession session) throws GeneralSecurityException {
        String verifier = randomValue(), state = randomValue();
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        synchronized (WebUtils.getSessionMutex(session)) {
            var requests = requests(session);
            if (requests.size() >= 8) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
            requests.put(state, new Pending(verifier, Instant.now().plusSeconds(300)));
        }
        return UriComponentsBuilder.fromUriString(issuer + "/oauth2/authorize").queryParam("response_type","code")
                .queryParam("client_id",client).queryParam("redirect_uri",callback).queryParam("state",state)
                .queryParam("scope","profile email").queryParam("code_challenge",challenge)
                .queryParam("code_challenge_method","S256").build().encode().toUri();
    }

    public boolean callback(HttpSession session, String state, String code, String error) {
        synchronized (WebUtils.getSessionMutex(session)) {
            Pending pending = requests(session).remove(state);
            if (pending == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            if ("access_denied".equals(error)) return false;
            if (error != null || code == null || code.length() > 128) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            Tokens tokens = exchange(Map.of("grant_type","authorization_code","code",code,
                    "redirect_uri",callback,"code_verifier",pending.verifier()));
            session.setAttribute("tokens", tokens);
            return true;
        }
    }

    public String access(HttpSession session) { return tokens(session).access(); }

    private Tokens tokens(HttpSession session) {
        if (session == null || !(session.getAttribute("tokens") instanceof Tokens current))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return current;
    }

    public String refresh(HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            var previous = tokens(session);
            try {
                var next = exchange(Map.of("grant_type","refresh_token","refresh_token",previous.refresh()));
                session.setAttribute("tokens", next);
                return next.access();
            } catch (RuntimeException failed) {
                session.removeAttribute("tokens");
                throw failed;
            }
        }
    }

    private Tokens exchange(Map<String,String> parameters) {
        try {
            var result = http.postForObject(issuer + "/oauth2/token", form(parameters), Map.class);
            if (result != null && result.get("access_token") instanceof String access
                    && result.get("refresh_token") instanceof String refresh) return new Tokens(access, refresh);
        } catch (org.springframework.web.client.RestClientException unavailable) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        }
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
    }

    private HttpEntity<LinkedMultiValueMap<String,String>> form(Map<String,String> parameters) {
        var headers = new HttpHeaders();
        headers.setBasicAuth(client, secret);
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        var form = new LinkedMultiValueMap<String,String>();
        parameters.forEach(form::add);
        return new HttpEntity<>(form, headers);
    }

    public boolean logout(HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            try {
                var tokens = tokens(session);
                http.postForLocation(issuer + "/oauth2/revoke", form(Map.of("token", tokens.refresh())));
                return true;
            } catch (org.springframework.web.client.RestClientException unavailable) {
                return false;
            } finally { session.invalidate(); }
        }
    }

    public Map<?,?> profile(String token) {
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(issuer + "/api/me", HttpMethod.GET, new HttpEntity<>(headers), Map.class).getBody();
    }
}
