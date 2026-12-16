package gr.hua.fittrack.dto;

import jakarta.validation.constraints.Size;

// Σώμα του PUT /api/appointments/{id}/notes, π.χ. {"notes": "Να φέρει πετσέτα"}. Κενό σβήνει τη σημείωση
public record NotesRequest(
        @Size(max = 1000, message = "Η σημείωση είναι έως 1000 χαρακτήρες") String notes) {
}
