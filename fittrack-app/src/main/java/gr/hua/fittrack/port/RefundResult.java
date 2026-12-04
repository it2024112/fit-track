package gr.hua.fittrack.port;

// Το αποτέλεσμα μιας επιτυχημένης επιστροφής συνεδρίας
public record RefundResult(
        String refundId,        // π.χ. "rf_31c9"
        String chargeId,        // ποια χρέωση επιστράφηκε
        int remainingSessions   // πόσες συνεδρίες έχει τώρα ο χρήστης
) {
}