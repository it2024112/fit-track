package gr.hua.fittrack.adapter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Ελέγχει το cache του υπολοίπου (Α3) με ψεύτικο ρολόι: hit, λήξη (TTL), σβήσιμο, παλιά δεδομένα.
// Χωρίς Spring, χωρίς Docker.
class BalanceCacheTest {

    // Ρολόι που προχωράμε εμείς, ώστε να μην περιμένουμε πραγματικά 30 s
    static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-23T10:00:00Z");

        void advance(Duration d) { now = now.plus(d); }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private TestClock clock;
    private BalanceCache cache;
    private AtomicInteger remoteCalls;   // πόσες φορές θα γινόταν HTTP κλήση
    private int remoteBalance;           // τι "λέει" τώρα η Sessions Service
    private IntSupplier loader;

    @BeforeEach
    void setUp() {
        clock = new TestClock();
        cache = new BalanceCache(Duration.ofSeconds(30), clock);
        remoteCalls = new AtomicInteger();
        remoteBalance = 20;
        loader = () -> {
            remoteCalls.incrementAndGet();
            return remoteBalance;
        };
    }

    @Test
    void secondCallWithinTtlIsHitWithoutRemoteCall() {
        assertEquals(20, cache.get(4, loader));    // miss
        clock.advance(Duration.ofSeconds(10));
        assertEquals(20, cache.get(4, loader));    // hit

        assertEquals(1, remoteCalls.get());         // μόνο μία "HTTP κλήση"
        assertEquals(1, cache.hits());
        assertEquals(1, cache.misses());
    }

    @Test
    void withinTtlWeMaySeeAnOldBalance() {
        assertEquals(20, cache.get(4, loader));
        remoteBalance = 19;                          // άλλαξε στη Sessions Service (π.χ. από refund/άλλη κίνηση)
        clock.advance(Duration.ofSeconds(10));
        assertEquals(20, cache.get(4, loader));    // παλιό (stale) για έως 30 s: ο γνωστός κίνδυνος
    }

    @Test
    void afterTtlTheBalanceIsFetchedAgain() {
        assertEquals(20, cache.get(4, loader));
        remoteBalance = 19;
        clock.advance(Duration.ofSeconds(31));       // πέρασαν τα 30 s
        assertEquals(19, cache.get(4, loader));    // έληξε → νέα κλήση

        assertEquals(2, remoteCalls.get());
    }

    @Test
    void evictForcesNewCall() {
        assertEquals(20, cache.get(4, loader));
        remoteBalance = 19;
        cache.evict(4);                              // όπως μετά από χρέωση
        assertEquals(19, cache.get(4, loader));

        assertEquals(2, remoteCalls.get());
    }

    @Test
    void failedCallIsNotCached() {
        IntSupplier failing = () -> {
            remoteCalls.incrementAndGet();
            throw new IllegalStateException("η Sessions Service δεν απαντά");
        };
        assertThrows(IllegalStateException.class, () -> cache.get(4, failing));
        assertEquals(20, cache.get(4, loader));    // δεν κρατήθηκε τίποτα από την αποτυχία

        assertEquals(2, remoteCalls.get());
    }

    @Test
    void eachMemberHasItsOwnEntry() {
        cache.get(4, loader);
        cache.get(5, loader);

        assertEquals(2, remoteCalls.get());          // key = id μέλους
    }
}