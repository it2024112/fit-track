package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.dto.BookingRequest;
import gr.hua.fittrack.service.AppointmentService;
import gr.hua.fittrack.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import gr.hua.fittrack.dto.NotesRequest;

import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentApiController {

    private final BookingService bookingService;
    private final AppointmentService appointmentService;

    public AppointmentApiController(BookingService bookingService,
                                    AppointmentService appointmentService) {
        this.bookingService = bookingService;
        this.appointmentService = appointmentService;
    }

    // ---------- Χρήστης ----------

    // Κράτηση. Ο χρήστης βγαίνει από το JWT, όχι από το σώμα (R9)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView book(@Valid @RequestBody BookingRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                Authentication auth) {
        return bookingService.book(auth.getName(), request.slotId(), idempotencyKey);
    }

    // Τα ραντεβού του συνδεδεμένου χρήστη
    @GetMapping
    public List<AppointmentView> myAppointments(Authentication auth) {
        return appointmentService.listForUser(auth.getName());
    }

    // ---------- Trainer ----------

    // Τα ραντεβού του συνδεδεμένου trainer
    @GetMapping("/trainer")
    public List<AppointmentView> trainerAppointments(Authentication auth) {
        return appointmentService.listForTrainer(auth.getName());
    }

    // Αποδοχή. Αν η Sessions Service αργεί, γυρνάει CHARGE_IN_PROGRESS
    @PostMapping("/{id}/accept")
    public AppointmentView accept(@PathVariable long id, Authentication auth) {
        return appointmentService.accept(auth.getName(), id);
    }

    // Απόρριψη ραντεβού σε αναμονή
    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable long id, Authentication auth) {
        appointmentService.reject(auth.getName(), id);
    }

    // Ακύρωση επιβεβαιωμένου ραντεβού (επιστροφή συνεδρίας, R8)
    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable long id, Authentication auth) {
        appointmentService.cancel(auth.getName(), id);
    }
    // Σημείωση του trainer σε ραντεβού (FR15). Κενό κείμενο σβήνει τη σημείωση
    @PutMapping("/{id}/notes")
    public AppointmentView updateNotes(@PathVariable long id, @Valid @RequestBody NotesRequest request,
                                       Authentication auth) {
        return appointmentService.updateNotes(auth.getName(), id, request.notes());
    }
}