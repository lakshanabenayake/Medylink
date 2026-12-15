package com.pm.authservice.service;

import com.pm.authservice.dto.LoginRequestDTO;
import com.pm.authservice.util.JwtUtil;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;

@Service
public class AuthService {
    private final UserService users;
    private final PasswordEncoder passwords;
    private final JwtUtil jwt;
    public AuthService(UserService users, PasswordEncoder passwords, JwtUtil jwt) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
    }
    public Optional<String> authenticate(LoginRequestDTO input) {
        return users.findByEmail(input.email())
            .filter(u -> passwords.matches(input.password(),u.getPassword()))
            .map(u -> jwt.generateToken(u.getEmail(),u.getRole()));
    }
    public boolean validateToken(String token) { return jwt.validateToken(token); }
}
