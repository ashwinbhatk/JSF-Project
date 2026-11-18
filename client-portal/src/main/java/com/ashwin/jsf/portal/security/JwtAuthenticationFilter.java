package com.ashwin.jsf.portal.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Arrays;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public final class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final ClientTokens tokens;

    public JwtAuthenticationFilter(ClientTokens tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String authorization = request.getHeader("Authorization");
        try {
            if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() > 8200) {
                throw new IllegalArgumentException();
            }
            var claims = tokens.verify(authorization.substring(7));
            var authorities = Arrays.stream(claims.scope().split(" "))
                    .map(s -> new SimpleGrantedAuthority("SCOPE_" + s)).toList();
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(claims.sub(), null, authorities));
            SecurityContextHolder.setContext(context);
        } catch (RuntimeException invalid) {
            response.setHeader("WWW-Authenticate", "Bearer");
            response.setStatus(401);
            return;
        }
        chain.doFilter(request, response);
    }
}
