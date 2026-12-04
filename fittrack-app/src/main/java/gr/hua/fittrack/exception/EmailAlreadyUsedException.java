package gr.hua.fittrack.exception;

/** Το email υπάρχει ήδη σε άλλον λογαριασμό (R10). */
public class EmailAlreadyUsedException extends RuntimeException {
    public EmailAlreadyUsedException(String email) {
        super("Το email χρησιμοποιείται ήδη: " + email);
    }
}