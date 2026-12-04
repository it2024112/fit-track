package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.AppointmentView;
import org.springframework.stereotype.Service;

import java.util.List;

// Λίστες ραντεβού και αλλαγές κατάστασης (FR6, FR7, FR11, FR12).
@Service
public class AppointmentService {

    // Τα ραντεβού του χρήστη.
    public List<AppointmentView> listForUser(String userEmail) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Τα ραντεβού του trainer.
    public List<AppointmentView> listForTrainer(String trainerEmail) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Αποδοχή από trainer: χρεώνει μία συνεδρία. Πετάει NotFoundException,
    // BusinessRuleException (APPOINTMENT_IN_PAST, INVALID_STATE, INSUFFICIENT_SESSIONS).
    public AppointmentView accept(String trainerEmail, long appointmentId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Απόρριψη από trainer. Πετάει NotFoundException, BusinessRuleException (INVALID_STATE).
    public AppointmentView reject(String trainerEmail, long appointmentId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Ακύρωση από χρήστη: αν είχε χρεωθεί, γίνεται επιστροφή. Πετάει NotFoundException,
    // BusinessRuleException (INVALID_STATE).
    public AppointmentView cancel(String userEmail, long appointmentId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }
}