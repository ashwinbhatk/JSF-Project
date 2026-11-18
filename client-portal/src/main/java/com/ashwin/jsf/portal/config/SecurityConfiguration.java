package com.ashwin.jsf.portal.config;

import com.ashwin.jsf.portal.security.*;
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
    SecurityFilterChain bearer(HttpSecurity http, ClientTokens tokens) throws Exception {
        return http.securityMatcher("/api/profile", "/api/protected")
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(c -> c.disable()).requestCache(c -> c.disable())
                .addFilterBefore(new JwtAuthenticationFilter(tokens), AuthorizationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasAuthority("SCOPE_profile")).build();
    }

    @Bean
    SecurityFilterChain browser(HttpSecurity http) throws Exception {
        return http.headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'"))).logout(l -> l.disable()).requestCache(c -> c.disable())
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.setStatus(401)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/index.html", "/style.css", "/client.js", "/auth/login", "/auth/callback", "/auth/token", "/auth/refresh", "/auth/logout", "/api/session/csrf").permitAll()
                        .anyRequest().denyAll()).build();
    }
}
