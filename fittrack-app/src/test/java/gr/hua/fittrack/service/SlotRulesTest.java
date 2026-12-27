package gr.hua.fittrack.service;

import gr.hua.fittrack.exception.BusinessError;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// Tests για τους κανόνες των ωρών του trainer (SlotService), πάνω σε πραγματική βάση.
class SlotRulesTest extends DatabaseTestBase {

    @Autowired
    SlotService slotService;

    private static final LocalDateTime TEN = LocalDateTime.of(2099, 2, 1, 10, 0);

    private int slotsAt(LocalDateTime start) {
        return jdbc.queryForObject("SELECT count(*) FROM slots WHERE start_time = ?",
                Integer.class, java.sql.Timestamp.valueOf(start));
    }

    // R3: δύο ώρες που δεν επικαλύπτονται (10:00 και 11:00) δημιουργούνται κανονικά
    @Test
    void r3_slotsWithoutOverlap_areCreated() {
        slotService.createSlot(NIKOS, TEN);
        slotService.createSlot(NIKOS, TEN.plusHours(1));

        assertThat(slotsAt(TEN)).isEqualTo(1);
        assertThat(slotsAt(TEN.plusHours(1))).isEqualTo(1);
    }

    // R3: ώρα που πέφτει πάνω σε άλλη (10:30, ή ξανά 10:00) απορρίπτεται
    @Test
    void r3_overlappingSlot_isRejected() {
        slotService.createSlot(NIKOS, TEN);

        assertRule(() -> slotService.createSlot(NIKOS, TEN.plusMinutes(30)), BusinessError.SLOT_OVERLAP);
        assertRule(() -> slotService.createSlot(NIKOS, TEN), BusinessError.SLOT_OVERLAP);
        assertThat(slotsAt(TEN.plusMinutes(30))).isZero();
        assertThat(slotsAt(TEN)).isEqualTo(1);
    }

    // R2: ο trainer δεν μπορεί να βάλει ώρα στο παρελθόν
    @Test
    void r2_slotInThePast_isRejected() {
        assertRule(() -> slotService.createSlot(NIKOS, PAST), BusinessError.SLOT_IN_PAST);
        assertThat(slotsAt(PAST)).isZero();
    }
}