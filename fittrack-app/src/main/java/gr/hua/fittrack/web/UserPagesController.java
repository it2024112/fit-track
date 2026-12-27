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
import gr.hua.fittrack.dto.PlanFile;
import gr.hua.fittrack.exception.FileStorageException;
import gr.hua.fittrack.service.TrainingPlanService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;

/** Σελίδες του Χρήστη (ρόλος USER): ελεύθερες ώρες, κράτηση, τα ραντεβού μου. */
@Controller
@RequestMapping("/user")
public class UserPagesController {

    private final SlotService slotService;
    private final BookingService bookingService;
    private final AppointmentService appointmentService;
    private final ProgressService progressService;
    private final TrainingPlanService trainingPlanService;

    public UserPagesController(SlotService slotService,
                               BookingService bookingService,
                               AppointmentService appointmentService, ProgressService progressService, TrainingPlanService trainingPlanService) {
        this.slotService = slotService;
        this.bookingService = bookingService;
        this.appointmentService = appointmentService;
        this.progressService = progressService;
        this.trainingPlanService = trainingPlanService;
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
                       @RequestParam(required = false) String idempotencyKey,
                       Authentication auth,
                       RedirectAttributes redirect) {
        try {
            bookingService.book(auth.getName(), slotId, idempotencyKey);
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
    // ---------- Πλάνα προπόνησης (FR9) ----------

    // Τα πλάνα που έχουν ανεβάσει οι trainers για τον συνδεδεμένο χρήστη
    @GetMapping("/plans")
    public String plans(Authentication auth, Model model) {
        model.addAttribute("plans", trainingPlanService.listForUser(auth.getName()));
        return "user-plans";
    }

    // Κατέβασμα πλάνου (μόνο αν είναι δικό του, αλλιώς 404)
    @GetMapping("/plans/{id}/download")
    public ResponseEntity<byte[]> downloadPlan(@PathVariable long id, Authentication auth) {
        try {
            PlanFile plan = trainingPlanService.download(auth.getName(), id);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                            .filename(plan.fileName(), StandardCharsets.UTF_8).build().toString())
                    .body(plan.content());
        } catch (NotFoundException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (FileStorageException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
}
