package gr.hua.fittrack.exception;

// Παραβίαση επιχειρησιακού κανόνα (R1–R8). Έχει κωδικό και μήνυμα για τον χρήστη.
public class BusinessRuleException extends RuntimeException {

    private final BusinessError code;

    public BusinessRuleException(BusinessError code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessError getCode() {
        return code;
    }
}