package gr.hua.fittrack.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

// Φόρμα της σελίδας «Η πρόοδός μου»
public class ProgressForm {

    @NotNull(message = "Η ημερομηνία είναι υποχρεωτική")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate entryDate;

    // Στη βάση είναι numeric(5,2), άρα έως 999.99
    @NotNull(message = "Το βάρος είναι υποχρεωτικό")
    @Positive(message = "Το βάρος πρέπει να είναι μεγαλύτερο από 0")
    @Digits(integer = 3, fraction = 2, message = "Το βάρος γράφεται με έως 3 ψηφία και 2 δεκαδικά")
    private BigDecimal weightKg;

    @Size(max = 500, message = "Η σημείωση είναι έως 500 χαρακτήρες")
    private String note;

    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }

    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
