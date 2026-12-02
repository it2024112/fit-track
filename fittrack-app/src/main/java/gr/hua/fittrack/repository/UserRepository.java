package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Login: βρίσκουμε τον λογαριασμό από το email
    Optional<User> findByEmail(String email);

    // Εγγραφή: έλεγχος αν το email υπάρχει ήδη (R10)
    boolean existsByEmail(String email);

    // Κράτηση: κλείδωμα της γραμμής του χρήστη μέσα στη συναλλαγή (Χ2)
    // SELECT ... FOR UPDATE -> δύο ταυτόχρονες κρατήσεις του ίδιου χρήστη περιμένουν η μία την άλλη
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);
}