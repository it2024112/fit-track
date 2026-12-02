package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.Appointment;
import gr.hua.fittrack.domain.AppointmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // Πόσα ενεργά μελλοντικά ραντεβού έχει ο χρήστης (R1, όριο 20)
    long countByUserIdAndStatusInAndSlotStartTimeAfter(
            Long userId, Collection<AppointmentStatus> statuses, LocalDateTime now);

    // Τα ραντεβού ενός χρήστη, με το slot και τον trainer (FR7)
    @EntityGraph(attributePaths = {"slot", "slot.trainer"})
    List<Appointment> findByUserIdOrderBySlotStartTimeDesc(Long userId);

    // Τα ραντεβού ενός trainer, με το slot και τον χρήστη (FR11)
    @EntityGraph(attributePaths = {"slot", "user"})
    List<Appointment> findBySlotTrainerIdOrderBySlotStartTimeDesc(Long trainerId);

    // Υπάρχει ενεργό ραντεβού σε αυτό το slot; (FR10: διαγραφή slot μόνο αν δεν υπάρχει)
    boolean existsBySlotIdAndStatusIn(Long slotId, Collection<AppointmentStatus> statuses);

    // Έχει ο trainer ραντεβού με αυτόν τον χρήστη; (FR17, R9: προβολή προόδου)
    boolean existsBySlotTrainerIdAndUserId(Long trainerId, Long userId);

    // Ραντεβού σε συγκεκριμένη κατάσταση, π.χ. CHARGE_IN_PROGRESS για το reconciliation (Χ5)
    List<Appointment> findByStatus(AppointmentStatus status);
}