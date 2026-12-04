package gr.hua.fittrack.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;

@Configuration
public class SecurityConfig {

    /** Κωδικοί σε BCrypt (ίδιο με το seed του Χρίστου). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Ο «ελεγκτής» email/κωδικού· τον χρησιμοποιεί το POST /api/auth/token. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /** Αλυσίδα 1: REST API. Stateless, κάθε αίτημα φέρνει JWT. */
    @Bean
    @Order(1)
    public SecurityFilterChain apiChain(HttpSecurity http,
                                        JwtAuthenticationConverter jwtConverter) throws Exception {
        http
                .securityMatcher("/api/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/token").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/trainers/**").permitAll()
                        .anyRequest().authenticated())
                // Χωρίς session: ο server δεν «θυμάται» τον client
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Το CSRF προστατεύει cookies· εδώ δεν υπάρχουν cookies, άρα κλειστό
                .csrf(csrf -> csrf.disable())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)));
        return http.build();
    }

    /** Αλυσίδα 2: σελίδες Thymeleaf. Session cookie + φόρμα login. */
    @Bean
    @Order(2)
    public SecurityFilterChain webChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/trainers/**", "/register", "/login", "/error",
                                "/css/**", "/js/**", "/images/**",
                                "/actuator/health/**",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/user/**").hasRole("USER")
                        .requestMatchers("/trainer/**").hasRole("TRAINER")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")              // δική μας σελίδα
                        .usernameParameter("email")       // το πεδίο της φόρμας λέγεται email
                        .defaultSuccessUrl("/", false)
                        .permitAll())
                .logout(logout -> logout
                        .logoutSuccessUrl("/?logout")
                        .permitAll());
        return http.build();
    }
}
