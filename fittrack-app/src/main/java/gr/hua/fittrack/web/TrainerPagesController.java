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
import gr.hua.fittrack.dto.PlanFile;
import gr.hua.fittrack.exception.FileStorageException;
import gr.hua.fittrack.exception.InvalidFileException;
import gr.hua.fittrack.service.TrainingPlanService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/trainer")
public class TrainerPagesController {

    private final AppointmentService appointmentService;
    private final SlotService slotService;
    private final ProgressService progressService;
    private final TrainingPlanService trainingPlanService;

    public TrainerPagesController(AppointmentService appointmentService, SlotService slotService,
                                  ProgressService progressService, TrainingPlanService trainingPlanService) {
        this.appointmentService = appointmentService;
        this.slotService = slotService;
        this.progressService = progressService;
        this.trainingPlanService = trainingPlanService;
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


    // Η σελίδα: φόρμα ανεβάσματος και λίστα με όσα έχει ανεβάσει ο trainer
    @GetMapping("/plans")
    public String plans(Authentication auth, Model model) {
        // Στη λίστα επιλογής μπαίνουν μόνο οι χρήστες που έχουν ραντεβού μαζί του (μία φορά ο καθένας)
        Map<Long, String> users = new LinkedHashMap<>();
        for (AppointmentView a : appointmentService.listForTrainer(auth.getName())) {
            users.putIfAbsent(a.userId(), a.userName());
        }
        model.addAttribute("users", users);
        model.addAttribute("plans", trainingPlanService.listForTrainer(auth.getName()));
        return "trainer-plans";
    }

    // Ανέβασμα PDF για έναν χρήστη. Τους ελέγχους (PDF, 5 MB, ραντεβού) τους κάνει το service
    @PostMapping("/plans")
    public String uploadPlan(@RequestParam(required = false) Long userId,
                             @RequestParam(required = false) MultipartFile file,
                             Authentication auth, RedirectAttributes ra) {
        if (userId == null || file == null || file.isEmpty()) {
            ra.addFlashAttribute("error", "Διάλεξε χρήστη και αρχείο PDF.");
            return "redirect:/trainer/plans";
        }
        try {
            trainingPlanService.upload(auth.getName(), userId, file.getOriginalFilename(), file.getBytes());
            ra.addFlashAttribute("success", "Το πλάνο ανέβηκε.");
        } catch (InvalidFileException | NotFoundException | FileStorageException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (IOException e) {
            ra.addFlashAttribute("error", "Το αρχείο δεν μπόρεσε να διαβαστεί.");
        }
        return "redirect:/trainer/plans";
    }

    // Κατέβασμα πλάνου (μόνο αν το ανέβασε ο ίδιος, αλλιώς 404)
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