package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.ProgressRequest;
import gr.hua.fittrack.dto.ProgressView;
import gr.hua.fittrack.service.ProgressService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/progress")
public class ProgressApiController {

    private final ProgressService progressService;

    public ProgressApiController(ProgressService progressService) {
        this.progressService = progressService;
    }

    // Οι μετρήσεις του συνδεδεμένου χρήστη (FR8)
    @GetMapping
    public List<ProgressView> mine(Authentication auth) {
        return progressService.listForUser(auth.getName());
    }

    // Νέα μέτρηση. Ο χρήστης βγαίνει από το JWT (R9)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void add(@Valid @RequestBody ProgressRequest request, Authentication auth) {
        progressService.addEntry(auth.getName(), request.entryDate(), request.weightKg(), request.note());
    }

    // Πρόοδος ενός χρήστη, μόνο για trainer που έχει ραντεβού μαζί του (FR17, R9, αλλιώς 404)
    @GetMapping("/users/{userId}")
    public List<ProgressView> ofUser(@PathVariable long userId, Authentication auth) {
        return progressService.listForTrainer(auth.getName(), userId);
    }
}