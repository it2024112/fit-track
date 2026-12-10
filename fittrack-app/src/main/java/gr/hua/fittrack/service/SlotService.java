package gr.hua.fittrack.service;

import gr.hua.fittrack.domain.AppointmentStatus;
import gr.hua.fittrack.domain.Role;
import gr.hua.fittrack.domain.Slot;
import gr.hua.fittrack.domain.SlotStatus;
import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.dto.SlotView;
import gr.hua.fittrack.exception.BusinessError;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.repository.AppointmentRepository;
import gr.hua.fittrack.repository.SlotRepository;
import gr.hua.fittrack.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// Οι ώρες των trainers: προβολή, δημιουργία, διαγραφή (FR5, FR10).
@Service
public class SlotService {

    private final SlotRepository slotRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;

    public SlotService(SlotRepository slotRepository,
                       AppointmentRepository appointmentRepository,
                       UserRepository userRepository) {
        this.slotRepository = slotRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
    }

    // Οι ελεύθερες μελλοντικές ώρες ενός trainer (για τον χρήστη, FR5, R2).
    @Transactional(readOnly = true)
    public List<SlotView> availableSlots(long trainerId) {
        return slotRepository
                .findByTrainerIdAndStatusAndStartTimeAfterOrderByStartTimeAsc(
                        trainerId, SlotStatus.AVAILABLE, LocalDateTime.now())
                .stream().map(SlotView::from).toList();
    }

    // Όλες οι ώρες του συνδεδεμένου trainer.
    @Transactional(readOnly = true)
    public List<SlotView> slotsOfTrainer(String trainerEmail) {
        User trainer = findTrainer(trainerEmail);
        return slotRepository.findByTrainerIdOrderByStartTimeAsc(trainer.getId())
                .stream().map(SlotView::from).toList();
    }

    // Νέα ώρα (FR10). Πετάει BusinessRuleException (SLOT_IN_PAST, SLOT_OVERLAP).
    @Transactional
    public SlotView createSlot(String trainerEmail, LocalDateTime startTime) {
        User trainer = findTrainer(trainerEmail);

        // R2: όχι ώρα στο παρελθόν
        if (!startTime.isAfter(LocalDateTime.now())) {
            throw new BusinessRuleException(BusinessError.SLOT_IN_PAST,
                    "Η ώρα έχει ήδη περάσει.");
        }

        // R3: κάθε ώρα κρατά 60 λεπτά, άρα επικαλύπτεται με κάθε άλλη ώρα του ίδιου trainer
        // που ξεκινά λιγότερο από 60 λεπτά πριν ή μετά.
        boolean overlap = slotRepository.existsByTrainerIdAndStartTimeAfterAndStartTimeBefore(
                trainer.getId(),
                startTime.minusMinutes(Slot.DURATION_MINUTES),
                startTime.plusMinutes(Slot.DURATION_MINUTES));
        if (overlap) {
            throw new BusinessRuleException(BusinessError.SLOT_OVERLAP,
                    "Η ώρα επικαλύπτεται με άλλη ώρα σας.");
        }

        try {
            Slot slot = slotRepository.saveAndFlush(new Slot(trainer, startTime));
            return SlotView.from(slot);
        } catch (DataIntegrityViolationException e) {
            // Δύο ταυτόχρονα αιτήματα για την ίδια ώρα: το UNIQUE(trainer_id, start_time) της βάσης
            // αφήνει να γραφτεί μόνο το ένα.
            throw new BusinessRuleException(BusinessError.SLOT_OVERLAP,
                    "Η ώρα επικαλύπτεται με άλλη ώρα σας.");
        }
    }

    // Διαγραφή ώρας (FR10). Πετάει NotFoundException ή BusinessRuleException (SLOT_HAS_ACTIVE_APPOINTMENT).
    @Transactional
    public void deleteSlot(String trainerEmail, long slotId) {
        User trainer = findTrainer(trainerEmail);

        // R9: ώρα που δεν υπάρχει ή ανήκει σε άλλον trainer → "δεν βρέθηκε"
        Slot slot = slotRepository.findById(slotId)
                .filter(s -> s.getTrainer().getId().equals(trainer.getId()))
                .orElseThrow(() -> new NotFoundException("Η ώρα δεν βρέθηκε."));

        if (appointmentRepository.existsBySlotIdAndStatusIn(slotId, AppointmentStatus.ACTIVE)) {
            throw new BusinessRuleException(BusinessError.SLOT_HAS_ACTIVE_APPOINTMENT,
                    "Η ώρα έχει ενεργό ραντεβού και δεν μπορεί να διαγραφεί.");
        }
        if (appointmentRepository.existsBySlotId(slotId)) {
            throw new BusinessRuleException(BusinessError.SLOT_HAS_ACTIVE_APPOINTMENT,
                    "Η ώρα έχει ιστορικό ραντεβού και δεν μπορεί να διαγραφεί.");
        }

        slotRepository.delete(slot);
    }

    // Βρίσκει τον συνδεδεμένο trainer από το email του.
    private User findTrainer(String email) {
        return userRepository.findByEmail(email)
                .filter(u -> u.getRole() == Role.TRAINER)
                .orElseThrow(() -> new NotFoundException("Ο trainer δεν βρέθηκε."));
    }
}