package gr.hua.fittrack.web;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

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
}