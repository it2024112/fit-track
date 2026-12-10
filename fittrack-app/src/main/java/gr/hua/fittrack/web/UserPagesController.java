package gr.hua.fittrack.web;

import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.service.AppointmentService;
import gr.hua.fittrack.service.BookingService;
import gr.hua.fittrack.service.SlotService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Σελίδες του Χρήστη (ρόλος USER): ελεύθερες ώρες, κράτηση, τα ραντεβού μου. */
@Controller
@RequestMapping("/user")
public class UserPagesController {

    private final SlotService slotService;
    private final BookingService bookingService;
    private final AppointmentService appointmentService;

    public UserPagesController(SlotService slotService,
                               BookingService bookingService,
                               AppointmentService appointmentService) {
        this.slotService = slotService;
        this.bookingService = bookingService;
        this.appointmentService = appointmentService;
    }

    /** Ελεύθερες μελλοντικές ώρες ενός trainer (FR5). */
    @GetMapping("/trainers/{trainerId}/slots")
    public String slots(@PathVariable long trainerId, Model model) {
        model.addAttribute("trainerId", trainerId);
        try {
            model.addAttribute("slots", slotService.availableSlots(trainerId));
        } catch (NotFoundException e) {
            model.addAttribute("slots", java.util.List.of());
            model.addAttribute("error", e.getMessage());
        }
        return "user-slots";
    }

    /** Κράτηση μιας ώρας (FR6). Αν κάποιος κανόνας δεν επιτρέπει, γυρνάμε στις ώρες με μήνυμα. */
    @PostMapping("/bookings")
    public String book(@RequestParam long slotId,
                       @RequestParam long trainerId,
                       Authentication auth,
                       RedirectAttributes redirect) {
        try {
            bookingService.book(auth.getName(), slotId);
            redirect.addFlashAttribute("success",
                    "Το ραντεβού καταχωρήθηκε και περιμένει επιβεβαίωση από τον trainer.");
            return "redirect:/user/appointments";
        } catch (BusinessRuleException | NotFoundException | SessionsUnavailableException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/user/trainers/" + trainerId + "/slots";
        }
    }

    /** Τα ραντεβού του συνδεδεμένου χρήστη και η κατάστασή τους (FR7). */
    @GetMapping("/appointments")
    public String appointments(Authentication auth, Model model) {
        model.addAttribute("appointments", appointmentService.listForUser(auth.getName()));
        return "user-appointments";
    }
}
