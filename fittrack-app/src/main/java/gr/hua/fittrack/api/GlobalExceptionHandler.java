package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.ApiError;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.FileStorageException;
import gr.hua.fittrack.exception.InvalidFileException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.stream.Collectors;

/**
 * Μετατρέπει τα σφάλματα των REST controllers (πακέτο api) σε σωστό HTTP status
 * και JSON {error, message, timestamp}. Οι σελίδες Thymeleaf δεν περνούν από εδώ.
 */
@RestControllerAdvice(basePackages = "gr.hua.fittrack.api")
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 400: τα πεδία του JSON δεν περνούν το validation (@NotBlank, @Email ...)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getField)
                .distinct()
                .map(field -> field + ": " + e.getBindingResult().getFieldError(field).getDefaultMessage())
                .collect(Collectors.joining("; "));
        return status(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    // 400: χαλασμένο JSON, λάθος τύπος ή παράμετρος που λείπει
    @ExceptionHandler({HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ApiError> badRequest(Exception e) {
        return status(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Το αίτημα δεν είναι σωστό");
    }

    // 400: πλάνο που δεν είναι PDF, είναι άδειο ή ξεπερνά τα 5 MB
    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ApiError> invalidFile(InvalidFileException e) {
        return status(HttpStatus.BAD_REQUEST, "INVALID_FILE", e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> tooLarge(MaxUploadSizeExceededException e) {
        return status(HttpStatus.BAD_REQUEST, "INVALID_FILE", "Το αρχείο ξεπερνά τα 5 MB");
    }

    // 401: λάθος email ή κωδικός στο POST /api/auth/token
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> badCredentials(AuthenticationException e) {
        return status(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Λάθος email ή κωδικός");
    }

    // 404: δεν υπάρχει ή δεν ανήκει στον χρήστη (R9)
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException e) {
        return status(HttpStatus.NOT_FOUND, "NOT_FOUND", e.getMessage());
    }

    // 409: παραβίαση επιχειρησιακού κανόνα (R1-R8)
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiError> businessRule(BusinessRuleException e) {
        return status(HttpStatus.CONFLICT, String.valueOf(e.getCode()), e.getMessage());
    }

    // 503: η Sessions Service ή το MinIO δεν απαντούν
    @ExceptionHandler(SessionsUnavailableException.class)
    public ResponseEntity<ApiError> sessionsDown(SessionsUnavailableException e) {
        return status(HttpStatus.SERVICE_UNAVAILABLE, "SESSIONS_UNAVAILABLE", e.getMessage());
    }

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ApiError> storageDown(FileStorageException e) {
        return status(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE", e.getMessage());
    }

    // 500: οτιδήποτε απρόσμενο. Στον client δεν δείχνουμε λεπτομέρειες, μόνο στο log.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception e) {
        log.error("Απρόσμενο σφάλμα στο API", e);
        return status(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Κάτι πήγε στραβά");
    }

    private ResponseEntity<ApiError> status(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(ApiError.of(error, message));
    }
}