package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.ApiError;
import gr.hua.fittrack.dto.PlanFile;
import gr.hua.fittrack.dto.TrainingPlanView;
import gr.hua.fittrack.service.TrainingPlanService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/plans")
public class PlanApiController {

    private final TrainingPlanService trainingPlanService;

    public PlanApiController(TrainingPlanService trainingPlanService) {
        this.trainingPlanService = trainingPlanService;
    }

    // Τα πλάνα του συνδεδεμένου χρήστη (FR9)
    @GetMapping
    public List<TrainingPlanView> mine(Authentication auth) {
        return trainingPlanService.listForUser(auth.getName());
    }

    // Τα πλάνα που έχει ανεβάσει ο συνδεδεμένος trainer
    @GetMapping("/trainer")
    public List<TrainingPlanView> uploaded(Authentication auth) {
        return trainingPlanService.listForTrainer(auth.getName());
    }

    // Ανέβασμα PDF για χρήστη (FR16). Τους ελέγχους (PDF, 5 MB, ραντεβού) τους κάνει το service
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(@RequestParam(required = false) Long userId,
                                    @RequestParam(required = false) MultipartFile file,
                                    Authentication auth) throws IOException {
        if (userId == null || file == null || file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("VALIDATION_ERROR", "Χρειάζονται userId και αρχείο PDF"));
        }
        TrainingPlanView plan = trainingPlanService.upload(
                auth.getName(), userId, file.getOriginalFilename(), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(plan);
    }

    // Κατέβασμα: μόνο ο χρήστης του πλάνου ή ο trainer που το ανέβασε (αλλιώς 404)
    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable long id, Authentication auth) {
        PlanFile plan = trainingPlanService.download(auth.getName(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(plan.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(plan.content());
    }
}