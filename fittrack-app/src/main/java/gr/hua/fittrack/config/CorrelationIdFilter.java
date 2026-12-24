package gr.hua.fittrack.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

// Δίνει σε κάθε αίτημα ένα correlation ID (Α6).
// Το ID μπαίνει σε όλα τα logs του αιτήματος (MDC) και επιστρέφεται στην απάντηση.
// Τρέχει πρώτο από όλα τα φίλτρα, ώστε να το έχουν και τα 401/403 του Spring Security.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    // Δεχόμαστε ID από τον client μόνο αν είναι απλό (γράμματα, αριθμοί, -), για να μη γράφει ό,τι θέλει στα logs
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String id = request.getHeader(HEADER);
        if (id == null || !VALID_ID.matcher(id).matches()) {
            id = UUID.randomUUID().toString();
        }

        MDC.put(MDC_KEY, id);
        response.setHeader(HEADER, id);
        long start = System.currentTimeMillis();
        try {
            chain.doFilter(request, response);
        } finally {
            // Μία γραμμή ανά αίτημα: μέθοδος, διεύθυνση, κωδικός, χρόνος (count / errors / latency)
            long ms = System.currentTimeMillis() - start;
            log.info("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), response.getStatus(), ms);
            MDC.remove(MDC_KEY);
        }
    }
}