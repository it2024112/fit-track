package gr.hua.sessions.domain;

import jakarta.persistence.*;
import java.time.Instant;

// Ένα μέλος και το υπόλοιπο συνεδριών του (πίνακας members)
@Entity
@Table(name = "members")
public class Member {

    // Το id το δίνει το FitTrack (το id του χρήστη), γι' αυτό δεν το παράγουμε εμείς
    @Id
    @Column(name = "member_id")
    private Long memberId;

    @Column(name = "available_sessions", nullable = false)
    private int availableSessions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Member() { }   // το χρειάζεται το JPA

    public Long getMemberId() { return memberId; }
    public int getAvailableSessions() { return availableSessions; }
    public Instant getCreatedAt() { return createdAt; }
}