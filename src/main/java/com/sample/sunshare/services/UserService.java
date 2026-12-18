
package com.sample.sunshare.services;

import java.util.*;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User saveUser(User user) {
        if (user == null || !"COORDINATOR".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "This endpoint can only create coordinator accounts");
        }
        validateCoordinatorAccount(user, true);
        if (userRepository.existsByEmail(user.getEmail().trim().toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        user.setName(user.getName().trim());
        user.setEmail(user.getEmail().trim().toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        return userRepository.save(user);
    }
    
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }
    
    public User getUserById(Long id) {
        return userRepository.findById(id).orElse(null);
    }
    
    public User updateUser(Long id, User updatedUser) {
        User existingUser = userRepository.findById(id).orElse(null);

        if (existingUser == null) {
            return null;
        }
        if (!"COORDINATOR".equals(existingUser.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Coordinator accounts can only manage other coordinator accounts");
        }
        if (updatedUser == null
                || (updatedUser.getRole() != null
                        && !"COORDINATOR".equals(updatedUser.getRole()))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "A coordinator account cannot be changed to another role");
        }
        validateCoordinatorAccount(updatedUser, false);
        String email = updatedUser.getEmail().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmail(email)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "Email already registered");
                });

        existingUser.setName(updatedUser.getName().trim());
        existingUser.setEmail(email);
        if (updatedUser.getPasswordHash() != null
                && !updatedUser.getPasswordHash().isBlank()) {
            existingUser.setPasswordHash(passwordEncoder.encode(updatedUser.getPasswordHash()));
        }

        return userRepository.save(existingUser);
    }
    
    public boolean deleteUser(Long id) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return false;
        }
        if (!"COORDINATOR".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Coordinator accounts can only manage other coordinator accounts");
        }

        userRepository.delete(user);
        return true;
    }

    private void validateCoordinatorAccount(User user, boolean requirePassword) {
        if (user == null || user.getName() == null || user.getName().isBlank()
                || user.getEmail() == null || user.getEmail().isBlank()
                || (requirePassword && (user.getPasswordHash() == null
                        || user.getPasswordHash().length() < 8
                        || user.getPasswordHash().length() > 100
                        || user.getPasswordHash().getBytes(StandardCharsets.UTF_8).length > 72))
                || (!requirePassword && user.getPasswordHash() != null
                        && !user.getPasswordHash().isBlank()
                        && (user.getPasswordHash().length() < 8
                                || user.getPasswordHash().length() > 100
                                || user.getPasswordHash().getBytes(StandardCharsets.UTF_8).length > 72))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Valid name, email and a password of 8 to 100 characters are required");
        }
    }
}
