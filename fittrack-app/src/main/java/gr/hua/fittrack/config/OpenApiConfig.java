package gr.hua.fittrack.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Τεκμηρίωση OpenAPI του REST API.
 * Σελίδα: /swagger-ui.html · Ορισμός (JSON): /v3/api-docs
 * Το κουμπί «Authorize» δέχεται το JWT από το POST /api/auth/token.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "FitTrack API",
                version = "v1",
                description = "REST API του FitTrack. Πάρτε token από το POST /api/auth/token "
                        + "και πατήστε «Authorize»."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
public class OpenApiConfig {
}
