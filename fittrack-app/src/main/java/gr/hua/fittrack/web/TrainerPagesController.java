package gr.hua.fittrack.web;

import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.service.AppointmentService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/trainer")
public class TrainerPagesController {

    private final AppointmentService appointmentService;

    public TrainerPagesController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    // Όλα τα ραντεβού του συνδεδεμένου trainer
    @GetMapping("/appointments")
    public String appointments(Authentication auth, Model model) {
        model.addAttribute("appointments", appointmentService.listForTrainer(auth.getName()));
        return "trainer-appointments";
    }

    // Αποδοχή: γίνεται η χρέωση στη Sessions Service (μπορεί να πάρει λίγα δευτερόλεπτα)
    @PostMapping("/appointments/{id}/accept")
    public String accept(@PathVariable long id, Authentication auth, RedirectAttributes ra) {
        try {
            AppointmentView a = appointmentService.accept(auth.getName(), id);
            String status = String.valueOf(a.status());
            if (status.equals("CONFIRMED")) {
                ra.addFlashAttribute("success", "Το ραντεβού επιβεβαιώθηκε.");
            } else if (status.equals("CHARGE_IN_PROGRESS")) {
                ra.addFlashAttribute("success", "Η χρέωση είναι σε εξέλιξη. Η κατάσταση θα ενημερωθεί σύντομα.");
            } else {
                ra.addFlashAttribute("error", "Η χρέωση δεν έγινε (π.χ. δεν υπάρχουν διαθέσιμες συνεδρίες).");
            }
        } catch (BusinessRuleException | NotFoundException | SessionsUnavailableException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/trainer/appointments";
    }

    // Απόρριψη ραντεβού σε αναμονή
    @PostMapping("/appointments/{id}/reject")
    public String reject(@PathVariable long id, Authentication auth, RedirectAttributes ra) {
        try {
            appointmentService.reject(auth.getName(), id);
            ra.addFlashAttribute("success", "Το ραντεβού απορρίφθηκε.");
        } catch (BusinessRuleException | NotFoundException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/trainer/appointments";
    }

    // Ακύρωση επιβεβαιωμένου ραντεβού (επιστρέφεται η συνεδρία, R8)
    @PostMapping("/appointments/{id}/cancel")
    public String cancel(@PathVariable long id, Authentication auth, RedirectAttributes ra) {
        try {
            appointmentService.cancel(auth.getName(), id);
            ra.addFlashAttribute("success", "Το ραντεβού ακυρώθηκε.");
        } catch (BusinessRuleException | NotFoundException | SessionsUnavailableException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/trainer/appointments";
    }
}