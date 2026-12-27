package gr.hua.fittrack.service;

import gr.hua.fittrack.exception.BusinessError;
import gr.hua.fittrack.exception.BusinessRuleException;
import gr.hua.fittrack.port.SessionsPort;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

// Κοινή βάση για τα tests που χρειάζονται πραγματική PostgreSQL (κανόνες, ταυτόχρονες κρατήσεις, rollback).
// Τρέχουν πάνω στη fittrack-db του Docker (localhost:5432), σε ξεχωριστή βάση fittrack_test,
// ώστε να μην πειράζουν τα δεδομένα της εφαρμογής. Τη βάση τη φτιάχνουμε εδώ την πρώτη φορά
// και το Flyway βάζει τους πίνακες και τους demo χρήστες (V1, V2).
// Ο κωδικός της βάσης διαβάζεται από το .env, όπως στα live tests του Αντρέα.
// Αν δεν τρέχει το Docker ή δεν υπάρχει .env, τα tests παραλείπονται (δεν αποτυγχάνουν).
// Η Sessions Service αντικαθίσταται με mock, ώστε να ορίζουμε εμείς τι απαντά.
@SpringBootTest
abstract class DatabaseTestBase {

    static final String TEST_DB = "fittrack_test";

    static final String MARIA = "maria@fittrack.test";
    static final String GIORGOS = "giorgos@fittrack.test";
    static final String NIKOS = "nikos.trainer@fittrack.test";

    // Ώρες που φτιάχνουν μόνο τα tests: μέλλον στο 2099, παρελθόν στο 2001
    static final LocalDateTime FUTURE = LocalDateTime.of(2099, 1, 10, 9, 0);
    static final LocalDateTime PAST = LocalDateTime.of(2001, 1, 10, 9, 0);

    private static String dbUser;
    private static String dbPassword;

    @MockitoBean
    SessionsPort sessionsPort;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeAll
    static void prepareDatabase() {
        Map<String, String> env = readEnv();
        dbUser = env.get("FITTRACK_DB_USER");
        dbPassword = env.get("FITTRACK_DB_PASSWORD");
        Assumptions.assumeTrue(dbUser != null && dbPassword != null,
                "Λείπει το FITTRACK_DB_USER / FITTRACK_DB_PASSWORD από το .env");

        // Συνδεόμαστε στη βάση postgres και φτιάχνουμε τη fittrack_test, αν δεν υπάρχει
        DriverManager.setLoginTimeout(3);
        try (Connection c = DriverManager.getConnection("jdbc:postgresql://localhost:5432/postgres", dbUser, dbPassword);
             Statement st = c.createStatement()) {
            ResultSet rs = st.executeQuery("SELECT 1 FROM pg_database WHERE datname = '" + TEST_DB + "'");
            if (!rs.next()) {
                st.execute("CREATE DATABASE " + TEST_DB);
            }
        } catch (SQLException e) {
            Assumptions.abort("Η fittrack-db δεν απαντά στο localhost:5432 (τρέχει το docker compose;)");
        }
    }

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://localhost:5432/" + TEST_DB);
        registry.add("spring.datasource.username", () -> dbUser);
        registry.add("spring.datasource.password", () -> dbPassword);
        // Τιμές μόνο για να ξεκινήσει η εφαρμογή στο test (η Sessions Service είναι mock, το MinIO δεν χρησιμοποιείται)
        registry.add("fittrack.sessions.base-url", () -> "http://localhost:8081/api/v1");
        registry.add("fittrack.sessions.api-token", () -> "test");
        registry.add("fittrack.jwt.secret", () -> "test-secret-only-for-tests-0123456789abcdef");
        registry.add("fittrack.minio.endpoint", () -> "http://localhost:9000");
        registry.add("fittrack.minio.access-key", () -> "test");
        registry.add("fittrack.minio.secret-key", () -> "test-secret");
        // Να μην τρέξει το reconciliation job όσο τρέχουν τα tests
        registry.add("fittrack.reconciliation.interval", () -> "1h");
    }

    @BeforeEach
    void cleanTestData() {
        // Η fittrack_test είναι μόνο για tests, άρα σβήνουμε άφοβα τα ραντεβού
        // και τις ώρες που φτιάχνουν τα tests (2099 / 2001). Οι ώρες του seed μένουν.
        jdbc.update("DELETE FROM appointments");
        jdbc.update("DELETE FROM slots WHERE start_time >= '2090-01-01' OR start_time < '2010-01-01'");
        // Από προεπιλογή η Sessions Service απαντά ότι ο χρήστης έχει 20 συνεδρίες
        when(sessionsPort.getBalance(anyLong())).thenReturn(20);
    }

    // ---- Βοηθητικά για τα tests ----

    long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    // Νέα ώρα του Νίκου, απευθείας στη βάση (έτσι φτιάχνουμε και ώρα στο παρελθόν)
    long newSlot(LocalDateTime start, String status) {
        return jdbc.queryForObject(
                "INSERT INTO slots (trainer_id, start_time, status) VALUES (?, ?, ?) RETURNING id",
                Long.class, userId(NIKOS), Timestamp.valueOf(start), status);
    }

    // Νέο ραντεβού απευθείας στη βάση (για να στήσουμε την κατάσταση πριν το test)
    void newAppointment(String email, long slotId, String status) {
        jdbc.update("INSERT INTO appointments (user_id, slot_id, status) VALUES (?, ?, ?)",
                userId(email), slotId, status);
    }

    String slotStatus(long slotId) {
        return jdbc.queryForObject("SELECT status FROM slots WHERE id = ?", String.class, slotId);
    }

    int appointmentsOfSlot(long slotId) {
        return jdbc.queryForObject("SELECT count(*) FROM appointments WHERE slot_id = ?", Integer.class, slotId);
    }

    // Ελέγχει ότι πετάχτηκε BusinessRuleException με τον σωστό κωδικό
    static void assertRule(ThrowingCallable call, BusinessError expected) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(String.valueOf(e.getCode())).isEqualTo(expected.name()));
    }

    // Διαβάζει το .env της ρίζας του repo (τα tests τρέχουν από τον φάκελο fittrack-app)
    private static Map<String, String> readEnv() {
        Map<String, String> values = new HashMap<>();
        for (Path p : new Path[]{Path.of("../.env"), Path.of(".env")}) {
            if (Files.exists(p)) {
                try {
                    for (String line : Files.readAllLines(p)) {
                        line = line.trim();
                        if (line.isEmpty() || line.startsWith("#") || !line.contains("=")) {
                            continue;
                        }
                        int i = line.indexOf('=');
                        String value = line.substring(i + 1).trim().replaceAll("^\"|\"$", "");
                        values.put(line.substring(0, i).trim(), value);
                    }
                } catch (IOException e) {
                    Assumptions.abort("Δεν διαβάστηκε το .env");
                }
                return values;
            }
        }
        Assumptions.abort("Δεν βρέθηκε .env, τα tests παραλείπονται");
        return values;
    }
}