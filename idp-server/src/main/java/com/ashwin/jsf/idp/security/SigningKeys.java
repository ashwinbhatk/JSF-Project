package com.ashwin.jsf.idp.security;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.SigningKeyRepository;
import com.nimbusds.jose.jwk.RSAKey;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SigningKeys implements ApplicationRunner {
    private final SigningKeyRepository keys;
    private final JdbcTemplate jdbc;
    private final SecretKeySpec secret;
    private final SecureRandom random = new SecureRandom();

    public SigningKeys(SigningKeyRepository keys, JdbcTemplate jdbc, @Value("${KEY_ENCRYPTION_SECRET}") String encoded) {
        this.keys = keys;
        this.jdbc = jdbc;
        byte[] bytes = Base64.getDecoder().decode(encoded);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("Configure a 32-byte KEY_ENCRYPTION_SECRET.");
        }
        secret = new SecretKeySpec(bytes, "AES");
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) throws GeneralSecurityException {
        jdbc.execute("SELECT pg_advisory_xact_lock(7842160982)");
        var existing = keys.findActiveForUpdate();
        if (existing.isPresent()) {
            privateKey(existing.get());
            return;
        }
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(3072, random);
        var pair = generator.generateKeyPair();
        var row = new SigningKey();
        byte[] iv = new byte[12];
        random.nextBytes(iv);
        row.setEncryptionIv(iv);
        row.setPrivateKeyCiphertext(cipher(row, Cipher.ENCRYPT_MODE).doFinal(pair.getPrivate().getEncoded()));
        row.setPublicKeyDer(pair.getPublic().getEncoded());
        row.setAlgorithm("RS256");
        row.setEncryptionKeyVersion("1");
        row.setStatus(SigningKeyStatus.ACTIVE);
        row.setActiveSlot(true);
        row.setActivatedAt(Instant.now());
        keys.saveAndFlush(row);
    }

    private Cipher cipher(SigningKey row, int mode) throws GeneralSecurityException {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, secret, new GCMParameterSpec(128, row.getEncryptionIv()));
        cipher.updateAAD(row.getKid().getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    RSAPrivateKey privateKey(SigningKey row) throws GeneralSecurityException {
        byte[] der = cipher(row, Cipher.DECRYPT_MODE).doFinal(row.getPrivateKeyCiphertext());
        try {
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } finally {
            java.util.Arrays.fill(der, (byte) 0);
        }
    }

    RSAKey publicKey(SigningKey row) {
        try {
            var rsa = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(row.getPublicKeyDer()));
            return new RSAKey.Builder(rsa).keyID(row.getKid()).algorithm(com.nimbusds.jose.JWSAlgorithm.RS256)
                    .keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE).build();
        } catch (GeneralSecurityException invalid) {
            throw new IllegalStateException("Invalid stored public key", invalid);
        }
    }

    public List<java.util.Map<String,Object>> published() {
        return java.util.stream.Stream.of(SigningKeyStatus.ACTIVE, SigningKeyStatus.VERIFY_ONLY)
                .flatMap(status -> keys.findByStatus(status).stream()).map(row -> publicKey(row).toJSONObject()).toList();
    }
}
