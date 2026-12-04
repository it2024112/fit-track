package gr.hua.fittrack.service;

import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Λέει στο Spring Security πού να βρει τους χρήστες: στον πίνακα users, με το email. */
@Service
public class FitTrackUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public FitTrackUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(normalized)
                .orElseThrow(() -> new UsernameNotFoundException("Δεν βρέθηκε χρήστης"));

        // Μετατρέπουμε το δικό μας User στη μορφή που καταλαβαίνει το Spring
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPasswordHash())     // το hash BCrypt από τη βάση
                .roles(user.getRole().name())         // "USER" -> ROLE_USER
                .build();
    }
}
