package gr.hua.fittrack.port;

// Το αποτέλεσμα μιας επιτυχημένης χρέωσης στη Sessions Service
public record ChargeResult(
        String chargeId,        // π.χ. "ch_8f2a", το κρατάμε στο ραντεβού για την επιστροφή
        long memberId,          // ο χρήστης (το id του στο FitTrack)
        long appointmentId,     // το ραντεβού που χρεώθηκε
        int remainingSessions   // πόσες συνεδρίες έμειναν μετά τη χρέωση
) {
}