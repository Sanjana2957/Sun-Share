package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.dto.ProfileUpdateRequest;
import com.sample.sunshare.dto.ProfileUpdateResponse;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.UserRepository;
import com.sample.sunshare.services.JWTService;
import com.sample.sunshare.services.ProfileService;

class ProfileServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JWTService jwtService;
    private ProfileService profileService;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JWTService.class);
        profileService = new ProfileService(userRepository, passwordEncoder, jwtService);

        user = new User();
        user.setId(8L);
        user.setName("Community Member");
        user.setEmail("member@example.test");
        user.setRole("MEMBER");
        user.setPasswordHash("old-hash");
        when(userRepository.findById(8L)).thenReturn(Optional.of(user));
    }

    @Test
    void updatesOnlyTheAuthenticatedUsersProfileAndRefreshesItsToken() {
        when(passwordEncoder.matches("current-password", "old-hash")).thenReturn(true);
        when(userRepository.findByEmail("updated@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("replacement-password")).thenReturn("new-hash");
        when(userRepository.save(user)).thenReturn(user);
        when(jwtService.generateToken(user)).thenReturn("new-token");

        ProfileUpdateResponse result = profileService.updateProfile(
                8L,
                new ProfileUpdateRequest(
                        "Updated Member",
                        "Updated@example.test",
                        "current-password",
                        "replacement-password"));

        assertEquals("updated@example.test", result.email());
        assertEquals("MEMBER", result.role());
        assertEquals("new-token", result.token());
        assertEquals("new-hash", user.getPasswordHash());
        verify(userRepository).save(user);
    }

    @Test
    void rejectsProfileUpdatesWithoutTheCorrectCurrentPassword() {
        when(passwordEncoder.matches("wrong-password", "old-hash")).thenReturn(false);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> profileService.updateProfile(
                        8L,
                        new ProfileUpdateRequest(
                                "Updated Member",
                                "updated@example.test",
                                "wrong-password",
                                null)));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
    }
}
