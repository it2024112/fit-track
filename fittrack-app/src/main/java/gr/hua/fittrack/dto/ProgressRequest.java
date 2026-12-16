package gr.hua.fittrack.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

// Σώμα του POST /api/progress, π.χ. {"entryDate": "2026-12-16", "weightKg": 71.8, "note": "μετά τις γιορτές"}
public record ProgressRequest(
        @NotNull(message = "Η ημερομηνία είναι υποχρεωτική") LocalDate entryDate,
        @NotNull(message = "Το βάρος είναι υποχρεωτικό")
        @Positive(message = "Το βάρος πρέπει να είναι μεγαλύτερο από 0")
        @Digits(integer = 3, fraction = 2, message = "Το βάρος γράφεται με έως 3 ψηφία και 2 δεκαδικά")
        BigDecimal weightKg,
        @Size(max = 500, message = "Η σημείωση είναι έως 500 χαρακτήρες") String note) {
}