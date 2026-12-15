package com.pm.authservice.dto;

import jakarta.validation.constraints.*;
public record LoginRequestDTO(@NotBlank @Email String email, @NotBlank @Size(min=8) String password) {}
