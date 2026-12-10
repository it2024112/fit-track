package gr.hua.fittrack.service;

import gr.hua.fittrack.domain.Appointment;
import gr.hua.fittrack.domain.AppointmentStatus;
import gr.hua.fittrack.domain.Role;
import gr.hua.fittrack.domain.Slot;
import gr.hua.fittrack.domain.SlotStatus;
import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.exception.BusinessError;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.port.SessionsPort;
import gr.hua.fittrack.repository.AppointmentRepository;
import gr.hua.fittrack.repository.SlotRepository;
import gr.hua.fittrack.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

// Κράτηση ραντεβού από χρήστη (FR6).
@Service
public class BookingService {

    // R1: το πολύ 20 ενεργά μελλοντικά ραντεβού ανά χρήστη
    public static final int MAX_ACTIVE_APPOINTMENTS = 20;

    private final UserRepository userRepository;
    private final SlotRepository slotRepository;
    private final AppointmentRepository appointmentRepository;
    private final SessionsPort sessionsPort;
    private final TransactionTemplate transactionTemplate;

    public BookingService(UserRepository userRepository,
                          SlotRepository slotRepository,
                          AppointmentRepository appointmentRepository,
                          SessionsPort sessionsPort,
                          TransactionTemplate transactionTemplate) {
        this.userRepository = userRepository;
        this.slotRepository = slotRepository;
        this.appointmentRepository = appointmentRepository;
        this.sessionsPort = sessionsPort;
        this.transactionTemplate = transactionTemplate;
    }

    // Κλείνει την ώρα για τον χρήστη. Πετάει:
    // NotFoundException, BusinessRuleException (SLOT_IN_PAST, ACTIVE_LIMIT_REACHED, SLOT_TAKEN,
    // INSUFFICIENT_SESSIONS), SessionsUnavailableException (η Sessions Service δεν απαντά).
    public AppointmentView book(String userEmail, long slotId) {

        // ---- Φάση 1: πρώτοι έλεγχοι (χωρίς συναλλαγή) ----
        User user = userRepository.findByEmail(userEmail)
                .filter(u -> u.getRole() == Role.USER)
                .orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε."));
        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new NotFoundException("Η ώρα δεν βρέθηκε."));

        checkRules(user, slot);

        // ---- Φάση 2: υπόλοιπο συνεδριών από τη Sessions Service (R5) ----
        // Αν η υπηρεσία δεν απαντά, ο adapter πετάει SessionsUnavailableException και η κράτηση δεν γίνεται.
        int balance = sessionsPort.getBalance(user.getId());
        if (balance < 1) {
            throw new BusinessRuleException(BusinessError.INSUFFICIENT_SESSIONS,
                    "Δεν έχετε διαθέσιμες συνεδρίες.");
        }

        // ---- Φάση 3: μία συναλλαγή (R12) ----
        try {
            return transactionTemplate.execute(status -> {
                // Χ2: κλειδώνουμε τη γραμμή του χρήστη, ώστε δύο ταυτόχρονες κρατήσεις
                // του ίδιου χρήστη να μη μετρήσουν και οι δύο "19 ενεργά".
                User lockedUser = userRepository.findByIdForUpdate(user.getId())
                        .orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε."));
                Slot freshSlot = slotRepository.findById(slotId)
                        .orElseThrow(() -> new NotFoundException("Η ώρα δεν βρέθηκε."));

                // Χ1: ξανά οι έλεγχοι, γιατί κάτι μπορεί να άλλαξε όσο ρωτούσαμε τη Sessions Service.
                checkRules(lockedUser, freshSlot);

                Appointment appointment = new Appointment(lockedUser, freshSlot);   // νέο = PENDING
                freshSlot.setStatus(SlotStatus.BOOKED);
                appointmentRepository.saveAndFlush(appointment);

                return AppointmentView.from(appointment);
            });
        } catch (DataIntegrityViolationException e) {
            // R4 / R11: κάποιος άλλος έκλεισε την ίδια ώρα την ίδια στιγμή.
            // Ο partial unique index της βάσης άφησε μόνο τη μία κράτηση.
            throw new BusinessRuleException(BusinessError.SLOT_TAKEN,
                    "Η ώρα δεν είναι πλέον διαθέσιμη.");
        }
    }

    // Οι κανόνες που ελέγχονται και πριν και μέσα στη συναλλαγή (Χ1).
    private void checkRules(User user, Slot slot) {
        LocalDateTime now = LocalDateTime.now();

        // R2: όχι κράτηση σε ώρα που πέρασε
        if (!slot.getStartTime().isAfter(now)) {
            throw new BusinessRuleException(BusinessError.SLOT_IN_PAST,
                    "Η ώρα έχει ήδη περάσει.");
        }
        // R4: η ώρα πρέπει να είναι ελεύθερη
        if (slot.getStatus() != SlotStatus.AVAILABLE) {
            throw new BusinessRuleException(BusinessError.SLOT_TAKEN,
                    "Η ώρα δεν είναι πλέον διαθέσιμη.");
        }
        // R1: το πολύ 20 ενεργά μελλοντικά ραντεβού
        long active = appointmentRepository.countByUserIdAndStatusInAndSlotStartTimeAfter(
                user.getId(), AppointmentStatus.ACTIVE, now);
        if (active >= MAX_ACTIVE_APPOINTMENTS) {
            throw new BusinessRuleException(BusinessError.ACTIVE_LIMIT_REACHED,
                    "Έχετε ήδη " + MAX_ACTIVE_APPOINTMENTS + " ενεργά ραντεβού.");
        }
    }
}