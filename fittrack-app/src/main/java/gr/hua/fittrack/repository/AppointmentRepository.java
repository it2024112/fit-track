package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.Appointment;
import gr.hua.fittrack.domain.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    // Τα ραντεβού σε μια κατάσταση (π.χ. CHARGE_IN_PROGRESS)
    @EntityGraph(attributePaths = {"slot", "user"})
    List<Appointment> findByStatus(AppointmentStatus status);

    // Για το reconciliation: ραντεβού σε μια κατάσταση που δεν έχουν αλλάξει από κάποια στιγμή και πριν
    @EntityGraph(attributePaths = {"slot", "user"})
    List<Appointment> findByStatusAndUpdatedAtBefore(AppointmentStatus status, LocalDateTime before);

    // Κλειδώνει τη γραμμή του ραντεβού (SELECT ... FOR UPDATE), ώστε δύο ταυτόχρονες
    // αποδοχές/ακυρώσεις του ίδιου ραντεβού να γίνουν η μία μετά την άλλη.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") long id);

    // Α2: η κράτηση που έγινε με αυτό το κλειδί (αν υπάρχει)
    Optional<Appointment> findByBookingIdempotencyKey(String bookingIdempotencyKey);
}