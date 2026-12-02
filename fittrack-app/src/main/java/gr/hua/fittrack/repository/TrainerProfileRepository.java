package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.TrainerProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainerProfileRepository extends JpaRepository<TrainerProfile, Long> {

    // Αναζήτηση trainers με βάση την ειδικότητα (FR1), φέρνει μαζί και το όνομα του trainer
    @EntityGraph(attributePaths = "user")
    List<TrainerProfile> findBySpecialtyContainingIgnoreCase(String specialty);

    // Όλοι οι trainers (FR1, χωρίς φίλτρο)
    @EntityGraph(attributePaths = "user")
    List<TrainerProfile> findAllByOrderBySpecialtyAsc();
}