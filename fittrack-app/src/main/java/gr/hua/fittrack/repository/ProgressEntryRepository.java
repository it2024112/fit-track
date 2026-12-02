package gr.hua.fittrack.repository;

import gr.hua.fittrack.domain.ProgressEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProgressEntryRepository extends JpaRepository<ProgressEntry, Long> {

    // Η πρόοδος ενός χρήστη, πιο πρόσφατη πρώτα (FR8, FR17)
    List<ProgressEntry> findByUserIdOrderByEntryDateDesc(Long userId);
}