package gr.hua.sessions.api;

import gr.hua.sessions.service.SessionsService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import gr.hua.sessions.service.ChargeResult;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import gr.hua.sessions.service.RefundResult;

// Τα endpoints της υπηρεσίας. Όλα κάτω από /api/v1 (εκεί ζητά token το TokenFilter)
@RestController
@RequestMapping("/api/v1")
public class SessionsController {

    private final SessionsService service;

    public SessionsController(SessionsService service) {
        this.service = service;
    }

    // GET /api/v1/members/{memberId}/balance
    @GetMapping("/members/{memberId}/balance")
    public BalanceResponse balance(@PathVariable long memberId) {
        if (memberId <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MEMBER_ID",
                    "memberId must be a positive number");
        }
        return new BalanceResponse(memberId, service.getBalance(memberId));
    }
    // POST /api/v1/charges (header Idempotency-Key υποχρεωτικό)
    @PostMapping("/charges")
    public ResponseEntity<ChargeResponse> charge(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                 @Valid @RequestBody ChargeRequest request) {
        if (idempotencyKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Idempotency-Key is required");
        }

        ChargeResult result;
        try {
            result = service.charge(idempotencyKey, request.memberId(), request.appointmentId());
        } catch (DataIntegrityViolationException e) {
            // Ταυτόχρονο αίτημα με το ίδιο κλειδί πρόλαβε πρώτο: επιστρέφουμε εκείνη τη χρέωση (M2)
            result = service.findCharge(idempotencyKey)
                    .map(c -> new ChargeResult(c, false))
                    .orElseThrow(() -> e);
        }

        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ChargeResponse.from(result.charge()));
    }

    // GET /api/v1/charges?idempotencyKey=...
    @GetMapping("/charges")
    public ChargeResponse findCharge(@RequestParam String idempotencyKey) {
        return service.findCharge(idempotencyKey)
                .map(ChargeResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CHARGE_NOT_FOUND",
                        "No charge with this idempotency key"));
    }
    // POST /api/v1/refunds (header Idempotency-Key υποχρεωτικό)
    @PostMapping("/refunds")
    public ResponseEntity<RefundResponse> refund(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                 @Valid @RequestBody RefundRequest request) {
        if (idempotencyKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Idempotency-Key is required");
        }

        RefundResult result;
        try {
            result = service.refund(idempotencyKey, request.chargeId());
        } catch (DataIntegrityViolationException e) {
            // Είτε ίδιο κλειδί που πρόλαβε πρώτο (→ εκείνη η επιστροφή),
            // είτε άλλη επιστροφή της ίδιας χρέωσης (→ 409)
            result = service.findRefund(idempotencyKey)
                    .map(r -> new RefundResult(r, false))
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "ALREADY_REFUNDED",
                            "Charge " + request.chargeId() + " has already been refunded"));
        }

        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(RefundResponse.from(result.refund()));
    }
}