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
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import gr.hua.fittrack.dto.ProgressForm;
import gr.hua.fittrack.service.ProgressService;
import jakarta.validation.Valid;
import org.springframework.validation.BindingResult;
import java.time.LocalDate;

/** Σελίδες του Χρήστη (ρόλος USER): ελεύθερες ώρες, κράτηση, τα ραντεβού μου. */
@Controller
@RequestMapping("/user")
public class UserPagesController {

    private final SlotService slotService;
    private final BookingService bookingService;
    private final AppointmentService appointmentService;
    private final ProgressService progressService;

    public UserPagesController(SlotService slotService,
                               BookingService bookingService,
                               AppointmentService appointmentService, ProgressService progressService) {
        this.slotService = slotService;
        this.bookingService = bookingService;
        this.appointmentService = appointmentService;
        this.progressService = progressService;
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
    // Η σελίδα με τη φόρμα και τις μετρήσεις του χρήστη
    @GetMapping("/progress")
    public String progress(Authentication auth, Model model) {
        ProgressForm form = new ProgressForm();
        form.setEntryDate(LocalDate.now());
        model.addAttribute("form", form);
        model.addAttribute("entries", progressService.listForUser(auth.getName()));
        return "user-progress";
    }

    // Νέα μέτρηση. Αν η φόρμα έχει λάθη, δείχνουμε ξανά τη σελίδα με τα μηνύματα
    @PostMapping("/progress")
    public String addProgress(@Valid @ModelAttribute("form") ProgressForm form, BindingResult result,
                              Authentication auth, Model model, RedirectAttributes ra) {
        if (result.hasErrors()) {
            model.addAttribute("entries", progressService.listForUser(auth.getName()));
            return "user-progress";
        }
        progressService.addEntry(auth.getName(), form.getEntryDate(), form.getWeightKg(), form.getNote());
        ra.addFlashAttribute("success", "Η μέτρηση καταχωρήθηκε.");
        return "redirect:/user/progress";
    }
}
