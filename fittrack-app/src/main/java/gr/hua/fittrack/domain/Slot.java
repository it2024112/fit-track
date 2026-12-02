package gr.hua.fittrack.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Μια ώρα διαθεσιμότητας ενός trainer (διάρκεια πάντα 60 λεπτά). Πίνακας: slots
@Entity
@Table(name = "slots")
public class Slot {

    // Σταθερή διάρκεια κάθε προπόνησης (R3)
    public static final int DURATION_MINUTES = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Πολλά slots -> ένας trainer
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private User trainer;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SlotStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Slot() {
    }

    // Κάθε νέο slot ξεκινά ελεύθερο
    public Slot(User trainer, LocalDateTime startTime) {
        this.trainer = trainer;
        this.startTime = startTime;
        this.status = SlotStatus.AVAILABLE;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // Η ώρα λήξης δεν αποθηκεύεται, υπολογίζεται
    public LocalDateTime getEndTime() {
        return startTime.plusMinutes(DURATION_MINUTES);
    }

    public Long getId() { return id; }

    public User getTrainer() { return trainer; }

    public LocalDateTime getStartTime() { return startTime; }

    public SlotStatus getStatus() { return status; }
    public void setStatus(SlotStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}