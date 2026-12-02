package gr.hua.sessions.domain;

import jakarta.persistence.*;
import java.time.Instant;

// Μία χρέωση συνεδρίας (πίνακας charges)
@Entity
@Table(name = "charges")
public class Charge {

    @Id
    @Column(name = "charge_id")
    private String chargeId;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    @Column(name = "status", nullable = false)
    private String status;

    // Το υπόλοιπο μετά τη χρέωση. Το κρατάμε για να δίνουμε την ίδια απάντηση σε επανάληψη (M2)
    @Column(name = "remaining_sessions", nullable = false)
    private int remainingSessions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Charge() { }

    public Charge(String chargeId, String idempotencyKey, Long memberId,
                  Long appointmentId, int remainingSessions) {
        this.chargeId = chargeId;
        this.idempotencyKey = idempotencyKey;
        this.memberId = memberId;
        this.appointmentId = appointmentId;
        this.status = "COMPLETED";
        this.remainingSessions = remainingSessions;
        this.createdAt = Instant.now();
    }

    public String getChargeId() { return chargeId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Long getMemberId() { return memberId; }
    public Long getAppointmentId() { return appointmentId; }
    public String getStatus() { return status; }
    public int getRemainingSessions() { return remainingSessions; }
    public Instant getCreatedAt() { return createdAt; }
}