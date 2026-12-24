package gr.hua.fittrack.security;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Security tests (Βήμα 5, Β).
 * Στέλνουν πραγματικά αιτήματα στην εφαρμογή που τρέχει στο Docker,
 * όπως κάνει και το SessionsHttpAdapterLiveTest. Αν η εφαρμογή δεν τρέχει,
 * τα tests παραλείπονται. Δεν αλλάζουν δεδομένα, μόνο διαβάζουν.
 * Η διεύθυνση αλλάζει με -Dfittrack.baseUrl=... (π.χ. όταν μπει ο Nginx).
 */
class SecurityLiveTest {

    private static final String BASE = System.getProperty("fittrack.baseUrl", "http://localhost:8080");
    private static final String PASSWORD = "demo1234";

    // ένα JWT έχει τρία κομμάτια χωρισμένα με τελεία και ξεκινά με eyJ
    private static final Pattern JWT = Pattern.compile("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");
    // το κρυφό πεδίο _csrf που βάζει το Thymeleaf στη φόρμα login
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");

    @BeforeAll
    static void appMustBeRunning() {
        boolean up;
        try {
            up = send(newClient(), get("/actuator/health").build()).statusCode() == 200;
        } catch (Exception e) {
            up = false;
        }
        Assumptions.assumeTrue(up, "Η εφαρμογή δεν τρέχει στο " + BASE + ", τα tests παραλείπονται");
    }

    // ---------- API (JWT) ----------

    @Test
    @DisplayName("1. API χωρίς token -> 401")
    void apiWithoutToken() throws Exception {
        var res = send(newClient(), get("/api/appointments").build());
        assertEquals(401, res.statusCode());
    }

    @Test
    @DisplayName("2. API με ψεύτικο token -> 401")
    void apiWithFakeToken() throws Exception {
        var res = send(newClient(), get("/api/appointments")
                .header("Authorization", "Bearer abc.def.ghi").build());
        assertEquals(401, res.statusCode());
    }

    @Test
    @DisplayName("3. Login API με λάθος κωδικό -> 401")
    void apiLoginWrongPassword() throws Exception {
        var res = send(newClient(), postJson("/api/auth/token",
                "{\"email\":\"maria@fittrack.test\",\"password\":\"lathos\"}").build());
        assertEquals(401, res.statusCode());
    }

    @Test
    @DisplayName("4. Login API σωστό -> token -> 200")
    void apiWithValidToken() throws Exception {
        String token = apiToken("maria@fittrack.test");
        var res = send(newClient(), get("/api/appointments")
                .header("Authorization", "Bearer " + token).build());
        assertEquals(200, res.statusCode());
    }

    @Test
    @DisplayName("7. Trainer βλέπει πρόοδο χρήστη που δεν είναι δικός του -> 404 (R9)")
    void trainerForeignProgress() throws Exception {
        String token = apiToken("nikos.trainer@fittrack.test");
        // id 5 = Γιώργος, δεν έχει ραντεβού με τον Νίκο
        var res = send(newClient(), get("/api/progress/users/5")
                .header("Authorization", "Bearer " + token).build());
        assertEquals(404, res.statusCode());
    }

    @Test
    @DisplayName("8. Χρήστης κατεβάζει πλάνο άλλου χρήστη -> 404 (R9)")
    void userForeignPlan() throws Exception {
        String token = apiToken("giorgos@fittrack.test");
        // το πλάνο 1 είναι της Μαρίας
        var res = send(newClient(), get("/api/plans/1/download")
                .header("Authorization", "Bearer " + token).build());
        assertEquals(404, res.statusCode());
    }

    @Test
    @DisplayName("9. Πρόοδος με κενά πεδία -> 400")
    void emptyProgress() throws Exception {
        String token = apiToken("maria@fittrack.test");
        var res = send(newClient(), postJson("/api/progress", "{}")
                .header("Authorization", "Bearer " + token).build());
        assertEquals(400, res.statusCode());
    }

    // ---------- Σελίδες (session + φόρμα login) ----------

    @Test
    @DisplayName("5. Trainer ανοίγει σελίδα χρήστη -> 403")
    void trainerOnUserPage() throws Exception {
        HttpClient nikos = pageLogin("nikos.trainer@fittrack.test");
        var res = send(nikos, get("/user/plans").build());
        assertEquals(403, res.statusCode());
    }

    @Test
    @DisplayName("6. Σελίδα χρήστη χωρίς login -> 302 στο /login")
    void userPageWithoutLogin() throws Exception {
        var res = send(newClient(), get("/user/plans").build());
        assertEquals(302, res.statusCode());
        assertTrue(res.headers().firstValue("Location").orElse("").contains("/login"));
    }

    @Test
    @DisplayName("10. Μετρικές χωρίς login -> 302 στο /login")
    void metricsWithoutLogin() throws Exception {
        var res = send(newClient(), get("/actuator/metrics").build());
        assertEquals(302, res.statusCode());
        assertTrue(res.headers().firstValue("Location").orElse("").contains("/login"));
    }

    // ---------- βοηθητικά ----------

    // κάθε client έχει δικά του cookies (σαν ξεχωριστός browser) και δεν ακολουθεί redirect,
    // ώστε να βλέπουμε το 302
    private static HttpClient newClient() {
        return HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    private static HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
    }

    private static HttpRequest.Builder postJson(String path, String json) {
        return HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
    }

    private static HttpResponse<String> send(HttpClient client, HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    // login στο API και επιστροφή του JWT
    private static String apiToken(String email) throws Exception {
        var res = send(newClient(), postJson("/api/auth/token",
                "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").build());
        assertEquals(200, res.statusCode(), "login API για " + email);
        Matcher m = JWT.matcher(res.body());
        assertTrue(m.find(), "δεν βρέθηκε token στην απάντηση");
        return m.group();
    }

    // login με τη φόρμα, όπως ο browser: παίρνουμε το _csrf από τη σελίδα και το στέλνουμε πίσω
    private static HttpClient pageLogin(String email) throws Exception {
        HttpClient client = newClient();
        String html = send(client, get("/login").build()).body();
        Matcher m = CSRF.matcher(html);
        assertTrue(m.find(), "δεν βρέθηκε _csrf στη σελίδα login");

        // το πεδίο του email στη φόρμα λέγεται είτε email είτε username
        String userField = html.contains("name=\"email\"") ? "email" : "username";
        String form = userField + "=" + enc(email)
                + "&password=" + enc(PASSWORD)
                + "&_csrf=" + enc(m.group(1));

        var res = send(client, HttpRequest.newBuilder(URI.create(BASE + "/login"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build());
        assertEquals(302, res.statusCode());
        assertFalse(res.headers().firstValue("Location").orElse("").contains("error"),
                "το login με τη φόρμα απέτυχε");
        return client;
    }
}