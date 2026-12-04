package gr.hua.fittrack.exception;

// Η Sessions Service απάντησε 404 CHARGE_NOT_FOUND στην επιστροφή (δεν θα έπρεπε να συμβεί).
public class ChargeNotFoundException extends RuntimeException {

    public ChargeNotFoundException(String message) {
        super(message);
    }
}