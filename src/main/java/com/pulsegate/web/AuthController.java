package com.pulsegate.web;

import com.pulsegate.user.RegisterForm;
import com.pulsegate.user.UserService;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserService users;

    public AuthController(UserService users) {
        this.users = users;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult errors,
                           RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            return "register";
        }
        if (!users.register(form)) {
            errors.rejectValue("email", "taken", "An account with this email already exists. Log in instead.");
            return "register";
        }
        redirect.addAttribute("registered", "");
        redirect.addAttribute("email", form.getEmail().trim().toLowerCase(Locale.ROOT));
        return "redirect:/login";
    }
}
