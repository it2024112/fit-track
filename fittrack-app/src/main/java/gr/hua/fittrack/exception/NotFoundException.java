package gr.hua.fittrack.exception;

// Κάτι δεν βρέθηκε ή δεν ανήκει στον χρήστη (R9).
// Για τα ξένα δεδομένα λέμε επίτηδες "δεν βρέθηκε", ώστε να μη μαθαίνει κανείς ότι υπάρχουν.
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}