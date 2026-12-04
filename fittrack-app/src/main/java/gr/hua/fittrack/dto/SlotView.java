package gr.hua.fittrack.dto;

import gr.hua.fittrack.domain.Slot;
import gr.hua.fittrack.domain.SlotStatus;

import java.time.LocalDateTime;

// Μια ώρα του trainer, έτοιμη για εμφάνιση.
public record SlotView(
        long id,
        long trainerId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        SlotStatus status
) {
    public static SlotView from(Slot slot) {
        return new SlotView(
                slot.getId(),
                slot.getTrainer().getId(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getStatus()
        );
    }
}