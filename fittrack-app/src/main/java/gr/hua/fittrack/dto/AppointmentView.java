package gr.hua.fittrack.dto;

import gr.hua.fittrack.domain.Appointment;
import gr.hua.fittrack.domain.AppointmentStatus;
import gr.hua.fittrack.domain.RefundStatus;
import gr.hua.fittrack.domain.Slot;

import java.time.LocalDateTime;

// Ένα ραντεβού με την ώρα, τον trainer και τον χρήστη, έτοιμο για εμφάνιση.
public record AppointmentView(
        long id,
        AppointmentStatus status,
        long slotId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        long trainerId,
        String trainerName,
        long userId,
        String userName,
        RefundStatus refundStatus,
        String trainerNotes
) {
    public static AppointmentView from(Appointment a) {
        Slot slot = a.getSlot();
        return new AppointmentView(
                a.getId(),
                a.getStatus(),
                slot.getId(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getTrainer().getId(),
                slot.getTrainer().getFullName(),
                a.getUser().getId(),
                a.getUser().getFullName(),
                a.getRefundStatus(),
                a.getTrainerNotes()
        );
    }
}