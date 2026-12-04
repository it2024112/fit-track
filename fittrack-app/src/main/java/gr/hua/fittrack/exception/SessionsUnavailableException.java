package gr.hua.fittrack.exception;

// Η Sessions Service δεν απάντησε σε GET (timeout, 5xx ή άκυρη απάντηση) ακόμα και μετά τα retry.
public class SessionsUnavailableException extends RuntimeException {

    public SessionsUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}