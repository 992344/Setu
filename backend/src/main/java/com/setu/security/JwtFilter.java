package com.setu.security;

import com.setu.domain.AppUser;
import com.setu.repo.AppUserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Reads the bearer token and loads the user on every request, so a user the admin
 * blocks loses access on the very next call.
 */
@Component
public class JwtFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final AppUserRepository users;

    public JwtFilter(JwtService jwt, AppUserRepository users) {
        this.jwt = jwt;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims c = jwt.parse(header.substring(7));
                AppUser u = users.findById(Long.parseLong(c.getSubject())).orElse(null);
                boolean sameDevice = u != null && (u.getDeviceId() == null
                        || Objects.equals(u.getDeviceId(), c.get("dev", String.class)));
                if (u != null && u.isActive() && sameDevice) {
                    var auth = new UsernamePasswordAuthenticationToken(u, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    if (u.getLastActiveAt() == null
                            || u.getLastActiveAt().isBefore(Instant.now().minus(Duration.ofMinutes(10)))) {
                        u.setLastActiveAt(Instant.now());
                        users.save(u);
                    }
                }
            } catch (JwtException | IllegalArgumentException ignored) {
                // invalid token: request continues unauthenticated and is rejected by the security rules
            }
        }
        chain.doFilter(req, res);
    }
}
