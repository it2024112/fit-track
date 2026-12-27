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

    // Κράτηση χωρίς κλειδί idempotency (όπως πριν την Α2)
    public AppointmentView book(String userEmail, long slotId) {
        return book(userEmail, slotId, null);
    }

    // Κλείνει την ώρα για τον χρήστη. Πετάει:
    // NotFoundException, BusinessRuleException (SLOT_IN_PAST, ACTIVE_LIMIT_REACHED, SLOT_TAKEN,
    // INSUFFICIENT_SESSIONS, IDEMPOTENCY_KEY_CONFLICT), SessionsUnavailableException (η Sessions Service δεν απαντά).
    //
    // Α2: αν δοθεί κλειδί και έχει ήδη γίνει κράτηση με αυτό, επιστρέφουμε την ίδια κράτηση
    // (ίδιος χρήστης και ίδια ώρα) ή IDEMPOTENCY_KEY_CONFLICT (άλλη ώρα ή άλλος χρήστης).
    public AppointmentView book(String userEmail, long slotId, String idempotencyKey) {
        String key = (idempotencyKey == null || idempotencyKey.isBlank()) ? null : idempotencyKey.trim();

        // ---- Φάση 1: πρώτοι έλεγχοι (χωρίς συναλλαγή) ----
        User user = userRepository.findByEmail(userEmail)
                .filter(u -> u.getRole() == Role.USER)
                .orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε."));

        // Α2: έχει ήδη γίνει κράτηση με αυτό το κλειδί; Τότε δεν κάνουμε δεύτερη.
        if (key != null) {
            AppointmentView earlier = transactionTemplate.execute(s -> earlierBooking(key, user.getId(), slotId));
            if (earlier != null) {
                return earlier;
            }
        }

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

                // Α2: ξανά, μετά το κλείδωμα. Αν το ίδιο αίτημα ήρθε δύο φορές μαζί,
                // το δεύτερο περιμένει εδώ το πρώτο και μετά βρίσκει την κράτησή του.
                if (key != null) {
                    AppointmentView earlier = earlierBooking(key, lockedUser.getId(), slotId);
                    if (earlier != null) {
                        return earlier;
                    }
                }

                Slot freshSlot = slotRepository.findById(slotId)
                        .orElseThrow(() -> new NotFoundException("Η ώρα δεν βρέθηκε."));

                // Χ1: ξανά οι έλεγχοι, γιατί κάτι μπορεί να άλλαξε όσο ρωτούσαμε τη Sessions Service.
                checkRules(lockedUser, freshSlot);

                Appointment appointment = new Appointment(lockedUser, freshSlot);   // νέο = PENDING
                appointment.setBookingIdempotencyKey(key);
                freshSlot.setStatus(SlotStatus.BOOKED);
                appointmentRepository.saveAndFlush(appointment);

                return AppointmentView.from(appointment);
            });
        } catch (DataIntegrityViolationException e) {
            // Α2: το UNIQUE του κλειδιού σταμάτησε δεύτερη κράτηση με το ίδιο κλειδί
            if (key != null) {
                AppointmentView earlier = transactionTemplate.execute(s -> earlierBooking(key, user.getId(), slotId));
                if (earlier != null) {
                    return earlier;
                }
            }
            // R4 / R11: κάποιος άλλος έκλεισε την ίδια ώρα την ίδια στιγμή.
            // Ο partial unique index της βάσης άφησε μόνο τη μία κράτηση.
            throw new BusinessRuleException(BusinessError.SLOT_TAKEN,
                    "Η ώρα δεν είναι πλέον διαθέσιμη.");
        }
    }

    // Α2: η κράτηση που έγινε ήδη με αυτό το κλειδί, ή null αν δεν υπάρχει.
    // Αν το κλειδί χρησιμοποιήθηκε για άλλη ώρα ή από άλλον χρήστη → IDEMPOTENCY_KEY_CONFLICT.
    // Καλείται μέσα σε συναλλαγή (το AppointmentView διαβάζει και το slot / τον trainer).
    private AppointmentView earlierBooking(String key, long userId, long slotId) {
        return appointmentRepository.findByBookingIdempotencyKey(key)
                .map(a -> {
                    if (a.getUser().getId() != userId || a.getSlot().getId() != slotId) {
                        throw new BusinessRuleException(BusinessError.IDEMPOTENCY_KEY_CONFLICT,
                                "Το κλειδί του αιτήματος έχει ήδη χρησιμοποιηθεί για άλλη κράτηση.");
                    }
                    return AppointmentView.from(a);
                })
                .orElse(null);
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