package gr.hua.fittrack.service;

import gr.hua.fittrack.domain.Role;
import gr.hua.fittrack.domain.User;
import gr.hua.fittrack.exception.EmailAlreadyUsedException;
import gr.hua.fittrack.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /** Εγγραφή νέου Χρήστη (FR2). Ο ρόλος είναι πάντα USER· trainers υπάρχουν μόνο στο seed. */
    @Transactional
    public User register(String fullName, String email, String rawPassword) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        // Γρήγορος έλεγχος για φιλικό μήνυμα στη φόρμα
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyUsedException(normalizedEmail);
        }

        User user = new User(normalizedEmail,
                passwordEncoder.encode(rawPassword),   // αποθηκεύουμε μόνο hash
                fullName.trim(),
                Role.USER);
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Δύο ταυτόχρονες εγγραφές με το ίδιο email: τον τελικό λόγο τον έχει το UNIQUE της βάσης
            throw new EmailAlreadyUsedException(normalizedEmail);
        }
    }
}