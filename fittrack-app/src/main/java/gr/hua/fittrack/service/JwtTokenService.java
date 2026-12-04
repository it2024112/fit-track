package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.TokenResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Φτιάχνει υπογεγραμμένο JWT για χρήστη που έκανε σωστό login. */
@Service
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final long expirationMinutes;

    public JwtTokenService(JwtEncoder encoder,
                           @Value("${fittrack.jwt.expiration-minutes}") long expirationMinutes) {
        this.encoder = encoder;
        this.expirationMinutes = expirationMinutes;
    }

    public TokenResponse issue(Authentication auth) {
        Instant now = Instant.now();

        // "ROLE_USER" -> "USER" (στο token γράφουμε τον ρόλο χωρίς πρόθεμα)
        String role = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .findFirst()
                .orElseThrow();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("fittrack")
                .issuedAt(now)
                .expiresAt(now.plus(expirationMinutes, ChronoUnit.MINUTES))
                .subject(auth.getName())        // το email
                .claim("role", role)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        return new TokenResponse(token, "Bearer", expirationMinutes * 60);
    }
}