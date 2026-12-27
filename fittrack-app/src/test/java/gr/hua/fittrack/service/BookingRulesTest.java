package gr.hua.fittrack.service;

import gr.hua.fittrack.exception.BusinessError;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

// Tests για τους κανόνες της κράτησης (BookingService), πάνω σε πραγματική βάση.
// Για κάθε κανόνα: η σωστή περίπτωση περνά, η λάθος απορρίπτεται και δεν μένει τίποτα στη βάση.
class BookingRulesTest extends DatabaseTestBase {

    @Autowired
    BookingService bookingService;

    @Test
    void validBooking_isPending_andSlotBecomesBooked() {
        long slot = newSlot(FUTURE, "AVAILABLE");

        bookingService.book(MARIA, slot);

        assertThat(jdbc.queryForObject("SELECT status FROM appointments WHERE slot_id = ?", String.class, slot))
                .isEqualTo("PENDING");
        assertThat(slotStatus(slot)).isEqualTo("BOOKED");
    }

    // R1: το πολύ 20 ενεργά μελλοντικά ραντεβού. Το 20ό περνά, το 21ο όχι.
    @Test
    void r1_twentiethBookingPasses_twentyFirstIsRejected() {
        for (int i = 0; i < 19; i++) {
            long s = newSlot(FUTURE.plusDays(i), "BOOKED");
            newAppointment(MARIA, s, "PENDING");
        }
        long twentieth = newSlot(FUTURE.plusDays(20), "AVAILABLE");
        long twentyFirst = newSlot(FUTURE.plusDays(21), "AVAILABLE");

        bookingService.book(MARIA, twentieth);   // 20ό: επιτρέπεται

        assertRule(() -> bookingService.book(MARIA, twentyFirst), BusinessError.ACTIVE_LIMIT_REACHED);
        assertThat(slotStatus(twentyFirst)).isEqualTo("AVAILABLE");
        assertThat(appointmentsOfSlot(twentyFirst)).isZero();
    }

    // R2: δεν γίνεται κράτηση σε ώρα που πέρασε
    @Test
    void r2_bookingInThePast_isRejected() {
        long past = newSlot(PAST, "AVAILABLE");

        assertRule(() -> bookingService.book(MARIA, past), BusinessError.SLOT_IN_PAST);
        assertThat(appointmentsOfSlot(past)).isZero();
    }

    // R4: ώρα που την έχει ήδη κλείσει άλλος χρήστης
    @Test
    void r4_slotAlreadyBooked_isRejected() {
        long slot = newSlot(FUTURE, "BOOKED");
        newAppointment(GIORGOS, slot, "PENDING");

        assertRule(() -> bookingService.book(MARIA, slot), BusinessError.SLOT_TAKEN);
        assertThat(appointmentsOfSlot(slot)).isEqualTo(1);
    }

    // R5: χωρίς διαθέσιμες συνεδρίες στη Sessions Service δεν γίνεται κράτηση
    @Test
    void r5_noSessionsLeft_isRejected() {
        when(sessionsPort.getBalance(anyLong())).thenReturn(0);
        long slot = newSlot(FUTURE, "AVAILABLE");

        assertRule(() -> bookingService.book(MARIA, slot), BusinessError.INSUFFICIENT_SESSIONS);
        assertThat(slotStatus(slot)).isEqualTo("AVAILABLE");
        assertThat(appointmentsOfSlot(slot)).isZero();
    }
}