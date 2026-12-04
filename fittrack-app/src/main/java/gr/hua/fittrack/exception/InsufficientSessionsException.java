package gr.hua.fittrack.exception;

// Η Sessions Service απάντησε 409 INSUFFICIENT_SESSIONS στη χρέωση.
// Είναι απόρριψη, όχι βλάβη: δεν ξαναδοκιμάζουμε.
public class InsufficientSessionsException extends RuntimeException {

    public InsufficientSessionsException(String message) {
        super(message);
    }
}