package gr.hua.fittrack.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * ΠΡΟΣΩΡΙΝΟ (Βήμα 1): αφήνει ανοιχτό μόνο το health check.
 * Στο Βήμα 2 ο Μαρίνος το αντικαθιστά με τις δύο αλυσίδες (session για σελίδες, JWT για /api/**).
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health").permitAll()
                .anyRequest().authenticated())
            .formLogin(Customizer.withDefaults());
        return http.build();
    }
}
