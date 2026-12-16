package gr.hua.fittrack.web;

import gr.hua.fittrack.dto.RegisterForm;
import gr.hua.fittrack.exception.EmailAlreadyUsedException;
import gr.hua.fittrack.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import gr.hua.fittrack.service.TrainerService;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PublicPagesController {

    private final UserService userService;
    private final TrainerService trainerService;

    public PublicPagesController(UserService userService, TrainerService trainerService) {
        this.userService = userService;
        this.trainerService = trainerService;
    }

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        // Όταν ο επισκέπτης δεν έχει κάνει login, το auth είναι null ή «ανώνυμο»
        boolean loggedIn = auth != null
                && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken);
        model.addAttribute("loggedIn", loggedIn);
        model.addAttribute("username", loggedIn ? auth.getName() : null);
        boolean isTrainer = loggedIn && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TRAINER"));
        model.addAttribute("isTrainer", isTrainer);
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Αναζήτηση trainers  */
    @GetMapping("/trainers")
    public String trainers(@RequestParam(required = false) String specialty, Model model) {
        model.addAttribute("specialty", specialty);
        model.addAttribute("trainers", trainerService.search(specialty));
        return "trainers";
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
                           BindingResult result) {
        // Έλεγχος που δεν γίνεται με annotation: οι δύο κωδικοί πρέπει να ταιριάζουν
        if (form.getPassword() != null
                && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Οι κωδικοί δεν ταιριάζουν");
        }
        if (result.hasErrors()) {
            return "register";
        }

        try {
            userService.register(form.getFullName(), form.getEmail(), form.getPassword());
        } catch (EmailAlreadyUsedException e) {
            result.rejectValue("email", "taken", "Υπάρχει ήδη λογαριασμός με αυτό το email");
            return "register";
        }

        // Επιτυχία: πάμε στο login με πράσινο μήνυμα
        return "redirect:/login?registered";
    }
}