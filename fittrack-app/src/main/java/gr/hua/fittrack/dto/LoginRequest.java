package gr.hua.fittrack.dto;

import jakarta.validation.constraints.NotBlank;

/** Σώμα του POST /api/auth/token. */
public record LoginRequest(
        @NotBlank String email,
        @NotBlank String password) {
}