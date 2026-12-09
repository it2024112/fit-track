package gr.hua.fittrack.dto;

import gr.hua.fittrack.domain.TrainingPlan;

import java.time.LocalDateTime;

// Ένα πλάνο προπόνησης για εμφάνιση σε λίστα (χωρίς το ίδιο το αρχείο).
public record TrainingPlanView(
        long id,
        long trainerId,
        String trainerName,
        long userId,
        String userName,
        String fileName,
        LocalDateTime uploadedAt
) {
    public static TrainingPlanView from(TrainingPlan p) {
        return new TrainingPlanView(
                p.getId(),
                p.getTrainer().getId(),
                p.getTrainer().getFullName(),
                p.getUser().getId(),
                p.getUser().getFullName(),
                p.getFileName(),
                p.getUploadedAt()
        );
    }
}