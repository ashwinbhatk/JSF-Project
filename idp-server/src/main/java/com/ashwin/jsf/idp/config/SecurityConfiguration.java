package com.ashwin.jsf.idp.config;

import com.ashwin.jsf.idp.security.*;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
public class SecurityConfiguration {
    @Bean
    @Order(1)
    SecurityFilterChain bearer(HttpSecurity http, AccessTokens tokens) throws Exception {
        return http.securityMatcher("/api/me")
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(c -> c.disable()).requestCache(c -> c.disable())
                .addFilterBefore(new JwtAuthenticationFilter(tokens), AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasAuthority("SCOPE_profile")).build();
    }

    @Bean
    SecurityFilterChain browser(HttpSecurity http) throws Exception {
        return http.headers(h -> h.contentSecurityPolicy(p -> p.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'"))).csrf(c -> c.ignoringRequestMatchers("/oauth2/token", "/oauth2/revoke", "/oauth2/introspect")).logout(l -> l.disable()).requestCache(c -> c.disable())
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.setStatus(401)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/login.html", "/register.html", "/consent.html", "/developer", "/developer.html", "/error.html", "/style.css", "/identity.js").permitAll()
                        .requestMatchers("/auth/register", "/auth/login", "/api/session/csrf", "/.well-known/jwks.json", "/oauth2/authorize", "/oauth2/token", "/oauth2/revoke", "/oauth2/introspect").permitAll()
                        .requestMatchers("/auth/session", "/auth/logout", "/developer/clients", "/developer/clients/**", "/oauth2/consent").authenticated()
                        .anyRequest().denyAll()).build();
    }
}
