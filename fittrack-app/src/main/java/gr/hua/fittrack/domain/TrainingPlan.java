package gr.hua.fittrack.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Ένα πλάνο προπόνησης που ανέβασε ένας trainer για έναν χρήστη. Πίνακας: training_plans
// Το ίδιο το αρχείο θα αποθηκεύεται στο MinIO (επέκταση Α4)· εδώ κρατάμε μόνο τα στοιχεία του.
@Entity
@Table(name = "training_plans")
public class TrainingPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ο trainer που ανέβασε το πλάνο
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private User trainer;

    // Ο χρήστης για τον οποίο είναι το πλάνο
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Το αρχικό όνομα του αρχείου (π.χ. "plan-week1.pdf")
    @Column(name = "file_name", nullable = false)
    private String fileName;

    // Το κλειδί του αρχείου στο MinIO (μοναδικό)
    @Column(name = "object_key", nullable = false, unique = true)
    private String objectKey;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    protected TrainingPlan() {
    }

    public TrainingPlan(User trainer, User user, String fileName, String objectKey) {
        this.trainer = trainer;
        this.user = user;
        this.fileName = fileName;
        this.objectKey = objectKey;
    }

    @PrePersist
    void onCreate() {
        this.uploadedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public User getTrainer() { return trainer; }

    public User getUser() { return user; }

    public String getFileName() { return fileName; }

    public String getObjectKey() { return objectKey; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
}