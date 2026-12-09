package gr.hua.fittrack.dto;

import gr.hua.fittrack.domain.ProgressEntry;

import java.math.BigDecimal;
import java.time.LocalDate;

// Μία καταγραφή προόδου, έτοιμη για εμφάνιση.
public record ProgressView(
        long id,
        LocalDate entryDate,
        BigDecimal weightKg,
        String note
) {
    public static ProgressView from(ProgressEntry e) {
        return new ProgressView(e.getId(), e.getEntryDate(), e.getWeightKg(), e.getNote());
    }
}