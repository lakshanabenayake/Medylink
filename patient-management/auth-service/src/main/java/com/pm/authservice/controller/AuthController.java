package com.pm.authservice.controller;

import com.pm.authservice.service.AuthService;
import com.pm.authservice.dto.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;

@RestController
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/login") @Operation(summary="Issue a token")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO input) {
        return auth.authenticate(input).map(t -> ResponseEntity.ok(new LoginResponseDTO(t)))
            .orElseGet(() -> ResponseEntity.status(401).build());
    }

    @GetMapping("/validate") @Operation(summary="Check a bearer token")
    public ResponseEntity<Void> validate(@RequestHeader(value="Authorization",required=false) String header) {
        boolean ok = header != null && header.startsWith("Bearer ") && auth.validateToken(header.substring(7));
        return ResponseEntity.status(ok ? 200 : 401).build();
    }
}
