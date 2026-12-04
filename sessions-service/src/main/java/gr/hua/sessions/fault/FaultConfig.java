package gr.hua.sessions.fault;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// Οι ρυθμίσεις της προσομοιωμένης βλάβης (POST /admin/faults).
// Όλα τα πεδία είναι προαιρετικά· όσα λείπουν παίρνουν την τιμή «καμία βλάβη».
public record FaultConfig(
        @Min(0) Long delayMs,                                   // καθυστέρηση κάθε απάντησης
        @DecimalMin("0.0") @DecimalMax("1.0") Double errorRate, // ποσοστό κλήσεων με 5xx (0 έως 1)
        @Min(500) @Max(599) Integer errorStatus,                // ποιο 5xx
        Boolean malformedResponse) {                            // χαλασμένο JSON στην απάντηση

    // Προεπιλογές για όσα πεδία δεν στάλθηκαν
    public FaultConfig {
        if (delayMs == null) delayMs = 0L;
        if (errorRate == null) errorRate = 0.0;
        if (errorStatus == null) errorStatus = 503;
        if (malformedResponse == null) malformedResponse = false;
    }

    // Κανονική λειτουργία, χωρίς βλάβες
    public static final FaultConfig NONE = new FaultConfig(0L, 0.0, 503, false);

    public int statusOrDefault() {
        return errorStatus;
    }
}