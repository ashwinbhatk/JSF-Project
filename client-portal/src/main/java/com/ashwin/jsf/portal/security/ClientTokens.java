package com.ashwin.jsf.portal.security;

import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestTemplate;

@Service
public class ClientTokens {
    public record Claims(String sub, String scope) {}
    private final NimbusJwtDecoder decoder;
    private final RestTemplate http;
    private final String issuer;
    private final String client;
    private final String secret;

    public ClientTokens(@Value("${IDP_ISSUER:http://127.0.0.1:8080}") String issuer,
                        @Value("${OAUTH_CLIENT_ID}") String client, @Value("${OAUTH_CLIENT_SECRET}") String secret) {
        this.issuer = issuer;
        this.client = client;
        this.secret = secret;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(2000);
        http = new RestTemplate(factory);
        decoder = NimbusJwtDecoder.withJwkSetUri(issuer + "/.well-known/jwks.json")
                .restOperations(http).jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ofSeconds(30)), new JwtIssuerValidator(issuer)));
    }

    public Claims verify(String raw) {
        Jwt jwt = decoder.decode(raw);
        String scope = jwt.getClaimAsString("scope");
        if (!List.of(client).equals(jwt.getAudience()) || jwt.getId() == null || jwt.getSubject() == null
                || scope == null || jwt.getIssuedAt() == null || jwt.getExpiresAt() == null
                || jwt.getIssuedAt().isAfter(Instant.now().plusSeconds(30))
                || jwt.getHeaders().get("kid") == null || !"JWT".equals(jwt.getHeaders().get("typ"))) {
            throw new IllegalArgumentException();
        }
        var headers = new HttpHeaders();
        headers.setBasicAuth(client, secret);
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        var form = new LinkedMultiValueMap<String,String>();
        form.add("token", raw);
        Map<?,?> result = http.postForObject(issuer + "/oauth2/introspect", new HttpEntity<>(form, headers), Map.class);
        if (result == null || !Boolean.TRUE.equals(result.get("active")) || !client.equals(result.get("aud"))
                || !jwt.getId().equals(result.get("jti")) || !jwt.getSubject().equals(result.get("sub"))
                || !scope.equals(result.get("scope"))) throw new IllegalArgumentException();
        return new Claims(jwt.getSubject(), scope);
    }
}
