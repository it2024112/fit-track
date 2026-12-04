package gr.hua.fittrack.dto;

import gr.hua.fittrack.domain.TrainerProfile;

// Ένας trainer με την ειδικότητα και το βιογραφικό του, για την αναζήτηση.
public record TrainerView(
        long userId,
        String fullName,
        String specialty,
        String bio
) {
    public static TrainerView from(TrainerProfile p) {
        return new TrainerView(
                p.getUser().getId(),
                p.getUser().getFullName(),
                p.getSpecialty(),
                p.getBio()
        );
    }
}