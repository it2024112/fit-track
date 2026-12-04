package gr.hua.sessions.config;

import org.springframework.core.annotation.Order;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;

// Ελέγχει το token σε κάθε αίτημα (M4), πριν φτάσει στους controllers.
// /api/v1/** → SESSIONS_API_TOKEN · /admin/** → SESSIONS_ADMIN_TOKEN · τα υπόλοιπα (health) ελεύθερα

@Order(1)
@Component
public class TokenFilter extends OncePerRequestFilter {

    private final String apiToken;
    private final String adminToken;

    public TokenFilter(@Value("${sessions.api-token}") String apiToken,
                       @Value("${sessions.admin-token}") String adminToken) {
        this.apiToken = apiToken;
        this.adminToken = adminToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();

        String expected = null;
        if (path.startsWith("/api/v1/")) {
            expected = apiToken;
        } else if (path.startsWith("/admin/")) {
            expected = adminToken;
        }

        if (expected != null && !hasValidToken(request, expected)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                    "{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid token\",\"timestamp\":\""
                            + Instant.now() + "\"}");
            return;   // δεν συνεχίζει προς τον controller
        }

        chain.doFilter(request, response);
    }

    private boolean hasValidToken(HttpServletRequest request, String expected) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return false;
        }
        String given = header.substring("Bearer ".length());
        // Σύγκριση σε σταθερό χρόνο, ώστε ο χρόνος απάντησης να μη «μαρτυρά» πόσα γράμματα ήταν σωστά
        return MessageDigest.isEqual(
                given.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }
}