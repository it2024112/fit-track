package gr.hua.fittrack.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

// Μια καταγραφή προόδου του χρήστη (ημερομηνία, βάρος, σημείωση). Πίνακας: progress_entries
@Entity
@Table(name = "progress_entries")
public class ProgressEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    // BigDecimal για ακρίβεια σε δεκαδικά (numeric(5,2) στη βάση, π.χ. 82.50)
    @Column(name = "weight_kg", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightKg;

    @Column(name = "note", columnDefinition = "text")
    private String note;

    protected ProgressEntry() {
    }

    public ProgressEntry(User user, LocalDate entryDate, BigDecimal weightKg, String note) {
        this.user = user;
        this.entryDate = entryDate;
        this.weightKg = weightKg;
        this.note = note;
    }

    public Long getId() { return id; }

    public User getUser() { return user; }

    public LocalDate getEntryDate() { return entryDate; }

    public BigDecimal getWeightKg() { return weightKg; }

    public String getNote() { return note; }
}