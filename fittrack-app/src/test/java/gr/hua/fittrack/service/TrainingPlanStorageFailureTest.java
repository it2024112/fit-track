package gr.hua.fittrack.service;

import gr.hua.fittrack.exception.FileStorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Α4: τι γίνεται όταν το MinIO δεν απαντά.
// Στα tests η εφαρμογή ψάχνει το MinIO στο localhost:9000, όπου δεν ακούει τίποτα
// (το MinIO δεν έχει δημοσιευμένο port), άρα για το test είναι σαν να έχει πέσει.
// Περιμένουμε FileStorageException (→ 503) και καμία μισή εγγραφή στη βάση.
class TrainingPlanStorageFailureTest extends DatabaseTestBase {

    @Autowired
    TrainingPlanService trainingPlanService;

    // Μικρό "PDF": αρκεί να ξεκινά με %PDF- για να περάσει τον έλεγχο αρχείου
    private static final byte[] PDF = "%PDF-1.4 test plan".getBytes(StandardCharsets.UTF_8);

    @BeforeEach
    void cleanPlans() {
        jdbc.update("DELETE FROM training_plans");
    }

    private int plansInDb() {
        return jdbc.queryForObject("SELECT count(*) FROM training_plans", Integer.class);
    }

    // Ανέβασμα με το MinIO κάτω: σφάλμα αποθήκευσης και ΔΕΝ γράφεται τίποτα στη βάση
    @Test
    void upload_whenStorageIsDown_failsAndSavesNothing() {
        long slot = newSlot(FUTURE, "BOOKED");
        newAppointment(MARIA, slot, "CONFIRMED");   // ο Νίκος έχει ραντεβού με τη Μαρία

        assertThatThrownBy(() -> trainingPlanService.upload(NIKOS, userId(MARIA), "plano.pdf", PDF))
                .isInstanceOf(FileStorageException.class);

        assertThat(plansInDb()).isZero();
    }

    // Κατέβασμα με το MinIO κάτω: σφάλμα αποθήκευσης (→ 503), όχι λάθος αρχείο ή κρασάρισμα
    @Test
    void download_whenStorageIsDown_failsWithStorageError() {
        long planId = jdbc.queryForObject(
                "INSERT INTO training_plans (trainer_id, user_id, file_name, object_key) VALUES (?, ?, ?, ?) RETURNING id",
                Long.class, userId(NIKOS), userId(MARIA), "plano.pdf", "plans/" + UUID.randomUUID() + ".pdf");

        assertThatThrownBy(() -> trainingPlanService.download(MARIA, planId))
                .isInstanceOf(FileStorageException.class);
    }
}