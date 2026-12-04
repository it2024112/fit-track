package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.Appointment;
import gr.hua.fittrack.domain.AppointmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // R1: πόσα ενεργά μελλοντικά ραντεβού έχει ο χρήστης
    long countByUserIdAndStatusInAndSlotStartTimeAfter(long userId,
                                                       Collection<AppointmentStatus> statuses,
                                                       LocalDateTime after);

    // Τα ραντεβού του χρήστη (φέρνει μαζί το slot και τον trainer)
    @EntityGraph(attributePaths = {"slot", "slot.trainer"})
    List<Appointment> findByUserIdOrderBySlotStartTimeDesc(long userId);

    // Τα ραντεβού του trainer (φέρνει μαζί το slot και τον χρήστη)
    @EntityGraph(attributePaths = {"slot", "user"})
    List<Appointment> findBySlotTrainerIdOrderBySlotStartTimeDesc(long trainerId);

    // FR10: έχει το slot ενεργό ραντεβού;
    boolean existsBySlotIdAndStatusIn(long slotId, Collection<AppointmentStatus> statuses);

    // Έχει το slot οποιοδήποτε ραντεβού (και ακυρωμένο); Τότε δεν σβήνεται (foreign key).
    boolean existsBySlotId(long slotId);

    // FR17 / R9: έχει ο trainer ραντεβού με αυτόν τον χρήστη;
    boolean existsBySlotTrainerIdAndUserId(long trainerId, long userId);

    // Για το reconciliation: τα ραντεβού σε μια κατάσταση (π.χ. CHARGE_IN_PROGRESS)
    @EntityGraph(attributePaths = {"slot", "user"})
    List<Appointment> findByStatus(AppointmentStatus status);
}