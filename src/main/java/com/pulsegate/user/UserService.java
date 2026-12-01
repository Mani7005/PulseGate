package com.pulsegate.user;

import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /** @return false if the email is already registered */
    @Transactional
    public boolean register(RegisterForm form) {
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            return false;
        }
        return users.insertIfAbsent(email, form.getFullName().trim(),
                passwordEncoder.encode(form.getPassword()), Role.USER.name()) == 1;
    }

    @Transactional
    public void createIfMissing(String email, String fullName, String rawPassword, Role role) {
        if (!users.existsByEmailIgnoreCase(email)) {
            users.insertIfAbsent(email, fullName, passwordEncoder.encode(rawPassword), role.name());
        }
    }

    public Optional<AppUser> find(String email) {
        return users.findByEmailIgnoreCase(email);
    }
}
