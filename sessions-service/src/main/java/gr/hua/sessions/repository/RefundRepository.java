package gr.hua.sessions.repository;

import gr.hua.sessions.domain.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, String> {

    Optional<Refund> findByIdempotencyKey(String idempotencyKey);

    // M3: υπάρχει ήδη επιστροφή για αυτή τη χρέωση;
    boolean existsByChargeId(String chargeId);
}