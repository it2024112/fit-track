package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.dto.BookingRequest;
import gr.hua.fittrack.service.AppointmentService;
import gr.hua.fittrack.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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

    // Κράτηση. Ο χρήστης βγαίνει από το JWT, όχι από το σώμα (R9)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView book(@Valid @RequestBody BookingRequest request,
                                Authentication auth) {
        return bookingService.book(auth.getName(), request.slotId());
    }

    // Τα ραντεβού του συνδεδεμένου χρήστη
    @GetMapping
    public List<AppointmentView> myAppointments(Authentication auth) {
        return appointmentService.listForUser(auth.getName());
    }
}
