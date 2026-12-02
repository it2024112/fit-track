package gr.hua.sessions.repository;

import gr.hua.sessions.domain.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    // M5: καταχωρεί το μέλος με αρχικές συνεδρίες, μόνο αν δεν υπάρχει ήδη.
    // Το ON CONFLICT DO NOTHING κάνει τον έλεγχο και την εισαγωγή σε ένα βήμα,
    // οπότε δύο ταυτόχρονα αιτήματα δεν μπορούν να το καταχωρήσουν δύο φορές.
    @Modifying
    @Query(value = """
            INSERT INTO members (member_id, available_sessions)
            VALUES (:memberId, :initialSessions)
            ON CONFLICT (member_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfMissing(@Param("memberId") Long memberId,
                        @Param("initialSessions") int initialSessions);

    // M1: αφαιρεί 1 συνεδρία μόνο αν υπάρχει υπόλοιπο.
    // Επιστρέφει 1 αν έγινε η αφαίρεση, 0 αν το υπόλοιπο ήταν ήδη 0.
    // Ο έλεγχος και η αφαίρεση γίνονται σε μία εντολή, οπότε δύο ταυτόχρονες
    // χρεώσεις δεν μπορούν να κατεβάσουν το υπόλοιπο κάτω από 0.
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Member m SET m.availableSessions = m.availableSessions - 1
            WHERE m.memberId = :memberId AND m.availableSessions > 0
            """)
    int decrementIfAvailable(@Param("memberId") Long memberId);

    // Επιστροφή συνεδρίας (refund): προσθέτει 1
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Member m SET m.availableSessions = m.availableSessions + 1
            WHERE m.memberId = :memberId
            """)
    int increment(@Param("memberId") Long memberId);
}