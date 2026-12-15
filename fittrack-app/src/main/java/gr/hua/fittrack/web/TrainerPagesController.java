package gr.hua.fittrack.web;

import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.exception.NotFoundException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.service.AppointmentService;
import gr.hua.fittrack.service.ProgressService;
import gr.hua.fittrack.service.SlotService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

@Controller
@RequestMapping("/trainer")
public class TrainerPagesController {

    private final AppointmentService appointmentService;
    private final SlotService slotService;
    private final ProgressService progressService;

    public TrainerPagesController(AppointmentService appointmentService, SlotService slotService,
                                  ProgressService progressService) {
        this.appointmentService = appointmentService;
        this.slotService = slotService;
        this.progressService = progressService;
    }

    // ---------- Ραντεβού ----------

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

    // ---------- Ώρες (slots) ----------

    // Όλες οι ώρες του trainer
    @GetMapping("/slots")
    public String slots(Authentication auth, Model model) {
        model.addAttribute("slots", slotService.slotsOfTrainer(auth.getName()));
        return "trainer-slots";
    }

    // Νέα ώρα. Το πεδίο datetime-local στέλνει π.χ. 2026-12-12T13:00
    @PostMapping("/slots")
    public String createSlot(@RequestParam(required = false)
                             @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startTime,
                             Authentication auth, RedirectAttributes ra) {
        if (startTime == null) {
            ra.addFlashAttribute("error", "Διάλεξε ημερομηνία και ώρα.");
            return "redirect:/trainer/slots";
        }
        try {
            slotService.createSlot(auth.getName(), startTime);
            ra.addFlashAttribute("success", "Η ώρα προστέθηκε.");
        } catch (BusinessRuleException | NotFoundException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/trainer/slots";
    }

    // Διαγραφή ώρας (μόνο αν δεν έχει ενεργό ραντεβού)
    @PostMapping("/slots/{id}/delete")
    public String deleteSlot(@PathVariable long id, Authentication auth, RedirectAttributes ra) {
        try {
            slotService.deleteSlot(auth.getName(), id);
            ra.addFlashAttribute("success", "Η ώρα διαγράφηκε.");
        } catch (BusinessRuleException | NotFoundException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/trainer/slots";
    }


    // Αποθήκευση σημείωσης. Κενό κείμενο σβήνει τη σημείωση
    @PostMapping("/appointments/{id}/notes")
    public String updateNotes(@PathVariable long id, @RequestParam(required = false) String notes,
                              Authentication auth, RedirectAttributes ra) {
        if (notes != null && notes.length() > 1000) {
            ra.addFlashAttribute("error", "Η σημείωση είναι έως 1000 χαρακτήρες.");
            return "redirect:/trainer/appointments";
        }
        try {
            appointmentService.updateNotes(auth.getName(), id, notes);
            ra.addFlashAttribute("success", "Η σημείωση αποθηκεύτηκε.");
        } catch (BusinessRuleException | NotFoundException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/trainer/appointments";
    }



    // Μόνο για χρήστη που έχει ραντεβού με τον trainer (αλλιώς NotFoundException, R9)
    @GetMapping("/users/{userId}/progress")
    public String userProgress(@PathVariable long userId, Authentication auth,
                               Model model, RedirectAttributes ra) {
        try {
            model.addAttribute("entries", progressService.listForTrainer(auth.getName(), userId));
        } catch (NotFoundException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/trainer/appointments";
        }
        return "trainer-progress";
    }
}