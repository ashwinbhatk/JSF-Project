package com.ashwin.jsf.portal.controller;

import com.ashwin.jsf.portal.service.OAuthClient;
import jakarta.servlet.http.*;
import java.net.URI;
import java.security.*;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
public class ClientController {
    private final OAuthClient client;
    public ClientController(OAuthClient client) { this.client = client; }

    @GetMapping("/api/session/csrf")
    Map<String,String> csrf(CsrfToken token) { return Map.of("headerName",token.getHeaderName(),"token",token.getToken()); }

    @GetMapping("/auth/login")
    ResponseEntity<Void> login(HttpSession session) throws GeneralSecurityException {
        return ResponseEntity.status(303).location(client.login(session)).build();
    }

    @GetMapping("/auth/callback")
    ResponseEntity<Void> callback(HttpServletRequest request, @RequestParam String state,
                                  @RequestParam(required=false) String code, @RequestParam(required=false) String error) {
        if (request.getSession(false) == null || request.getParameterMap().values().stream().anyMatch(v -> v.length != 1))
            return ResponseEntity.badRequest().build();
        boolean accepted = client.callback(request.getSession(false), state, code, error);
        if (accepted) request.changeSessionId();
        return ResponseEntity.status(303).location(URI.create(accepted ? "/" : "/?denied=1")).build();
    }

    @GetMapping("/auth/token")
    Map<String,String> access(HttpServletRequest req) { return Map.of("access_token", client.access(req.getSession(false))); }

    @PostMapping("/auth/refresh")
    Map<String,String> refresh(HttpSession session) { return Map.of("access_token", client.refresh(session)); }

    @PostMapping("/auth/logout")
    Map<String,Boolean> logout(HttpSession session) { return Map.of("revoked",client.logout(session)); }

    @GetMapping("/api/profile")
    Map<?,?> profile(@RequestHeader("Authorization") String header) { return client.profile(header.substring(7)); }

    @GetMapping("/api/protected")
    Map<String,String> protectedResource(Principal user) {
        return Map.of("application","Client Portal", "subject",user.getName(), "message","Your portal profile is available.");
    }
}
