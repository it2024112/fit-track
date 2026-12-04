package gr.hua.fittrack.api;

import gr.hua.fittrack.dto.TrainerView;
import gr.hua.fittrack.service.TrainerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Αναζήτηση trainers (FR1) από το REST API· δημόσιο, χωρίς token. */
@RestController
@RequestMapping("/api/trainers")
public class TrainerSearchApiController {

    private final TrainerService trainerService;

    public TrainerSearchApiController(TrainerService trainerService) {
        this.trainerService = trainerService;
    }

    @GetMapping
    public List<TrainerView> search(@RequestParam(required = false) String specialty) {
        return trainerService.search(specialty);
    }
}