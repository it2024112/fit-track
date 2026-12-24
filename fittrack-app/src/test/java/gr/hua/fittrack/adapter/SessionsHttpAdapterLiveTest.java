package gr.hua.fittrack.adapter;

import gr.hua.fittrack.config.SessionsClientConfig;
import gr.hua.fittrack.config.SessionsProperties;
import gr.hua.fittrack.exception.AlreadyRefundedException;
import gr.hua.fittrack.exception.ChargeNotFoundException;
import gr.hua.fittrack.exception.InsufficientSessionsException;
import gr.hua.fittrack.exception.SessionsOutcomeUnknownException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.port.ChargeResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Δοκιμή του SessionsHttpAdapter απέναντι στην ΠΡΑΓΜΑΤΙΚΗ Sessions Service.
// Χρειάζεται: docker compose up (υπηρεσία στο localhost:8081) και το .env στον φάκελο fit-track.
// Αν η υπηρεσία δεν τρέχει, τα tests παραλείπονται (skipped) αντί να αποτύχουν.
// Οι βλάβες ρυθμίζονται με το /admin/faults της υπηρεσίας.
class SessionsHttpAdapterLiveTest {

    private static final String BASE = "http://localhost:8081";

    private static Map<String, String> env;
    private static SessionsHttpAdapter adapter;
    private static RestClient admin;

    @BeforeAll
    static void setUp() throws Exception {
        env = readEnv();
        Assumptions.assumeTrue(env.containsKey("SESSIONS_API_TOKEN"), "Δεν βρέθηκε το .env");
        Assumptions.assumeTrue(isUp(), "Η Sessions Service δεν τρέχει στο localhost:8081");

        // Ίδιες τιμές με το application.yml
        SessionsProperties props = new SessionsProperties(
                BASE + "/api/v1", env.get("SESSIONS_API_TOKEN"),
                Duration.ofSeconds(1), Duration.ofSeconds(2), 3, Duration.ofMillis(300));

        adapter = new SessionsHttpAdapter(
                new SessionsClientConfig().sessionsRestClient(props), new BoundedRetry(props),
                new BalanceCache(Duration.ofSeconds(30)));

        admin = RestClient.builder()
                .baseUrl(BASE + "/admin/faults")
                .defaultHeader("Authorization", "Bearer " + env.get("SESSIONS_ADMIN_TOKEN"))
                .build();
    }

    // Μετά από κάθε test: πίσω στην κανονική λειτουργία
    @AfterEach
    void clearFaults() {
        if (admin != null) {
            admin.delete().retrieve().toBodilessEntity();
        }
    }

    @Test
    void newMemberHas20Sessions() {
        assertEquals(20, adapter.getBalance(newMember()));
    }
    // Α3: το 2ο getBalance έρχεται από το cache, χωρίς HTTP κλήση.
    // Απόδειξη: βάζουμε καθυστέρηση 5 s στη Sessions Service· αν γινόταν κλήση, θα περιμέναμε ~7 s.
    @Test
    void secondBalanceComesFromCacheWithoutHttpCall() {
        long member = newMember();
        assertEquals(20, adapter.getBalance(member));      // miss: κλήση στη Sessions Service

        setFault("{\"delayMs\":5000}");
        long start = System.nanoTime();
        assertEquals(20, adapter.getBalance(member));      // hit: από τη μνήμη
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(ms < 500, "το 2ο getBalance πήρε " + ms + " ms, άρα έγινε HTTP κλήση");
    }

    // Α3: μετά από χρέωση το cache του μέλους σβήνεται, οπότε βλέπουμε το νέο υπόλοιπο (19, όχι το παλιό 20)
    @Test
    void chargeClearsTheCachedBalance() {
        long member = newMember();
        assertEquals(20, adapter.getBalance(member));      // μπαίνει στο cache
        adapter.charge(member, 5001, newKey());
        assertEquals(19, adapter.getBalance(member));      // νέα κλήση, όχι το 20 από το cache
    }

    @Test
    void chargeIsIdempotentAndCanBeFoundAndRefunded() {
        long member = newMember();
        String key = newKey();

        ChargeResult first = adapter.charge(member, 1001, key);
        assertEquals(19, first.remainingSessions());

        ChargeResult again = adapter.charge(member, 1001, key);       // ίδιο κλειδί
        assertEquals(first.chargeId(), again.chargeId());             // η ίδια χρέωση
        assertEquals(19, adapter.getBalance(member));                 // ΔΕΝ χρεώθηκε δεύτερη φορά

        assertTrue(adapter.findCharge(key).isPresent());
        assertTrue(adapter.findCharge(newKey()).isEmpty());            // 404 → κενό

        assertEquals(20, adapter.refund(first.chargeId(), newKey()).remainingSessions());
        assertThrows(AlreadyRefundedException.class, () -> adapter.refund(first.chargeId(), newKey()));
        assertThrows(ChargeNotFoundException.class, () -> adapter.refund("ch_den_yparxei", newKey()));
    }

    @Test
    void noSessionsLeftIsRejectedWithoutRetry() {
        long member = newMember();
        for (int i = 1; i <= 20; i++) {
            adapter.charge(member, i, newKey());
        }
        assertThrows(InsufficientSessionsException.class, () -> adapter.charge(member, 21, newKey()));
    }

    @Test
    void slowServiceGivesUnknownOutcomeButChargesOnlyOnce() {
        long member = newMember();
        String key = newKey();

        setFault("{\"delayMs\":5000}");      // κάθε απάντηση αργεί 5 s > read timeout 2 s
        assertThrows(SessionsOutcomeUnknownException.class, () -> adapter.charge(member, 2001, key));
        clearFaults();

        assertTrue(adapter.findCharge(key).isPresent(), "η χρέωση έγινε, παρόλο που κάναμε timeout");
        assertEquals(19, adapter.getBalance(member), "3 προσπάθειες με το ίδιο κλειδί = μία χρέωση");
    }

    @Test
    void serverErrorMeansNothingHappened() {
        long member = newMember();
        String key = newKey();

        setFault("{\"errorRate\":1.0,\"errorStatus\":503}");
        assertThrows(SessionsUnavailableException.class, () -> adapter.getBalance(member));
        assertThrows(SessionsOutcomeUnknownException.class, () -> adapter.charge(member, 3001, key));
        clearFaults();

        assertTrue(adapter.findCharge(key).isEmpty(), "στο 5xx η χρέωση δεν έγινε");
    }

    @Test
    void malformedResponseGivesUnknownOutcome() {
        long member = newMember();
        String key = newKey();

        setFault("{\"malformedResponse\":true}");
        assertThrows(SessionsOutcomeUnknownException.class, () -> adapter.charge(member, 4001, key));
        clearFaults();

        assertTrue(adapter.findCharge(key).isPresent(), "η χρέωση έγινε, απλώς η απάντηση χάλασε");
    }

    // --- βοηθητικά ---

    private static void setFault(String json) {
        admin.post().contentType(MediaType.APPLICATION_JSON).body(json).retrieve().toBodilessEntity();
    }

    // Νέο μέλος σε κάθε test, ώστε τα tests να μην επηρεάζουν το ένα το άλλο
    private static long newMember() {
        return ThreadLocalRandom.current().nextLong(100_000, 1_000_000_000);
    }

    private static String newKey() {
        return "test-" + UUID.randomUUID();
    }

    private static boolean isUp() {
        try {
            RestClient.create().get().uri(BASE + "/actuator/health").retrieve().toBodilessEntity();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // Διαβάζει το .env (από τον φάκελο fit-track), για να μη γράψουμε tokens στον κώδικα
    private static Map<String, String> readEnv() throws Exception {
        Map<String, String> values = new HashMap<>();
        for (Path p : List.of(Path.of("../.env"), Path.of(".env"))) {
            if (Files.exists(p)) {
                for (String line : Files.readAllLines(p)) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#") && line.contains("=")) {
                        values.put(line.substring(0, line.indexOf('=')).trim(),
                                line.substring(line.indexOf('=') + 1).trim());
                    }
                }
                break;
            }
        }
        return values;
    }
}