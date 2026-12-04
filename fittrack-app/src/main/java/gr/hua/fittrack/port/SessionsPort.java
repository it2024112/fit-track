package gr.hua.fittrack.port;

import java.util.Optional;

// Ό,τι χρειάζεται το FitTrack από την εξωτερική Sessions Service.
// Οι services μας ξέρουν μόνο αυτό το interface. Την υλοποίηση (HTTP, token,
// timeout, retry) την κάνει ο SessionsHttpAdapter στο πακέτο adapter.
//
// Σφάλματα που μπορεί να πετάξει η υλοποίηση (πακέτο exception):
//  - InsufficientSessionsException: ο χρήστης δεν έχει συνεδρίες (409, χωρίς retry)
//  - SessionsUnavailableException: η υπηρεσία δεν απάντησε σε GET (timeout / 5xx / άκυρη απάντηση)
//  - SessionsOutcomeUnknownException: δεν ξέρουμε αν έγινε ένα POST (χρέωση ή επιστροφή)
//  - AlreadyRefundedException, ChargeNotFoundException: απαντήσεις του POST /refunds
public interface SessionsPort {

    // GET /members/{id}/balance: πόσες συνεδρίες έχει ο χρήστης (R5)
    int getBalance(long memberId);

    // POST /charges: χρεώνει μία συνεδρία. Το ίδιο κλειδί σε επανάληψη δεν χρεώνει ξανά.
    ChargeResult charge(long memberId, long appointmentId, String idempotencyKey);

    // POST /refunds: επιστρέφει τη συνεδρία μιας χρέωσης (R8)
    RefundResult refund(String chargeId, String idempotencyKey);

    // GET /charges?idempotencyKey=...: έγινε τελικά η χρέωση; (κενό = 404, δεν έγινε)
    Optional<ChargeResult> findCharge(String idempotencyKey);
}