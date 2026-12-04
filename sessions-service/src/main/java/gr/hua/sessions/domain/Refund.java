package gr.hua.sessions.domain;

import jakarta.persistence.*;
import java.time.Instant;

// Μία επιστροφή συνεδρίας (πίνακας refunds)
@Entity
@Table(name = "refunds")
public class Refund {

    @Id
    @Column(name = "refund_id")
    private String refundId;

    // Μοναδικό στη βάση: μία επιστροφή ανά χρέωση (M3)
    @Column(name = "charge_id", nullable = false, unique = true)
    private String chargeId;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "remaining_sessions", nullable = false)
    private int remainingSessions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Refund() { }

    public Refund(String refundId, String chargeId, String idempotencyKey, int remainingSessions) {
        this.refundId = refundId;
        this.chargeId = chargeId;
        this.idempotencyKey = idempotencyKey;
        this.remainingSessions = remainingSessions;
        this.createdAt = Instant.now();
    }

    public String getRefundId() { return refundId; }
    public String getChargeId() { return chargeId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public int getRemainingSessions() { return remainingSessions; }
    public Instant getCreatedAt() { return createdAt; }
}