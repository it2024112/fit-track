package gr.hua.fittrack.adapter;

import gr.hua.fittrack.config.SessionsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.function.Supplier;

// Ξαναδοκιμάζει μια κλήση προς τη Sessions Service, ΜΟΝΟ όταν είναι ασφαλές και με όριο.
//
// Retry γίνεται μόνο σε:
//  - ResourceAccessException: timeout ή δεν μπορέσαμε να συνδεθούμε
//  - HttpServerErrorException: η υπηρεσία απάντησε 5xx
// ΟΧΙ σε 4xx (400/401/404/409): η απάντηση είναι οριστική, η επανάληψη δεν θα αλλάξει κάτι.
// ΟΧΙ σε χαλασμένη απάντηση (μη έγκυρο JSON): δεν ξέρουμε τι έγινε, το χειρίζεται ο adapter.
//
// Για τα POST, ασφαλές σημαίνει: ο adapter ξαναστέλνει ΤΟ ΙΔΙΟ Idempotency-Key,
// οπότε η Sessions Service δεν θα χρεώσει δεύτερη φορά.
@Component
public class BoundedRetry {

    private static final Logger log = LoggerFactory.getLogger(BoundedRetry.class);

    private final int maxAttempts;
    private final Duration initialBackoff;

    public BoundedRetry(SessionsProperties props) {
        this.maxAttempts = props.maxAttempts();
        this.initialBackoff = props.initialBackoff();
    }

    public <T> T call(String description, Supplier<T> action) {
        Duration wait = initialBackoff;
        for (int attempt = 1; ; attempt++) {
            try {
                return action.get();
            } catch (ResourceAccessException | HttpServerErrorException e) {
                if (attempt >= maxAttempts) {
                    log.warn("{}: απέτυχε και η προσπάθεια {}/{} ({}), σταματάμε",
                            description, attempt, maxAttempts, e.getClass().getSimpleName());
                    throw e;
                }
                log.warn("{}: η προσπάθεια {}/{} απέτυχε ({}), νέα προσπάθεια σε {} ms",
                        description, attempt, maxAttempts, e.getClass().getSimpleName(), wait.toMillis());
                sleep(wait);
                wait = wait.multipliedBy(2);   // 300 ms → 600 ms
            }
        }
    }

    private static void sleep(Duration d) {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry", e);
        }
    }
}