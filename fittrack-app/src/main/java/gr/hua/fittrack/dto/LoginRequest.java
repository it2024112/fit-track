package gr.hua.fittrack.dto;

import jakarta.validation.constraints.NotBlank;

/** Σώμα του POST /api/auth/token. */
public record LoginRequest(
        @NotBlank(message = "Το email είναι υποχρεωτικό") String email,
        @NotBlank(message = "Ο κωδικός είναι υποχρεωτικός") String password) {
}