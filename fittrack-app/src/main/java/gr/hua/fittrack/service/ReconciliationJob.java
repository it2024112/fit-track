package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.PendingChargeView;
import gr.hua.fittrack.exception.InsufficientSessionsException;
import gr.hua.fittrack.exception.SessionsOutcomeUnknownException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.port.ChargeResult;
import gr.hua.fittrack.port.SessionsPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// Reconciliation (D6): κάθε τόσο βρίσκει τα ραντεβού που έμειναν σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ
// (δεν ξέραμε αν έγινε η χρέωση) και τα φέρνει σε τελική κατάσταση,
// ρωτώντας τη Sessions Service με το ΙΔΙΟ κλειδί. Έτσι δεν γίνεται ποτέ διπλή χρέωση.
@Component
public class ReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationJob.class);

    private final AppointmentService appointmentService;
    private final SessionsPort sessionsPort;
    private final Duration minAge;

    public ReconciliationJob(AppointmentService appointmentService,
                             SessionsPort sessionsPort,
                             @Value("${fittrack.reconciliation.min-age}") Duration minAge) {
        this.appointmentService = appointmentService;
        this.sessionsPort = sessionsPort;
        this.minAge = minAge;
    }

    // Τρέχει μόνο του κάθε "interval" (application.yml). Το fixedDelay σημαίνει ότι ο επόμενος
    // κύκλος ξεκινά αφού τελειώσει ο προηγούμενος, οπότε δύο κύκλοι δεν τρέχουν ποτέ μαζί.
    @Scheduled(initialDelayString = "${fittrack.reconciliation.interval}",
            fixedDelayString = "${fittrack.reconciliation.interval}")
    public void run() {
        // Μόνο ραντεβού "παλιότερα" από min-age, ώστε να μην πιάνουμε αποδοχή που τρέχει ακόμα.
        List<PendingChargeView> pending =
                appointmentService.findPendingCharges(LocalDateTime.now().minus(minAge));
        if (pending.isEmpty()) {
            return;
        }
        log.info("Reconciliation: βρέθηκαν {} ραντεβού σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ", pending.size());

        for (PendingChargeView p : pending) {
            try {
                reconcile(p);
            } catch (RuntimeException e) {
                // Ένα λάθος σε ένα ραντεβού δεν σταματά τα υπόλοιπα.
                log.error("Reconciliation: απρόσμενο σφάλμα στο ραντεβού {}", p.appointmentId(), e);
            }
        }
    }

    // Ένα ραντεβού: ακριβώς οι κλάδοι του D6.
    void reconcile(PendingChargeView p) {
        long id = p.appointmentId();

        // 1. Ρωτάμε αν έγινε η χρέωση με αυτό το κλειδί.
        Optional<ChargeResult> found;
        try {
            found = sessionsPort.findCharge(p.idempotencyKey());
        } catch (SessionsUnavailableException e) {
            log.warn("Reconciliation: ραντεβού {}: η Sessions Service δεν απαντά, ξανά στον επόμενο κύκλο", id);
            return;
        }

        // [200] Η χρέωση είχε γίνει → ΕΠΙΒΕΒΑΙΩΜΕΝΟ.
        if (found.isPresent()) {
            boolean changed = appointmentService.confirm(id, found.get().chargeId());
            log.info("Reconciliation: ραντεβού {}: η χρέωση βρέθηκε → ΕΠΙΒΕΒΑΙΩΜΕΝΟ{}", id, already(changed));
            return;
        }

        // [404] Η χρέωση δεν έγινε. Αν η ώρα του ραντεβού πέρασε, δεν χρεώνουμε (ίδια λογική με το R6).
        if (!p.startTime().isAfter(LocalDateTime.now())) {
            boolean changed = appointmentService.markFailed(id);
            log.info("Reconciliation: ραντεβού {}: δεν χρεώθηκε και η ώρα του πέρασε → ΑΠΟΤΥΧΙΑ ΧΡΕΩΣΗΣ{}", id, already(changed));
            return;
        }

        // [404] και μελλοντικό → νέα χρέωση με το ΙΔΙΟ κλειδί (ασφαλές λόγω idempotency).
        try {
            ChargeResult result = sessionsPort.charge(p.userId(), id, p.idempotencyKey());
            boolean changed = appointmentService.confirm(id, result.chargeId());
            log.info("Reconciliation: ραντεβού {}: νέα χρέωση πέτυχε → ΕΠΙΒΕΒΑΙΩΜΕΝΟ{}", id, already(changed));
        } catch (InsufficientSessionsException e) {
            boolean changed = appointmentService.markFailed(id);
            log.info("Reconciliation: ραντεβού {}: ο χρήστης δεν έχει συνεδρίες → ΑΠΟΤΥΧΙΑ ΧΡΕΩΣΗΣ{}", id, already(changed));
        } catch (SessionsOutcomeUnknownException e) {
            log.warn("Reconciliation: ραντεβού {}: πάλι άγνωστο αποτέλεσμα, ξανά στον επόμενο κύκλο", id);
        }
    }

    // Αν confirm/markFailed επέστρεψε false, το ραντεβού το είχε λύσει ήδη κάποιος άλλος.
    private static String already(boolean changed) {
        return changed ? "" : " (το είχε ήδη λύσει κάποιος άλλος, καμία αλλαγή)";
    }
}