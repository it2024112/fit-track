package gr.hua.sessions.service;

import gr.hua.sessions.domain.Refund;
import gr.hua.sessions.api.ApiException;
import gr.hua.sessions.domain.Charge;
import org.springframework.http.HttpStatus;
import java.util.Optional;
import java.util.UUID;
import gr.hua.sessions.domain.Member;
import gr.hua.sessions.repository.ChargeRepository;
import gr.hua.sessions.repository.MemberRepository;
import gr.hua.sessions.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Η λογική της Sessions Service (κανόνες M1–M5)
@Service
public class SessionsService {

    // M5: κάθε μέλος ξεκινά με 20 συνεδρίες
    public static final int INITIAL_SESSIONS = 20;

    private final MemberRepository members;
    private final ChargeRepository charges;
    private final RefundRepository refunds;

    public SessionsService(MemberRepository members, ChargeRepository charges, RefundRepository refunds) {
        this.members = members;
        this.charges = charges;
        this.refunds = refunds;
    }

    // Υπόλοιπο συνεδριών. Αν δεν έχουμε ξαναδεί το μέλος, έχει 20 (M5)·
    // δεν γράφουμε τίποτα στη βάση, γιατί το GET πρέπει να είναι μόνο ανάγνωση.
    @Transactional(readOnly = true)
    public int getBalance(long memberId) {
        return members.findById(memberId)
                .map(Member::getAvailableSessions)
                .orElse(INITIAL_SESSIONS);
    }
    // POST /charges: χρέωση μίας συνεδρίας (M1, M2, M5), όλα σε μία συναλλαγή
    @Transactional
    public ChargeResult charge(String idempotencyKey, long memberId, long appointmentId) {
        // M2: ίδιο κλειδί → επιστρέφουμε την αρχική χρέωση, χωρίς νέα αφαίρεση
        Optional<Charge> existing = charges.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return new ChargeResult(existing.get(), false);
        }

        // M5: πρώτη φορά που βλέπουμε το μέλος → καταχωρείται με 20
        members.insertIfMissing(memberId, INITIAL_SESSIONS);

        // M1: αφαίρεση 1 συνεδρίας μόνο αν υπάρχει υπόλοιπο
        if (members.decrementIfAvailable(memberId) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_SESSIONS",
                    "Member " + memberId + " has no available sessions");
        }

        int remaining = members.findById(memberId).orElseThrow().getAvailableSessions();
        Charge charge = new Charge(newId("ch_"), idempotencyKey, memberId, appointmentId, remaining);
        // saveAndFlush: γράφει αμέσως, ώστε αν το κλειδί υπάρχει ήδη (ταυτόχρονο αίτημα)
        // να αποτύχει εδώ και να γίνει rollback όλη η συναλλαγή, μαζί με την αφαίρεση
        charges.saveAndFlush(charge);
        return new ChargeResult(charge, true);
    }

    // GET /charges?idempotencyKey=...: υπάρχει χρέωση με αυτό το κλειδί;
    @Transactional(readOnly = true)
    public Optional<Charge> findCharge(String idempotencyKey) {
        return charges.findByIdempotencyKey(idempotencyKey);
    }
    // POST /refunds: επιστροφή μίας συνεδρίας (M2, M3), σε μία συναλλαγή
    @Transactional
    public RefundResult refund(String idempotencyKey, String chargeId) {
        // M2: ίδιο κλειδί → επιστρέφουμε την αρχική επιστροφή
        Optional<Refund> existing = refunds.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return new RefundResult(existing.get(), false);
        }

        // M3: η χρέωση πρέπει να υπάρχει
        Charge charge = charges.findById(chargeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CHARGE_NOT_FOUND",
                        "Charge " + chargeId + " does not exist"));

        // M3: και να μην έχει ήδη επιστραφεί
        if (refunds.existsByChargeId(chargeId)) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_REFUNDED",
                    "Charge " + chargeId + " has already been refunded");
        }

        members.increment(charge.getMemberId());
        int remaining = members.findById(charge.getMemberId()).orElseThrow().getAvailableSessions();

        Refund refund = new Refund(newId("rf_"), chargeId, idempotencyKey, remaining);
        // Αν ταυτόχρονα πρόλαβε άλλη επιστροφή της ίδιας χρέωσης, αποτυγχάνει εδώ
        // (UNIQUE charge_id) και γίνεται rollback, μαζί με την πρόσθεση
        refunds.saveAndFlush(refund);
        return new RefundResult(refund, true);
    }

    @Transactional(readOnly = true)
    public Optional<Refund> findRefund(String idempotencyKey) {
        return refunds.findByIdempotencyKey(idempotencyKey);
    }
    // Νέο id τύπου ch_8f2a91c03b7e
    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}