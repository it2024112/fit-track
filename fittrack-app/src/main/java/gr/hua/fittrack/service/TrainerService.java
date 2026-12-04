package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.TrainerView;
import gr.hua.fittrack.repository.TrainerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Αναζήτηση trainers με βάση την ειδικότητα (FR1).
@Service
public class TrainerService {

    private final TrainerProfileRepository trainerProfileRepository;

    public TrainerService(TrainerProfileRepository trainerProfileRepository) {
        this.trainerProfileRepository = trainerProfileRepository;
    }

    // Αν δεν δοθεί ειδικότητα, επιστρέφει όλους τους trainers.
    @Transactional(readOnly = true)
    public List<TrainerView> search(String specialty) {
        if (specialty == null || specialty.isBlank()) {
            return trainerProfileRepository.findAllByOrderBySpecialtyAsc()
                    .stream().map(TrainerView::from).toList();
        }
        return trainerProfileRepository.findBySpecialtyContainingIgnoreCase(specialty.trim())
                .stream().map(TrainerView::from).toList();
    }
}