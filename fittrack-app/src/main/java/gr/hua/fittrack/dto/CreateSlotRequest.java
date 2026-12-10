package gr.hua.fittrack.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

// Σώμα του POST /api/slots, π.χ. {"startTime": "2026-12-12T14:00:00"} (ώρα UTC)
public record CreateSlotRequest(
        @NotNull(message = "Το startTime είναι υποχρεωτικό") LocalDateTime startTime) {
}