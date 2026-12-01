package com.pulsegate.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Backing object for the registration form (a plain class so Thymeleaf can bind to it). */
public class RegisterForm {

    @NotBlank(message = "Enter your full name")
    @Size(max = 80, message = "Keep your name under 80 characters")
    private String fullName;

    @NotBlank(message = "Enter your email")
    @Email(message = "Enter a valid email, like name@example.com")
    @Size(max = 120, message = "Use an email address of at most 120 characters")
    private String email;

    @NotBlank(message = "Choose a password")
    @Size(min = 5, max = 72, message = "Use 5 to 72 characters")
    @Pattern(regexp = "\\A[!-~]+\\z", message = "Use letters, digits, or punctuation without spaces")
    private String password;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
