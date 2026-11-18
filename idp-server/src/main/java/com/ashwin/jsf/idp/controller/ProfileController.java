package com.ashwin.jsf.idp.controller;

import com.ashwin.jsf.idp.security.SigningKeys;
import com.ashwin.jsf.idp.service.AccountService;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class ProfileController {
    private final AccountService accounts;
    private final SigningKeys keys;

    public ProfileController(AccountService accounts, SigningKeys keys) {
        this.accounts = accounts;
        this.keys = keys;
    }

    @GetMapping("/.well-known/jwks.json")
    Map<String,Object> jwks() {
        return Map.of("keys", keys.published());
    }

    @GetMapping("/api/me")
    Map<String,String> me(Authentication auth) {
        var user = accounts.active(auth.getName());
        var result = new HashMap<>(Map.of("sub", user.sub(), "displayName", user.displayName()));
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("SCOPE_email"))) {
            result.put("email", user.email());
        }
        return result;
    }
}
