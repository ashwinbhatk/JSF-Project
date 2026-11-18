package com.ashwin.jsf.idp.service;

import com.ashwin.jsf.idp.entity.*;
import com.ashwin.jsf.idp.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {
    public record Profile(String sub, String email, String displayName, String role) {}
    private record Window(Instant until, int count) {}
    private final LinkedHashMap<String, Window> attempts = new LinkedHashMap<>();
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final String dummyHash = passwords.encode(UUID.randomUUID().toString());
    private final UserRepository users;

    public AccountService(UserRepository users) {
        this.users = users;
    }

    private synchronized void limit(String key, int maximum) {
        Instant now = Instant.now();
        while (!attempts.isEmpty() && !attempts.firstEntry().getValue().until().isAfter(now)) {
            attempts.pollFirstEntry();
        }
        Window window = attempts.get(key);
        if (window == null && attempts.size() < 8192) {
            window = new Window(now.plusSeconds(60), 0);
        }
        if (window == null || window.count() >= maximum) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        attempts.put(key, new Window(window.until(), window.count() + 1));
    }

    private String account(String source, String email, String operation) {
        limit(operation + ":ip:" + source, 30);
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 254 || !normalized.matches("[^@\\s]+@[^@\\s]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        limit(operation + ":email:" + normalized, 10);
        return normalized;
    }

    public Profile register(String source, String email, String name, String password) {
        String normalized = account(source, email, "register");
        int size = password == null ? 0 : password.getBytes(StandardCharsets.UTF_8).length;
        if (size < 12 || size > 72 || name == null || name.isBlank() || name.strip().length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        User user = new User();
        user.setEmail(normalized);
        user.setDisplayName(name.strip());
        user.setPasswordHash(passwords.encode(password));
        user.setRole(UserRole.USER);
        user.setStatus(AccountStatus.ACTIVE);
        try {
            return profile(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException duplicate) {
            if (users.findByEmail(normalized).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            throw duplicate;
        }
    }

    public Profile login(String source, String email, String password) {
        User user = users.findByEmail(account(source, email, "login")).orElse(null);
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(password, user == null ? dummyHash : user.getPasswordHash())
                || user == null || user.getStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return profile(user);
    }

    public Profile active(String subject) {
        return users.findBySubjectId(subject).filter(u -> u.getStatus() == AccountStatus.ACTIVE)
                .map(this::profile).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private Profile profile(User user) {
        return new Profile(user.getSubjectId(), user.getEmail(), user.getDisplayName(), user.getRole().name());
    }
}
