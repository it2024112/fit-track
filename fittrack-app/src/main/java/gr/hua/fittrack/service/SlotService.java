package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.SlotView;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

// Οι ώρες των trainers: προβολή, δημιουργία, διαγραφή (FR4, FR9, FR10).
@Service
public class SlotService {

    // Οι ελεύθερες μελλοντικές ώρες ενός trainer (για τον χρήστη).
    public List<SlotView> availableSlots(long trainerId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Όλες οι ώρες του συνδεδεμένου trainer.
    public List<SlotView> slotsOfTrainer(String trainerEmail) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Νέα ώρα. Πετάει BusinessRuleException (SLOT_IN_PAST, SLOT_OVERLAP).
    public SlotView createSlot(String trainerEmail, LocalDateTime startTime) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }

    // Διαγραφή ώρας. Πετάει NotFoundException ή BusinessRuleException (SLOT_HAS_ACTIVE_APPOINTMENT).
    public void deleteSlot(String trainerEmail, long slotId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }
}