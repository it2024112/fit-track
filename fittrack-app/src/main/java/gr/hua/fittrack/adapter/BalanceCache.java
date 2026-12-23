package gr.hua.fittrack.adapter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntSupplier;

// Cache για το εξωτερικό GET του υπολοίπου συνεδριών (Α3).
// - key: το id του μέλους
// - TTL: fittrack.sessions.balance-cache-ttl (30 s)
// - scope: στη μνήμη ΑΥΤΗΣ της εφαρμογής (με 2 instances, το καθένα έχει δικό του cache)
// Αν το υπόλοιπο είναι λίγο παλιό δεν πειράζει: τον τελικό έλεγχο τον κάνει πάντα
// η Sessions Service στη χρέωση (409 INSUFFICIENT_SESSIONS).
@Component
public class BalanceCache {

    private static final Logger log = LoggerFactory.getLogger(BalanceCache.class);

    private record Entry(int balance, Instant expiresAt) { }

    private final Map<Long, Entry> entries = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;
    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();

    @Autowired
    public BalanceCache(@Value("${fittrack.sessions.balance-cache-ttl}") Duration ttl) {
        this(ttl, Clock.systemUTC());
    }

    // Για τα tests: ρολόι που το προχωράμε εμείς, ώστε να μην περιμένουμε 30 s
    BalanceCache(Duration ttl, Clock clock) {
        this.ttl = ttl;
        this.clock = clock;
    }

    // Επιστρέφει το υπόλοιπο από τη μνήμη αν δεν έχει λήξει (hit),
    // αλλιώς το φέρνει με τον loader, δηλαδή με HTTP κλήση (miss), και το κρατά.
    // Αν ο loader αποτύχει, δεν κρατάμε τίποτα.
    public int get(long memberId, IntSupplier loader) {
        Instant now = clock.instant();
        Entry entry = entries.get(memberId);
        if (entry != null && now.isBefore(entry.expiresAt())) {
            log.info("Cache υπολοίπου: hit για το μέλος {} ({} συνεδρίες) · hits={}, misses={}",
                    memberId, entry.balance(), hits.incrementAndGet(), misses.get());
            return entry.balance();
        }
        log.info("Cache υπολοίπου: miss για το μέλος {}, κλήση στη Sessions Service · hits={}, misses={}",
                memberId, hits.get(), misses.incrementAndGet());
        int balance = loader.getAsInt();
        entries.put(memberId, new Entry(balance, now.plus(ttl)));
        return balance;
    }

    // Σβήνει το υπόλοιπο του μέλους (καλείται μετά από χρέωση, γιατί τότε ξέρουμε ότι άλλαξε)
    public void evict(long memberId) {
        if (entries.remove(memberId) != null) {
            log.info("Cache υπολοίπου: σβήστηκε το μέλος {} (έγινε προσπάθεια χρέωσης)", memberId);
        }
    }

    public long hits() {
        return hits.get();
    }

    public long misses() {
        return misses.get();
    }
}