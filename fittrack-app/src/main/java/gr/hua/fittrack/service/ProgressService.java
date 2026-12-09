package gr.hua.fittrack.service;

import gr.hua.fittrack.domain.ProgressEntry;
import gr.hua.fittrack.domain.Role;
import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.dto.ProgressView;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.repository.AppointmentRepository;
import gr.hua.fittrack.repository.ProgressEntryRepository;
import gr.hua.fittrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// Πρόοδος χρήστη: καταγραφή και προβολή (FR8), και προβολή από τον trainer (FR17).
@Service
public class ProgressService {

    private final ProgressEntryRepository progressEntryRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;

    public ProgressService(ProgressEntryRepository progressEntryRepository,
                           UserRepository userRepository,
                           AppointmentRepository appointmentRepository) {
        this.progressEntryRepository = progressEntryRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
    }

    // Νέα καταγραφή προόδου από τον χρήστη (FR8).
    // Το βάρος πρέπει να είναι > 0 (το ελέγχει και η βάση με CHECK· ο έλεγχος στη φόρμα γίνεται στο DTO).
    @Transactional
    public ProgressView addEntry(String userEmail, LocalDate entryDate, BigDecimal weightKg, String note) {
        User user = findUser(userEmail, Role.USER);
        ProgressEntry entry = progressEntryRepository.save(
                new ProgressEntry(user, entryDate, weightKg, note));
        return ProgressView.from(entry);
    }

    // Η πρόοδος του ίδιου του χρήστη, νεότερη πρώτα (FR8, R9: μόνο τα δικά του).
    @Transactional(readOnly = true)
    public List<ProgressView> listForUser(String userEmail) {
        User user = findUser(userEmail, Role.USER);
        return progressEntryRepository.findByUserIdOrderByEntryDateDesc(user.getId())
                .stream().map(ProgressView::from).toList();
    }

    // Ο trainer βλέπει την πρόοδο ενός χρήστη ΜΟΝΟ αν έχουν ραντεβού μαζί (FR17, R9).
    // Αλλιώς "δεν βρέθηκε", ώστε να μη μαθαίνει καν ότι ο χρήστης υπάρχει.
    @Transactional(readOnly = true)
    public List<ProgressView> listForTrainer(String trainerEmail, long userId) {
        User trainer = findUser(trainerEmail, Role.TRAINER);
        if (!appointmentRepository.existsBySlotTrainerIdAndUserId(trainer.getId(), userId)) {
            throw new NotFoundException("Ο χρήστης δεν βρέθηκε.");
        }
        return progressEntryRepository.findByUserIdOrderByEntryDateDesc(userId)
                .stream().map(ProgressView::from).toList();
    }

    // Βρίσκει τον συνδεδεμένο λογαριασμό από το email και ελέγχει τον ρόλο.
    private User findUser(String email, Role role) {
        return userRepository.findByEmail(email)
                .filter(u -> u.getRole() == role)
                .orElseThrow(() -> new NotFoundException("Ο λογαριασμός δεν βρέθηκε."));
    }
}