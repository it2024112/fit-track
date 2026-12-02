package gr.hua.fittrack.domain;

import jakarta.persistence.*;

// Επιπλέον στοιχεία ενός trainer (ειδικότητα, βιογραφικό). Πίνακας: trainer_profiles
// Σχέση 1:1 με τον User: το id του προφίλ είναι το ίδιο με το id του trainer.
@Entity
@Table(name = "trainer_profiles")
public class TrainerProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    // Το @MapsId λέει: πάρε το id από τον user (shared primary key)
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "specialty", nullable = false)
    private String specialty;

    @Column(name = "bio", columnDefinition = "text")
    private String bio;

    protected TrainerProfile() {
    }

    public TrainerProfile(User user, String specialty, String bio) {
        this.user = user;
        this.specialty = specialty;
        this.bio = bio;
    }

    public Long getUserId() { return userId; }

    public User getUser() { return user; }

    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
}