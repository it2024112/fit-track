package gr.hua.fittrack.exception;

// Το αρχείο που ανέβηκε δεν είναι δεκτό (όχι PDF, άδειο ή πάνω από 5 MB). Αντιστοιχεί σε HTTP 400.
public class InvalidFileException extends RuntimeException {

    public InvalidFileException(String message) {
        super(message);
    }
}