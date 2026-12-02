package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.Slot;
import gr.hua.fittrack.domain.SlotStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    // Ελεύθερα μελλοντικά slots ενός trainer, για τον χρήστη (FR5, R2)
    List<Slot> findByTrainerIdAndStatusAndStartTimeAfterOrderByStartTimeAsc(
            Long trainerId, SlotStatus status, LocalDateTime after);

    // Όλα τα slots ενός trainer, για τη δική του σελίδα (FR10)
    List<Slot> findByTrainerIdOrderByStartTimeAsc(Long trainerId);

    // Επικάλυψη (R3): υπάρχει slot του trainer που ξεκινά μέσα στο (νέα έναρξη - 60', νέα έναρξη + 60');
    boolean existsByTrainerIdAndStartTimeAfterAndStartTimeBefore(
            Long trainerId, LocalDateTime from, LocalDateTime to);
}