package gr.hua.sessions.api;

import java.time.Instant;

// Η μορφή όλων των σφαλμάτων, όπως στο contract
public record ApiError(String error, String message, String timestamp) {

    public static ApiError of(String error, String message) {
        return new ApiError(error, message, Instant.now().toString());
    }
}