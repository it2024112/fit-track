package gr.hua.fittrack.exception;

// Το MinIO δεν απάντησε (δεν μπορέσαμε να γράψουμε ή να διαβάσουμε το αρχείο). Αντιστοιχεί σε HTTP 503.
public class FileStorageException extends RuntimeException {

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}