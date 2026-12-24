package gr.hua.fittrack.adapter;

import gr.hua.fittrack.exception.AlreadyRefundedException;
import gr.hua.fittrack.exception.ChargeNotFoundException;
import gr.hua.fittrack.exception.InsufficientSessionsException;
import gr.hua.fittrack.exception.SessionsOutcomeUnknownException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.port.ChargeResult;
import gr.hua.fittrack.port.RefundResult;
import gr.hua.fittrack.port.SessionsPort;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

// Η υλοποίηση του SessionsPort: καλεί τη Sessions Service μέσω HTTP.
// Οι services του FitTrack δεν ξέρουν τίποτα από HTTP· βλέπουν μόνο το SessionsPort
// και τα exceptions του πακέτου exception.
//
// - token και timeouts: στον RestClient (SessionsClientConfig)
// - retry μόνο σε timeout / 5xx, με όριο: BoundedRetry
// - στα POST ξαναστέλνουμε ΤΟ ΙΔΙΟ Idempotency-Key, άρα το retry δεν χρεώνει δεύτερη φορά
@Component
public class SessionsHttpAdapter implements SessionsPort {

    private final RestClient client;
    private final BoundedRetry retry;
    private final BalanceCache balanceCache;

    public SessionsHttpAdapter(RestClient sessionsRestClient, BoundedRetry retry, BalanceCache balanceCache) {
        this.client = sessionsRestClient;
        this.retry = retry;
        this.balanceCache = balanceCache;
    }

    // GET /members/{id}/balance, μέσα από το cache (Α3)
    @Override
    public int getBalance(long memberId) {
        return balanceCache.get(memberId, () -> fetchBalance(memberId));
    }

    // Η πραγματική HTTP κλήση· γίνεται μόνο σε cache miss
    private int fetchBalance(long memberId) {
        try {
            BalanceBody body = retry.call("GET balance (μέλος " + memberId + ")", () ->
                    client.get()
                            .uri("/members/{id}/balance", memberId)
                            .retrieve()
                            .body(BalanceBody.class));
            return notNull(body).availableSessions();
        } catch (HttpClientErrorException e) {
            throw new IllegalStateException("Η Sessions Service απέρριψε το GET balance: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            // timeout / 5xx μετά τα retry, ή χαλασμένη απάντηση
            throw new SessionsUnavailableException("Η Sessions Service δεν απάντησε στον έλεγχο υπολοίπου", e);
        }
    }

    // POST /charges
    @Override
    public ChargeResult charge(long memberId, long appointmentId, String idempotencyKey) {
        try {
            ChargeBody body = retry.call("POST /charges (key " + idempotencyKey + ")", () ->
                    client.post()
                            .uri("/charges")
                            .header("Idempotency-Key", idempotencyKey)   // ΙΔΙΟ κλειδί σε κάθε προσπάθεια
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(new ChargeRequestBody(memberId, appointmentId))
                            .retrieve()
                            .body(ChargeBody.class));
            return notNull(body).toResult();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 409 && e.getResponseBodyAsString().contains("INSUFFICIENT_SESSIONS")) {
                // Οριστική απόρριψη, όχι βλάβη: ΔΕΝ ξαναδοκιμάζουμε
                throw new InsufficientSessionsException("Ο χρήστης δεν έχει διαθέσιμες συνεδρίες");
            }
            throw new IllegalStateException("Η Sessions Service απέρριψε τη χρέωση: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            // timeout / 5xx μετά τα retry, ή χαλασμένη απάντηση: η χρέωση ΜΠΟΡΕΙ να έγινε
            throw new SessionsOutcomeUnknownException(
                    "Άγνωστο αποτέλεσμα χρέωσης (key " + idempotencyKey + ")", e);
        } finally {
            // Μετά από κάθε προσπάθεια χρέωσης το υπόλοιπο μπορεί να άλλαξε: δεν κρατάμε το παλιό
            balanceCache.evict(memberId);
        }
    }

    // POST /refunds
    @Override
    public RefundResult refund(String chargeId, String idempotencyKey) {
        try {
            RefundBody body = retry.call("POST /refunds (key " + idempotencyKey + ")", () ->
                    client.post()
                            .uri("/refunds")
                            .header("Idempotency-Key", idempotencyKey)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(new RefundRequestBody(chargeId))
                            .retrieve()
                            .body(RefundBody.class));
            return notNull(body).toResult();
        } catch (HttpClientErrorException e) {
            int status = e.getStatusCode().value();
            if (status == 404) {
                throw new ChargeNotFoundException("Η χρέωση " + chargeId + " δεν υπάρχει στη Sessions Service");
            }
            if (status == 409) {
                throw new AlreadyRefundedException("Η χρέωση " + chargeId + " έχει ήδη επιστραφεί");
            }
            throw new IllegalStateException("Η Sessions Service απέρριψε την επιστροφή: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            throw new SessionsOutcomeUnknownException(
                    "Άγνωστο αποτέλεσμα επιστροφής (key " + idempotencyKey + ")", e);
        }
    }

    // GET /charges?idempotencyKey=...  (για το reconciliation)
    @Override
    public Optional<ChargeResult> findCharge(String idempotencyKey) {
        try {
            ChargeBody body = retry.call("GET /charges (key " + idempotencyKey + ")", () ->
                    client.get()
                            .uri("/charges?idempotencyKey={key}", idempotencyKey)
                            .retrieve()
                            .body(ChargeBody.class));
            return Optional.of(notNull(body).toResult());
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();   // 404: δεν έγινε χρέωση με αυτό το κλειδί
        } catch (HttpClientErrorException e) {
            throw new IllegalStateException("Η Sessions Service απέρριψε το GET /charges: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            throw new SessionsUnavailableException("Η Sessions Service δεν απάντησε στην αναζήτηση χρέωσης", e);
        }
    }

    // Κενή απάντηση = χαλασμένη απάντηση
    private static <T> T notNull(T body) {
        if (body == null) {
            throw new RestClientException("Κενή απάντηση από τη Sessions Service");
        }
        return body;
    }

    // --- Τα JSON που στέλνουμε και λαμβάνουμε (όπως στο contract) ---

    public record ChargeRequestBody(long memberId, long appointmentId) { }

    public record RefundRequestBody(String chargeId) { }

    public record BalanceBody(long memberId, int availableSessions) { }

    public record ChargeBody(String chargeId, long memberId, long appointmentId,
                             String status, int remainingSessions) {
        ChargeResult toResult() {
            return new ChargeResult(chargeId, memberId, appointmentId, remainingSessions);
        }
    }

    public record RefundBody(String refundId, String chargeId, String status, int remainingSessions) {
        RefundResult toResult() {
            return new RefundResult(refundId, chargeId, remainingSessions);
        }
    }
}