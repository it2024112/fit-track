package gr.hua.fittrack.dto;

import jakarta.validation.constraints.NotNull;

// Σώμα του POST /api/appointments, π.χ. {"slotId": 5}
public record BookingRequest(
        @NotNull(message = "Το slotId είναι υποχρεωτικό") Long slotId) {
}