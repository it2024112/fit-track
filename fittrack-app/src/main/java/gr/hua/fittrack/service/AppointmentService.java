package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.AppointmentView;
import org.springframework.stereotype.Service;

import java.util.List;

// Λίστες ραντεβού και αλλαγές κατάστασης (FR7, FR11, FR12, FR13, FR14).
@Service
public class AppointmentService {

    // Τα ραντεβού του χρήστη (FR7).
    public List<AppointmentView> listForUser(String userEmail) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Τα ραντεβού του trainer (FR11).
    public List<AppointmentView> listForTrainer(String trainerEmail) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Αποδοχή από trainer: χρεώνει μία συνεδρία (FR12). Πετάει NotFoundException,
    // BusinessRuleException (APPOINTMENT_IN_PAST, INVALID_STATE, INSUFFICIENT_SESSIONS).
    public AppointmentView accept(String trainerEmail, long appointmentId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Απόρριψη από trainer (FR13). Πετάει NotFoundException, BusinessRuleException (INVALID_STATE).
    public AppointmentView reject(String trainerEmail, long appointmentId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Ακύρωση επιβεβαιωμένου ραντεβού ΜΟΝΟ από τον trainer (FR14, R7).
    // Γίνεται επιστροφή της συνεδρίας (R8). Ο χρήστης δεν ακυρώνει ραντεβού.
    // Πετάει NotFoundException, BusinessRuleException (INVALID_STATE).
    public AppointmentView cancel(String trainerEmail, long appointmentId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }
}