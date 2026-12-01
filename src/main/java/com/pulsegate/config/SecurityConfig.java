package com.pulsegate.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        RequestMatcher apiRequests = request -> request.getRequestURI().startsWith("/api/");
        RequestMatcher engineLab = request -> request.getRequestURI().startsWith("/api/events");

        http
            .authorizeHttpRequests(auth -> auth
                // public pages: anyone can search trains before logging in
                .requestMatchers("/", "/trains", "/login", "/register", "/error",
                                 "/css/**", "/js/**", "/ws/**", "/actuator/health").permitAll()
                // engine benchmark API, used by loadtest/LoadTest.java
                .requestMatchers("/api/events/**").permitAll()
                .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", false)
                .permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/?loggedOut"))
            // APIs answer 401 instead of redirecting to the login page
            .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), apiRequests))
            // CSRF stays on for the app (the pages send the token); the benchmark API is exempt
            .csrf(csrf -> csrf.ignoringRequestMatchers(engineLab, request -> request.getRequestURI().startsWith("/ws")));

        return http.build();
    }
}
