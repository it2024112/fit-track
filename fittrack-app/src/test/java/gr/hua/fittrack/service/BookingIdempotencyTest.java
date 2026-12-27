package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.AppointmentView;
import gr.hua.fittrack.exception.BusinessError;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// Tests για την Α2: το ίδιο αίτημα κράτησης (ίδιο Idempotency-Key) δεν κάνει δεύτερη κράτηση.
class BookingIdempotencyTest extends DatabaseTestBase {

    @Autowired
    BookingService bookingService;

    // Το ίδιο αίτημα δύο φορές → μία κράτηση, και η 2η απάντηση είναι το ίδιο ραντεβού
    @Test
    void sameKeyTwice_onlyOneBooking() {
        long slot = newSlot(FUTURE, "AVAILABLE");
        String key = UUID.randomUUID().toString();

        AppointmentView first = bookingService.book(MARIA, slot, key);
        AppointmentView second = bookingService.book(MARIA, slot, key);

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(appointmentsOfSlot(slot)).isEqualTo(1);
    }

    // Ίδιο κλειδί για άλλη ώρα → 409 IDEMPOTENCY_KEY_CONFLICT, και η 2η ώρα μένει ελεύθερη
    @Test
    void sameKeyForOtherSlot_isConflict() {
        long slot1 = newSlot(FUTURE, "AVAILABLE");
        long slot2 = newSlot(FUTURE.plusDays(1), "AVAILABLE");
        String key = UUID.randomUUID().toString();

        bookingService.book(MARIA, slot1, key);

        assertRule(() -> bookingService.book(MARIA, slot2, key), BusinessError.IDEMPOTENCY_KEY_CONFLICT);
        assertThat(appointmentsOfSlot(slot2)).isZero();
        assertThat(slotStatus(slot2)).isEqualTo("AVAILABLE");
    }

    // Το κλειδί ενός χρήστη δεν μπορεί να το χρησιμοποιήσει άλλος
    @Test
    void sameKeyFromOtherUser_isConflict() {
        long slot = newSlot(FUTURE, "AVAILABLE");
        String key = UUID.randomUUID().toString();

        bookingService.book(MARIA, slot, key);

        assertRule(() -> bookingService.book(GIORGOS, slot, key), BusinessError.IDEMPOTENCY_KEY_CONFLICT);
        assertThat(appointmentsOfSlot(slot)).isEqualTo(1);
    }

    // Χωρίς κλειδί όλα όπως πριν: η 2η κράτηση της ίδιας ώρας απορρίπτεται
    @Test
    void withoutKey_secondBookingIsSlotTaken() {
        long slot = newSlot(FUTURE, "AVAILABLE");

        bookingService.book(MARIA, slot);

        assertRule(() -> bookingService.book(MARIA, slot), BusinessError.SLOT_TAKEN);
        assertThat(appointmentsOfSlot(slot)).isEqualTo(1);
    }

    // Το ίδιο αίτημα δύο φορές ΤΑΥΤΟΧΡΟΝΑ (π.χ. retry πριν απαντήσει το πρώτο):
    // και τα δύο παίρνουν το ίδιο ραντεβού, και στη βάση υπάρχει ένα. 5 επαναλήψεις.
    @RepeatedTest(5)
    void sameKeyAtTheSameTime_onlyOneBooking() throws Exception {
        long slot = newSlot(FUTURE, "AVAILABLE");
        String key = UUID.randomUUID().toString();

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<AppointmentView> a = pool.submit(() -> { start.await(); return bookingService.book(MARIA, slot, key); });
            Future<AppointmentView> b = pool.submit(() -> { start.await(); return bookingService.book(MARIA, slot, key); });

            start.countDown();   // ξεκινούν και τα δύο μαζί

            AppointmentView first = a.get(30, TimeUnit.SECONDS);
            AppointmentView second = b.get(30, TimeUnit.SECONDS);
            assertThat(second.id()).isEqualTo(first.id());
        } finally {
            pool.shutdownNow();
        }

        assertThat(appointmentsOfSlot(slot)).isEqualTo(1);
    }
}