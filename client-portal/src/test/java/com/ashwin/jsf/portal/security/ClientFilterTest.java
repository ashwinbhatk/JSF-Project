package com.ashwin.jsf.portal.security;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.assertj.core.api.Assertions.*;

class ClientFilterTest {
    @Test
    void verifiesIssuerAudienceSignatureExpiryAndIntrospectionBeforeDispatch() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("fixture").generate();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String issuer = "http://127.0.0.1:" + server.getAddress().getPort();
        var active = new java.util.concurrent.atomic.AtomicBoolean(true);
        server.createContext("/", exchange -> {
            String content = exchange.getRequestURI().getPath().equals("/.well-known/jwks.json")
                    ? new JWKSet(key.toPublicJWK()).toString()
                    : "{\"active\":" + active.get() + ",\"aud\":\"client\",\"scope\":\"profile\",\"jti\":\"id\",\"sub\":\"user\"}";
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        try {
            var filter = new JwtAuthenticationFilter(new ClientTokens(issuer, "client", "fixture"));
            String valid = signed(key, issuer, "client", 300);
            for (String invalid : List.of("", valid + "a", signed(key, issuer, "other", 300),
                    signed(key, issuer + "/other", "client", 300), signed(key, issuer, "client", -90))) {
                assertThat(dispatch(filter, invalid)).isEqualTo(401);
            }
            assertThat(dispatch(filter, valid)).isEqualTo(204);
            active.set(false);
            assertThat(dispatch(filter, valid)).isEqualTo(401);
        } finally {
            server.stop(0);
            SecurityContextHolder.clearContext();
        }
    }

    private int dispatch(JwtAuthenticationFilter filter, String raw) throws Exception {
        var req = new MockHttpServletRequest();
        if (!raw.isEmpty()) req.addHeader("Authorization", "Bearer " + raw);
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, (request, response) -> res.setStatus(204));
        return res.getStatus();
    }

    private String signed(RSAKey key, String issuer, String audience, int lifetime) throws Exception {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer(issuer).audience(audience).subject("user").jwtID("id")
                .issueTime(Date.from(now.minusSeconds(100))).expirationTime(Date.from(now.plusSeconds(lifetime)))
                .claim("scope", "profile").build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
