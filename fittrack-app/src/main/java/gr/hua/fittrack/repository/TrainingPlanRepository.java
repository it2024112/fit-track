package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.TrainingPlan;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainingPlanRepository extends JpaRepository<TrainingPlan, Long> {

    // Τα πλάνα που αφορούν έναν χρήστη (FR9)
    @EntityGraph(attributePaths = "trainer")
    List<TrainingPlan> findByUserIdOrderByUploadedAtDesc(Long userId);

    // Τα πλάνα που ανέβασε ένας trainer (FR16)
    @EntityGraph(attributePaths = "user")
    List<TrainingPlan> findByTrainerIdOrderByUploadedAtDesc(Long trainerId);
}