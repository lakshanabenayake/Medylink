package com.pm.authservice.util;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.util.*;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtUtil {
    private final SecretKey key;
    public JwtUtil(@Value("${jwt.secret}") String secret) {
        key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
    }
    public String generateToken(String email, String role) {
        var now = Instant.now();
        return Jwts.builder().subject(email).claim("role",role).issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(36000))).signWith(key).compact();
    }
    public boolean validateToken(String token) {
        try {
            var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return claims.getSubject() != null && claims.getExpiration() != null;
        } catch (JwtException | IllegalArgumentException ex) { return false; }
    }
}
