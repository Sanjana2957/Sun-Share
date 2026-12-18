package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.UserRepository;
import com.sample.sunshare.services.AuthService;
import com.sample.sunshare.services.JWTService;

class AuthServiceRoleAccountTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        authService = new AuthService(userRepository, passwordEncoder, mock(JWTService.class));
    }

    @Test
    void createsOnlyTheRequestedRoleAndHashesTheInitialPassword() {
        when(userRepository.existsByEmail("new.member@example.test")).thenReturn(false);
        when(passwordEncoder.encode("initial-password")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(45L);
            return saved;
        });

        Map<String, Object> response = authService.createRoleAccount(
                "New Member", "New.Member@example.test", "initial-password", "MEMBER");

        assertEquals("MEMBER", response.get("role"));
        assertEquals("new.member@example.test", response.get("email"));
        assertFalse(response.containsKey("token"));
        verify(passwordEncoder).encode("initial-password");
    }

    @Test
    void refusesToCreateARoleOutsideTheSupportedAccountFlows() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> authService.createRoleAccount(
                        "A Prosumer", "prosumer@example.test", "initial-password", "PROSUMER"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }
}
