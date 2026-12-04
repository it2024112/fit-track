package gr.hua.fittrack.exception;

// Στάλθηκε POST (χρέωση ή επιστροφή) αλλά δεν ξέρουμε αν έγινε
// (timeout, 5xx ή άκυρη απάντηση μετά τα retry). Μπορεί να έχει ήδη γίνει!
// Γι' αυτό δεν το θεωρούμε ούτε επιτυχία ούτε αποτυχία: το ραντεβού μένει σε εκκρεμότητα.
public class SessionsOutcomeUnknownException extends RuntimeException {

    public SessionsOutcomeUnknownException(String message, Throwable cause) {
        super(message, cause);
    }
}