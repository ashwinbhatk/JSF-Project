package com.ashwin.jsf.idp.controller;

import com.ashwin.jsf.idp.service.AccountService;
import com.ashwin.jsf.idp.service.AccountService.Profile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

@RestController
public class AccountController {
    public record Registration(String email, String displayName, String password) {}
    public record Login(String email, String password) {}
    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/api/session/csrf")
    Map<String,String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    Profile register(@RequestBody Registration form, HttpServletRequest request) {
        return accounts.register(request.getRemoteAddr(), form.email(), form.displayName(), form.password());
    }

    @PostMapping("/auth/login")
    Map<String,Object> login(@RequestBody Login form, HttpServletRequest request, HttpServletResponse response) {
        Profile user = accounts.login(request.getRemoteAddr(), form.email(), form.password());
        request.getSession();
        request.changeSessionId();
        new HttpSessionCsrfTokenRepository().saveToken(null, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user.sub(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        return Map.of("profile", user, "next", "/developer.html");
    }

    @GetMapping("/auth/session")
    Profile session(Principal principal) {
        return accounts.active(principal.getName());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request) {
        request.getSession().invalidate();
        SecurityContextHolder.clearContext();
    }
}
