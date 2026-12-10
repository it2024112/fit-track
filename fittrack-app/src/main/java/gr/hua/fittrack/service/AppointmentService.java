package gr.hua.fittrack.service;

import gr.hua.fittrack.domain.Appointment;
import gr.hua.fittrack.domain.AppointmentStatus;
import gr.hua.fittrack.domain.RefundStatus;
import gr.hua.fittrack.domain.Role;
import gr.hua.fittrack.domain.Slot;
import gr.hua.fittrack.domain.SlotStatus;
import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.dto.PendingChargeView;
import gr.hua.fittrack.exception.AlreadyRefundedException;
import gr.hua.fittrack.exception.BusinessError;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.ChargeNotFoundException;
import gr.hua.fittrack.exception.InsufficientSessionsException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.exception.SessionsOutcomeUnknownException;
import gr.hua.fittrack.port.ChargeResult;
import gr.hua.fittrack.port.SessionsPort;
import gr.hua.fittrack.repository.AppointmentRepository;
import gr.hua.fittrack.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

// Λίστες ραντεβού, αλλαγές κατάστασης και σημειώσεις (FR7, FR11, FR12, FR13, FR14, FR15).
@Service
public class AppointmentService {

    private static final Logger log = LoggerFactory.getLogger(AppointmentService.class);

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final SessionsPort sessionsPort;
    private final TransactionTemplate transactionTemplate;

    public AppointmentService(UserRepository userRepository,
                              AppointmentRepository appointmentRepository,
                              SessionsPort sessionsPort,
                              TransactionTemplate transactionTemplate) {
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.sessionsPort = sessionsPort;
        this.transactionTemplate = transactionTemplate;
    }

    // Τα στοιχεία που χρειάζονται για την κλήση στη Sessions Service, έξω από τη συναλλαγή.
    private record PendingCharge(long userId, String key) {}
    private record PendingRefund(String chargeId, String key) {}

    // Τα ραντεβού του χρήστη (FR7). Περιέχουν και τις σημειώσεις του trainer (FR9).
    @Transactional(readOnly = true)
    public List<AppointmentView> listForUser(String userEmail) {
        User user = findUser(userEmail, Role.USER);
        return appointmentRepository.findByUserIdOrderBySlotStartTimeDesc(user.getId())
                .stream().map(AppointmentView::from).toList();
    }

    // Τα ραντεβού του trainer (FR11).
    @Transactional(readOnly = true)
    public List<AppointmentView> listForTrainer(String trainerEmail) {
        User trainer = findUser(trainerEmail, Role.TRAINER);
        return appointmentRepository.findBySlotTrainerIdOrderBySlotStartTimeDesc(trainer.getId())
                .stream().map(AppointmentView::from).toList();
    }

    // Αποδοχή από trainer: χρεώνει μία συνεδρία (FR12). Πετάει NotFoundException,
    // BusinessRuleException (APPOINTMENT_IN_PAST, INVALID_STATE, INSUFFICIENT_SESSIONS).
    // Αν δεν ξέρουμε αν έγινε η χρέωση, επιστρέφει το ραντεβού σε CHARGE_IN_PROGRESS.
    public AppointmentView accept(String trainerEmail, long appointmentId) {

        // Συναλλαγή 1: ΣΕ ΑΝΑΜΟΝΗ → ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ, και αποθηκεύουμε το κλειδί ΠΡΙΝ τη χρέωση.
        PendingCharge pending = transactionTemplate.execute(status -> {
            User trainer = findUser(trainerEmail, Role.TRAINER);
            Appointment a = findOwnedForUpdate(trainer, appointmentId);

            if (a.getStatus() != AppointmentStatus.PENDING) {
                throw invalidState();
            }
            // R6: όχι αποδοχή ραντεβού που η ώρα του πέρασε
            if (!a.getSlot().getStartTime().isAfter(LocalDateTime.now())) {
                throw new BusinessRuleException(BusinessError.APPOINTMENT_IN_PAST,
                        "Η ώρα του ραντεβού έχει περάσει.");
            }
            String key = UUID.randomUUID().toString();
            a.setStatus(AppointmentStatus.CHARGE_IN_PROGRESS);
            a.setChargeIdempotencyKey(key);
            return new PendingCharge(a.getUser().getId(), key);
        });

        // Κλήση στη Sessions Service (έξω από συναλλαγή).
        try {
            ChargeResult result = sessionsPort.charge(pending.userId(), appointmentId, pending.key());
            // Συναλλαγή 2: επιτυχία → ΕΠΙΒΕΒΑΙΩΜΕΝΟ
            return update(appointmentId, a -> {
                a.setStatus(AppointmentStatus.CONFIRMED);
                a.setChargeId(result.chargeId());
            });

        } catch (InsufficientSessionsException e) {
            // Ο χρήστης δεν έχει συνεδρίες → ΑΠΟΤΥΧΙΑ ΧΡΕΩΣΗΣ και η ώρα ξαναγίνεται ελεύθερη.
            update(appointmentId, a -> {
                a.setStatus(AppointmentStatus.CHARGE_FAILED);
                releaseSlotIfFuture(a);
            });
            throw new BusinessRuleException(BusinessError.INSUFFICIENT_SESSIONS,
                    "Ο χρήστης δεν έχει διαθέσιμες συνεδρίες. Το ραντεβού σημειώθηκε ως αποτυχία χρέωσης.");

        } catch (SessionsOutcomeUnknownException e) {
            // Δεν ξέρουμε αν έγινε η χρέωση: το ραντεβού ΜΕΝΕΙ σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ
            // (δεν κρύβουμε την αβεβαιότητα). Το reconciliation θα το ξεκαθαρίσει με το ίδιο κλειδί.
            log.warn("Άγνωστο αποτέλεσμα χρέωσης για το ραντεβού {} (κλειδί {})",
                    appointmentId, pending.key(), e);
            return view(appointmentId);
        }
    }

    // Απόρριψη από trainer (FR13). Πετάει NotFoundException, BusinessRuleException (INVALID_STATE).
    public AppointmentView reject(String trainerEmail, long appointmentId) {
        return transactionTemplate.execute(status -> {
            User trainer = findUser(trainerEmail, Role.TRAINER);
            Appointment a = findOwnedForUpdate(trainer, appointmentId);

            if (a.getStatus() != AppointmentStatus.PENDING) {
                throw invalidState();
            }
            a.setStatus(AppointmentStatus.CANCELLED);
            releaseSlotIfFuture(a);
            return AppointmentView.from(a);
        });
    }

    // Ακύρωση επιβεβαιωμένου ραντεβού ΜΟΝΟ από τον trainer (FR14, R7).
    // Γίνεται επιστροφή της συνεδρίας (R8). Ο χρήστης δεν ακυρώνει ραντεβού.
    // Πετάει NotFoundException, BusinessRuleException (INVALID_STATE).
    public AppointmentView cancel(String trainerEmail, long appointmentId) {

        // Συναλλαγή 1: ΕΠΙΒΕΒΑΙΩΜΕΝΟ → ΑΚΥΡΩΜΕΝΟ, επιστροφή "σε εκκρεμότητα", κλειδί αποθηκευμένο.
        PendingRefund pending = transactionTemplate.execute(status -> {
            User trainer = findUser(trainerEmail, Role.TRAINER);
            Appointment a = findOwnedForUpdate(trainer, appointmentId);

            if (a.getStatus() != AppointmentStatus.CONFIRMED) {
                throw invalidState();
            }
            String key = UUID.randomUUID().toString();
            a.setStatus(AppointmentStatus.CANCELLED);
            a.setRefundStatus(RefundStatus.PENDING);
            a.setRefundIdempotencyKey(key);
            releaseSlotIfFuture(a);
            return new PendingRefund(a.getChargeId(), key);
        });

        // Επιστροφή της συνεδρίας (αντισταθμιστική ενέργεια, R8). Η ακύρωση ισχύει σε κάθε περίπτωση.
        try {
            sessionsPort.refund(pending.chargeId(), pending.key());
            return update(appointmentId, a -> a.setRefundStatus(RefundStatus.COMPLETED));

        } catch (AlreadyRefundedException e) {
            // Η συνεδρία είχε ήδη επιστραφεί: το θεωρούμε ολοκληρωμένο.
            return update(appointmentId, a -> a.setRefundStatus(RefundStatus.COMPLETED));

        } catch (ChargeNotFoundException e) {
            // Δεν θα έπρεπε να συμβεί: η επιστροφή μένει σε εκκρεμότητα και το καταγράφουμε.
            log.error("Η Sessions Service δεν βρήκε τη χρέωση {} για το ραντεβού {}",
                    pending.chargeId(), appointmentId, e);
            return view(appointmentId);

        } catch (SessionsOutcomeUnknownException e) {
            // Δεν ξέρουμε αν έγινε η επιστροφή: μένει σε εκκρεμότητα.
            log.warn("Άγνωστο αποτέλεσμα επιστροφής για το ραντεβού {} (κλειδί {})",
                    appointmentId, pending.key(), e);
            return view(appointmentId);
        }
    }

    // Σημείωση του trainer σε δικό του ραντεβού (FR15). Ο χρήστης τη βλέπει στα ραντεβού του (FR9).
    // Κενό κείμενο σβήνει τη σημείωση. Πετάει NotFoundException (ραντεβού που δεν υπάρχει ή είναι άλλου trainer, R9).
    public AppointmentView updateNotes(String trainerEmail, long appointmentId, String notes) {
        return transactionTemplate.execute(status -> {
            User trainer = findUser(trainerEmail, Role.TRAINER);
            Appointment a = findOwnedForUpdate(trainer, appointmentId);
            a.setTrainerNotes(notes == null || notes.isBlank() ? null : notes.trim());
            return AppointmentView.from(a);
        });
    }

    // ---------- για το reconciliation (Χ5, Χ15) ----------
    // Τις καλεί μόνο το ReconciliationJob (όχι controller), γι' αυτό δεν ελέγχουν email/ρόλο.
    // Καμία δεν καλεί τη Sessions Service· τις κλήσεις τις κάνει το job, έξω από συναλλαγή.

    // Τα ραντεβού σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ που δεν άλλαξαν από το updatedBefore και μετά.
    // Το job περνά "τώρα - 30 s", ώστε να μην πιάνει ραντεβού που η αποδοχή τους τρέχει ακόμα (έως ~7 s).
    @Transactional(readOnly = true)
    public List<PendingChargeView> findPendingCharges(LocalDateTime updatedBefore) {
        return appointmentRepository
                .findByStatusAndUpdatedAtBefore(AppointmentStatus.CHARGE_IN_PROGRESS, updatedBefore)
                .stream()
                .filter(a -> a.getChargeIdempotencyKey() != null)
                .map(a -> new PendingChargeView(a.getId(), a.getUser().getId(),
                        a.getChargeIdempotencyKey(), a.getSlot().getStartTime()))
                .toList();
    }

    // ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ → ΕΠΙΒΕΒΑΙΩΜΕΝΟ + chargeId.
    // Επιστρέφει false αν το ραντεβού δεν ήταν πια σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ (π.χ. το έλυσε στο μεταξύ η accept).
    public boolean confirm(long appointmentId, String chargeId) {
        Boolean changed = transactionTemplate.execute(status -> {
            Appointment a = appointmentRepository.findByIdForUpdate(appointmentId)
                    .orElseThrow(() -> new NotFoundException("Το ραντεβού δεν βρέθηκε."));
            if (a.getStatus() != AppointmentStatus.CHARGE_IN_PROGRESS) {
                return false;
            }
            a.setStatus(AppointmentStatus.CONFIRMED);
            a.setChargeId(chargeId);
            return true;
        });
        return Boolean.TRUE.equals(changed);
    }

    // ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ → ΑΠΟΤΥΧΙΑ ΧΡΕΩΣΗΣ, και η ώρα ξαναγίνεται ελεύθερη αν είναι μελλοντική.
    // Το job την καλεί όταν η χρέωση απορρίφθηκε (409) ή όταν δεν βρέθηκε (404) και η ώρα πέρασε (Χ15).
    // Επιστρέφει false αν το ραντεβού δεν ήταν πια σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ.
    public boolean markFailed(long appointmentId) {
        Boolean changed = transactionTemplate.execute(status -> {
            Appointment a = appointmentRepository.findByIdForUpdate(appointmentId)
                    .orElseThrow(() -> new NotFoundException("Το ραντεβού δεν βρέθηκε."));
            if (a.getStatus() != AppointmentStatus.CHARGE_IN_PROGRESS) {
                return false;
            }
            a.setStatus(AppointmentStatus.CHARGE_FAILED);
            releaseSlotIfFuture(a);
            return true;
        });
        return Boolean.TRUE.equals(changed);
    }

    // ---------- βοηθητικές μέθοδοι ----------

    // Βρίσκει τον συνδεδεμένο χρήστη/trainer από το email και ελέγχει τον ρόλο.
    private User findUser(String email, Role role) {
        return userRepository.findByEmail(email)
                .filter(u -> u.getRole() == role)
                .orElseThrow(() -> new NotFoundException("Ο λογαριασμός δεν βρέθηκε."));
    }

    // R9: φέρνει (και κλειδώνει) το ραντεβού μόνο αν ανήκει στον trainer, αλλιώς "δεν βρέθηκε".
    private Appointment findOwnedForUpdate(User trainer, long appointmentId) {
        return appointmentRepository.findByIdForUpdate(appointmentId)
                .filter(a -> a.getSlot().getTrainer().getId().equals(trainer.getId()))
                .orElseThrow(() -> new NotFoundException("Το ραντεβού δεν βρέθηκε."));
    }

    // Νέα συναλλαγή: ξαναφέρνει το ραντεβού (κλειδωμένο), κάνει την αλλαγή και επιστρέφει το view.
    private AppointmentView update(long appointmentId, Consumer<Appointment> change) {
        return transactionTemplate.execute(status -> {
            Appointment a = appointmentRepository.findByIdForUpdate(appointmentId)
                    .orElseThrow(() -> new NotFoundException("Το ραντεβού δεν βρέθηκε."));
            change.accept(a);
            return AppointmentView.from(a);
        });
    }

    // Επιστρέφει το ραντεβού όπως είναι, χωρίς αλλαγή.
    private AppointmentView view(long appointmentId) {
        return update(appointmentId, a -> { });
    }

    // Η ώρα ξαναγίνεται ελεύθερη μόνο αν είναι στο μέλλον.
    private void releaseSlotIfFuture(Appointment a) {
        Slot slot = a.getSlot();
        if (slot.getStartTime().isAfter(LocalDateTime.now())) {
            slot.setStatus(SlotStatus.AVAILABLE);
        }
    }

    private BusinessRuleException invalidState() {
        return new BusinessRuleException(BusinessError.INVALID_STATE,
                "Η ενέργεια δεν επιτρέπεται στην τωρινή κατάσταση του ραντεβού.");
    }
}