package gr.hua.sessions.api;

import gr.hua.sessions.service.SessionsService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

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
}