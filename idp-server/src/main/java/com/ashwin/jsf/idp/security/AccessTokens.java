package com.ashwin.jsf.idp.security;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccessTokens {
    public record Claims(String sub, String aud, String scope, String jti, long exp) {}
    private final AccessTokenRepository tokens;
    private final SigningKeyRepository keys;
    private final SigningKeys crypto;
    private final String issuer;

    public AccessTokens(AccessTokenRepository tokens, SigningKeyRepository keys, SigningKeys crypto,
                        @Value("${IDP_ISSUER}") String issuer) {
        this.tokens = tokens;
        this.keys = keys;
        this.crypto = crypto;
        this.issuer = issuer;
    }

    public static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @Transactional
    public String issue(TokenFamily family) {
        var key = keys.findActiveForUpdate().orElseThrow();
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Instant expiry = now.plusSeconds(300);
        String jti = UUID.randomUUID().toString();
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject(family.getUser().getSubjectId())
                .audience(family.getClient().getClientId()).claim("scope", family.getScopes()).jwtID(jti)
                .issueTime(Date.from(now)).expirationTime(Date.from(expiry)).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT)
                .keyID(key.getKid()).build(), claims);
        try {
            jwt.sign(new RSASSASigner(crypto.privateKey(key)));
        } catch (JOSEException | GeneralSecurityException failure) {
            throw new IllegalStateException("Signing unavailable", failure);
        }
        String raw = jwt.serialize();
        var record = new AccessToken();
        record.setFamily(family);
        record.setSigningKey(key);
        record.setTokenHash(digest(raw));
        record.setIssuedAt(now);
        record.setExpiresAt(expiry);
        record.setJti(jti);
        tokens.save(record);
        return raw;
    }

    @Transactional(readOnly = true)
    public Claims verify(String raw) {
        if (raw.length() > 8192) throw new IllegalArgumentException();
        var record = tokens.findByTokenHash(digest(raw)).orElseThrow();
        var key = record.getSigningKey();
        var family = record.getFamily();
        Instant now = Instant.now();
        if (record.getRevokedAt() != null || family.getRevokedAt() != null || !family.getExpiresAt().isAfter(now)
                || !record.getExpiresAt().isAfter(now) || key.getStatus() == SigningKeyStatus.RETIRED
                || family.getUser().getStatus() != AccountStatus.ACTIVE || family.getClient().getStatus() != AccountStatus.ACTIVE) {
            throw new IllegalArgumentException();
        }
        try {
            var jwt = SignedJWT.parse(raw);
            var header = jwt.getHeader();
            if (!JWSAlgorithm.RS256.equals(header.getAlgorithm()) || !JOSEObjectType.JWT.equals(header.getType())
                    || !key.getKid().equals(header.getKeyID()) || !jwt.verify(new RSASSAVerifier(crypto.publicKey(key)))) {
                throw new IllegalArgumentException();
            }
            var c = jwt.getJWTClaimsSet();
            String aud = family.getClient().getClientId();
            if (!issuer.equals(c.getIssuer()) || !family.getUser().getSubjectId().equals(c.getSubject())
                    || !List.of(aud).equals(c.getAudience()) || !family.getScopes().equals(c.getStringClaim("scope"))
                    || !record.getJti().equals(c.getJWTID()) || !record.getExpiresAt().equals(c.getExpirationTime().toInstant())
                    || !record.getIssuedAt().equals(c.getIssueTime().toInstant()) || record.getIssuedAt().isAfter(now.plusSeconds(30))) {
                throw new IllegalArgumentException();
            }
            return new Claims(c.getSubject(), aud, family.getScopes(), c.getJWTID(), record.getExpiresAt().getEpochSecond());
        } catch (java.text.ParseException | JOSEException invalid) {
            throw new IllegalArgumentException("Invalid token");
        }
    }
}
