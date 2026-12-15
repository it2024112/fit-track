package gr.hua.fittrack.web;

import gr.hua.fittrack.dto.ApiError;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

// Αρχείο πάνω από 5 MB.
// Από τις σελίδες το μέγεθος ελέγχεται ήδη στον έλεγχο CSRF και εμφανίζεται η σελίδα error/413.html.
// Στο REST API (/api/**, χωρίς CSRF) το σφάλμα φτάνει στο Spring πριν βρεθεί controller,
// γι' αυτό δεν το πιάνει ο GlobalExceptionHandler και το απαντάμε εδώ με JSON, όπως τα άλλα σφάλματα.
@ControllerAdvice
public class MaxUploadSizeHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> tooLarge() {
        return ResponseEntity.badRequest()
                .body(ApiError.of("INVALID_FILE", "Το αρχείο ξεπερνά τα 5 MB"));
    }
}