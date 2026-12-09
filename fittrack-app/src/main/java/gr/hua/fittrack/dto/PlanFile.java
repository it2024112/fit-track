package gr.hua.fittrack.dto;

// Το αρχείο ενός πλάνου για κατέβασμα: το όνομά του και τα bytes του PDF.
public record PlanFile(
        String fileName,
        byte[] content
) {
}