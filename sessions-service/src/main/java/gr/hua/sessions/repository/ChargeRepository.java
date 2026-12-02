package gr.hua.sessions.repository;

import gr.hua.sessions.domain.Charge;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ChargeRepository extends JpaRepository<Charge, String> {

    // Για το M2 (επανάληψη) και για το GET /charges?idempotencyKey=...
    Optional<Charge> findByIdempotencyKey(String idempotencyKey);
}