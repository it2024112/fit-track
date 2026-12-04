package gr.hua.fittrack.exception;

// Η Sessions Service απάντησε 409 ALREADY_REFUNDED: η συνεδρία έχει ήδη επιστραφεί.
public class AlreadyRefundedException extends RuntimeException {

    public AlreadyRefundedException(String message) {
        super(message);
    }
}