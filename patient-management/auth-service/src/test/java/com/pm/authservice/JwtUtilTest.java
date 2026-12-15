package com.pm.authservice;

import com.pm.authservice.util.JwtUtil;
import io.jsonwebtoken.Jwts;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {
    private final javax.crypto.SecretKey key = Jwts.SIG.HS256.key().build();
    private final JwtUtil jwt = new JwtUtil(Base64.getEncoder().encodeToString(key.getEncoded()));

    @Test void acceptsOnlyTokensSignedByThisIssuer() {
        var token = jwt.generateToken("demo@example.com", "ADMIN");
        assertTrue(jwt.validateToken(token));
        var other = new JwtUtil(Base64.getEncoder().encodeToString(Jwts.SIG.HS256.key().build().getEncoded()));
        assertFalse(other.validateToken(token));
        assertFalse(jwt.validateToken("malformed"));
        assertFalse(jwt.validateToken(""));
    }

    @Test void rejectsExpiredAndIncompleteTokens() {
        var expired = Date.from(Instant.now().minusSeconds(60));
        assertFalse(jwt.validateToken(Jwts.builder().subject("demo").expiration(expired).signWith(key).compact()));
        assertFalse(jwt.validateToken(Jwts.builder().subject("demo").signWith(key).compact()));
        assertFalse(jwt.validateToken(Jwts.builder().expiration(new Date(System.currentTimeMillis()+60000))
            .signWith(key).compact()));
    }
}
