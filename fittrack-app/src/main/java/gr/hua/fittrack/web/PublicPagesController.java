package gr.hua.fittrack.web;

import gr.hua.fittrack.dto.RegisterForm;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class PublicPagesController {

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        // Όταν ο επισκέπτης δεν έχει κάνει login, το auth είναι null ή «ανώνυμο»
        boolean loggedIn = auth != null
                && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken);
        model.addAttribute("loggedIn", loggedIn);
        model.addAttribute("username", loggedIn ? auth.getName() : null);
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Δείχνει την άδεια φόρμα εγγραφής. */
    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    /** Δέχεται τη φόρμα εγγραφής. */
    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form,
                           BindingResult result,
                           Model model) {
        // Έλεγχος που δεν γίνεται με annotation: οι δύο κωδικοί πρέπει να ταιριάζουν
        if (form.getPassword() != null
                && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Οι κωδικοί δεν ταιριάζουν");
        }

        // Αν υπάρχει έστω ένα σφάλμα, ξαναδείχνουμε τη φόρμα με τα μηνύματα
        if (result.hasErrors()) {
            return "register";
        }

        // ΠΡΟΣΩΡΙΝΟ: η αποθήκευση στη βάση (UserService.register) μπαίνει
        // μόλις γίνει merge το User / UserRepository του Χρίστου.
        model.addAttribute("validOnly", true);
        return "register";
    }
}