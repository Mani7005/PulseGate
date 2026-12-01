package com.pulsegate.web;

import com.pulsegate.user.Role;
import com.pulsegate.user.UserService;
import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Makes the logged-in user available to every page template as ${currentUser}. */
@ControllerAdvice(basePackages = "com.pulsegate.web")
public class GlobalModelAdvice {

    private final UserService users;

    public GlobalModelAdvice(UserService users) {
        this.users = users;
    }

    @ModelAttribute("currentUser")
    public CurrentUser currentUser(Principal principal) {
        if (principal == null) {
            return null;
        }
        return users.find(principal.getName())
                .map(u -> new CurrentUser(u.getEmail(), u.getFullName(),
                        u.getFullName().split("\\s+")[0], u.getRole() == Role.ADMIN))
                .orElse(null);
    }
}
