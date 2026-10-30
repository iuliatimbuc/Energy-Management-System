package ro.ds.auth.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        @NotBlank @Size(min = 4, max = 100) String password,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email) {}