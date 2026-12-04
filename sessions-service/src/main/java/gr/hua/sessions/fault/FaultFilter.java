package gr.hua.sessions.fault;

import java.nio.charset.StandardCharsets;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

// «Χαλάει» επίτηδες τις απαντήσεις του /api/v1/** σύμφωνα με το FaultSettings.
// Τρέχει ΜΕΤΑ το TokenFilter (Order 2), ώστε ο έλεγχος token να γίνεται πάντα κανονικά.
@Component
@Order(2)
public class FaultFilter extends OncePerRequestFilter {

    private final FaultSettings settings;

    public FaultFilter(FaultSettings settings) {
        this.settings = settings;
    }

    // Οι βλάβες αφορούν μόνο το API, όχι το /admin και το /actuator/health
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        FaultConfig fault = settings.get();

        // 5xx: απαντάμε αμέσως, ΧΩΡΙΣ να εκτελεστεί η πράξη (άρα το retry είναι ασφαλές)
        if (fault.errorRate() > 0 && ThreadLocalRandom.current().nextDouble() < fault.errorRate()) {
            response.setStatus(fault.statusOrDefault());
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                    "{\"error\":\"SIMULATED_FAULT\",\"message\":\"Simulated failure (admin/faults)\",\"timestamp\":\""
                            + Instant.now() + "\"}");
            return;
        }

        // Καμία άλλη βλάβη: κανονική λειτουργία
        if (fault.delayMs() == 0 && !fault.malformedResponse()) {
            chain.doFilter(request, response);
            return;
        }

        // Καθυστέρηση / χαλασμένη απάντηση: η πράξη ΓΙΝΕΤΑΙ κανονικά,
        // αλλά «κρατάμε» την απάντηση στη μνήμη πριν τη στείλουμε
        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, wrapper);

        if (fault.delayMs() > 0) {
            try {
                Thread.sleep(fault.delayMs());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        if (fault.malformedResponse()) {
            // Πετάμε τη σωστή απάντηση και στέλνουμε μισό, μη έγκυρο JSON
            response.setContentType("application/json");
            response.getOutputStream().write("{\"chargeId\": \"ch_".getBytes(StandardCharsets.UTF_8));
        } else {
            wrapper.copyBodyToResponse();   // στέλνουμε την κανονική απάντηση, απλώς αργά
        }
    }
}