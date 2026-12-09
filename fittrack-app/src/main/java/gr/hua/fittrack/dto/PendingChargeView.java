package gr.hua.fittrack.dto;

import java.time.LocalDateTime;

// Ένα ραντεβού σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ, με ό,τι χρειάζεται το reconciliation:
// το ίδιο κλειδί για να ξαναρωτήσει τη Sessions Service, και την ώρα του ραντεβού
// (αν πέρασε, δεν γίνεται νέα χρέωση, όπως στον κανόνα R6).
public record PendingChargeView(
        long appointmentId,
        long userId,
        String idempotencyKey,
        LocalDateTime startTime
) {
}