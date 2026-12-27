package gr.hua.fittrack.service;

import gr.hua.fittrack.exception.BusinessRuleException;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Tests για τη συναλλαγή της κράτησης (R4, R11, R12), πάνω σε πραγματική βάση.
class BookingTransactionTest extends DatabaseTestBase {

    @Autowired
    BookingService bookingService;

    // Ώρα μόνο για το test του rollback (σε αυτή χτυπάει ο trigger)
    private static final LocalDateTime FAIL_TIME = LocalDateTime.of(2097, 3, 1, 9, 0);

    // Δοκιμάζει μια κράτηση και επιστρέφει "OK" ή τον κωδικό του κανόνα που την απέρριψε
    private String tryBook(String email, long slotId) {
        try {
            bookingService.book(email, slotId);
            return "OK";
        } catch (BusinessRuleException e) {
            return String.valueOf(e.getCode());
        }
    }

    // R4 / R11: δύο χρήστες κλείνουν την ίδια ώρα την ίδια στιγμή.
    // Περνά μόνο η μία κράτηση· την άλλη τη σταματά ο έλεγχος ή ο partial unique index της βάσης.
    // Το τρέχουμε 5 φορές, για να φανεί ότι δεν είναι τύχη.
    @RepeatedTest(5)
    void r4_r11_twoUsersBookSameSlotAtSameTime_onlyOneSucceeds() throws Exception {
        long slot = newSlot(FUTURE, "AVAILABLE");

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<String> maria = () -> { start.await(); return tryBook(MARIA, slot); };
            Callable<String> giorgos = () -> { start.await(); return tryBook(GIORGOS, slot); };
            Future<String> a = pool.submit(maria);
            Future<String> b = pool.submit(giorgos);

            start.countDown();   // ξεκινούν και οι δύο μαζί

            List<String> results = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
            assertThat(results).containsExactlyInAnyOrder("OK", "SLOT_TAKEN");
        } finally {
            pool.shutdownNow();
        }

        assertThat(appointmentsOfSlot(slot)).isEqualTo(1);
        assertThat(slotStatus(slot)).isEqualTo("BOOKED");
    }

    // R12: αποτυχία στη μέση της κράτησης → rollback όλων.
    // Ο trigger πετάει σφάλμα όταν η κράτηση πάει να κάνει την ώρα BOOKED, ΑΦΟΥ έχει ήδη γραφτεί
    // το ραντεβού στην ίδια συναλλαγή. Μετά το σφάλμα ελέγχουμε ότι δεν έμεινε τίποτα:
    // ούτε ραντεβού, ούτε ώρα BOOKED.
    @Test
    void r12_failureInTheMiddleOfBooking_rollsBackEverything() {
        long slot = newSlot(FAIL_TIME, "AVAILABLE");

        jdbc.execute("""
                CREATE OR REPLACE FUNCTION test_forced_failure() RETURNS trigger AS $$
                BEGIN
                    IF EXISTS (SELECT 1 FROM appointments WHERE slot_id = NEW.id) THEN
                        RAISE EXCEPTION 'FORCED_FAILURE_TEST: appointment written, now failing';
                    END IF;
                    RETURN NEW;
                END
                $$ LANGUAGE plpgsql
                """);
        jdbc.execute("""
                CREATE TRIGGER test_forced_failure BEFORE UPDATE ON slots
                FOR EACH ROW WHEN (NEW.status = 'BOOKED' AND NEW.start_time = '2097-03-01 09:00:00')
                EXECUTE FUNCTION test_forced_failure()
                """);
        try {
            assertThatThrownBy(() -> bookingService.book(MARIA, slot))
                    .hasStackTraceContaining("FORCED_FAILURE_TEST");
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS test_forced_failure ON slots");
            jdbc.execute("DROP FUNCTION IF EXISTS test_forced_failure()");
        }

        // Το ραντεβού είχε γραφτεί πριν το σφάλμα, αλλά το rollback το έσβησε
        assertThat(appointmentsOfSlot(slot)).isZero();
        assertThat(slotStatus(slot)).isEqualTo("AVAILABLE");
    }
}