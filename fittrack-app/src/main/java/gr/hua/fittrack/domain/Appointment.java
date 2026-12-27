package gr.hua.fittrack.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Ένα ραντεβού: ποιος χρήστης έκλεισε ποιο slot και σε τι κατάσταση είναι. Πίνακας: appointments
// Το "το πολύ 1 ενεργό ραντεβού ανά slot" (R11) το επιβάλλει η βάση με το partial unique index.
@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ο χρήστης που έκλεισε το ραντεβού
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Το slot (από εδώ βρίσκουμε και τον trainer: slot.getTrainer())
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private Slot slot;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AppointmentStatus status;

    @Column(name = "trainer_notes", columnDefinition = "text")
    private String trainerNotes;

    // Στοιχεία της χρέωσης στη Sessions Service
    @Column(name = "charge_idempotency_key", unique = true)
    private String chargeIdempotencyKey;

    @Column(name = "charge_id")
    private String chargeId;

    // Στοιχεία της επιστροφής συνεδρίας (όταν ακυρώνεται επιβεβαιωμένο ραντεβού)
    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", nullable = false)
    private RefundStatus refundStatus;

    @Column(name = "refund_idempotency_key", unique = true)
    private String refundIdempotencyKey;

    // Κλειδί του αιτήματος κράτησης (Α2): ίδιο κλειδί = ίδια κράτηση, όχι δεύτερη
    @Column(name = "booking_idempotency_key", unique = true)
    private String bookingIdempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Appointment() {
    }

    // Κάθε νέα κράτηση ξεκινά ΣΕ ΑΝΑΜΟΝΗ, χωρίς επιστροφή
    public Appointment(User user, Slot slot) {
        this.user = user;
        this.slot = slot;
        this.status = AppointmentStatus.PENDING;
        this.refundStatus = RefundStatus.NONE;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    // Σε κάθε UPDATE ενημερώνεται η ώρα τελευταίας αλλαγής
    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // Ενεργό = PENDING, CHARGE_IN_PROGRESS ή CONFIRMED (R1, R11)
    public boolean isActive() {
        return AppointmentStatus.ACTIVE.contains(status);
    }

    public Long getId() { return id; }

    public User getUser() { return user; }

    public Slot getSlot() { return slot; }

    public AppointmentStatus getStatus() { return status; }
    public void setStatus(AppointmentStatus status) { this.status = status; }

    public String getTrainerNotes() { return trainerNotes; }
    public void setTrainerNotes(String trainerNotes) { this.trainerNotes = trainerNotes; }

    public String getChargeIdempotencyKey() { return chargeIdempotencyKey; }
    public void setChargeIdempotencyKey(String chargeIdempotencyKey) { this.chargeIdempotencyKey = chargeIdempotencyKey; }

    public String getChargeId() { return chargeId; }
    public void setChargeId(String chargeId) { this.chargeId = chargeId; }

    public RefundStatus getRefundStatus() { return refundStatus; }
    public void setRefundStatus(RefundStatus refundStatus) { this.refundStatus = refundStatus; }

    public String getRefundIdempotencyKey() { return refundIdempotencyKey; }
    public void setRefundIdempotencyKey(String refundIdempotencyKey) { this.refundIdempotencyKey = refundIdempotencyKey; }

    public String getBookingIdempotencyKey() { return bookingIdempotencyKey; }
    public void setBookingIdempotencyKey(String bookingIdempotencyKey) { this.bookingIdempotencyKey = bookingIdempotencyKey; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
}