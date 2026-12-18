
package com.sample.sunshare.services;

import java.util.Map;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JWTService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JWTService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public Map<String, Object> register(User user) {
        if (user.getRole() == null
                || !user.getRole().equals("PROSUMER")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Public registration is only allowed for Prosumers");
        }

        User savedUser = createUser(
                user.getName(), user.getEmail(), user.getPasswordHash(), "PROSUMER");
        return Map.of(
                "message", "Registration successful",
                "userId", savedUser.getId(),
                "name", savedUser.getName(),
                "email", savedUser.getEmail(),
                "role", savedUser.getRole(),
                "token", jwtService.generateToken(savedUser)
        );
    }

    public Map<String, Object> createRoleAccount(
            String name, String email, String password, String role) {
        if (!"MEMBER".equals(role) && !"COORDINATOR".equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Only community member or coordinator accounts can be created here");
        }

        User savedUser = createUser(name, email, password, role);
        return Map.of(
                "message", role.equals("MEMBER")
                        ? "Community member account created"
                        : "Coordinator account created",
                "userId", savedUser.getId(),
                "name", savedUser.getName(),
                "email", savedUser.getEmail(),
                "role", savedUser.getRole()
        );
    }

    private User createUser(String name, String email, String password, String role) {
        if (name == null || name.isBlank()
                || email == null || email.isBlank()
                || password == null || password.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Name, email, and password are required");
        }
        if (name.trim().length() > 100 || email.trim().length() > 254
                || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || password.length() < 8 || password.length() > 100
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Check field lengths and use a password between 8 and 100 characters");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email already registered");
        }

        User user = new User();
        user.setName(name.trim());
        user.setEmail(normalizedEmail);
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode(password));
        return userRepository.save(user);
    }

    public Map<String, Object> login(String email, String password) {

        if (email == null || email.isBlank()
                || password == null || password.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Email and password are required");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return Map.of(
                "message", "Login successful",
                "userId", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "role", user.getRole(),
                "token", jwtService.generateToken(user)
        );
    }
}
