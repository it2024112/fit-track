package gr.hua.fittrack.dto;

/** Απάντηση του POST /api/auth/token. */
public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
}
