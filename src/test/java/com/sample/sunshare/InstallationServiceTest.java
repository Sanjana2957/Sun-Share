package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.InstallationRepository;
import com.sample.sunshare.repos.UserRepository;
import com.sample.sunshare.services.InstallationService;
import com.sample.sunshare.services.NotificationService;

class InstallationServiceTest {

    private InstallationRepository installationRepository;
    private UserRepository userRepository;
    private NotificationService notificationService;
    private InstallationService installationService;
    private Installation installation;

    @BeforeEach
    void setUp() {
        installationRepository = mock(InstallationRepository.class);
        userRepository = mock(UserRepository.class);
        notificationService = mock(NotificationService.class);
        installationService = new InstallationService(
                installationRepository, userRepository, notificationService);

        User owner = new User();
        owner.setId(1L);
        owner.setName("Owner");
        installation = new Installation();
        installation.setId(10L);
        installation.setInstallationName("Test installation");
        installation.setProsumer(owner);
        installation.setIsShared(true);
        installation.setMembers(new LinkedHashSet<>());
        when(installationRepository.findById(10L)).thenReturn(Optional.of(installation));
    }

    @Test
    void rejectsMembershipChangesByNonOwners() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> installationService.addMember(10L, 3L, 2L, false));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void rejectsOwnerAsDuplicateParticipant() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> installationService.addMember(10L, 1L, 1L, false));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void rejectsAddingAnExistingParticipant() {
        User member = new User();
        member.setId(3L);
        installation.getMembers().add(member);
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> installationService.addMember(10L, 3L, 1L, false));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void coordinatorCanAddAnyUserRoleAndNotifiesTheNewParticipant() {
        User member = new User();
        member.setId(3L);
        member.setRole("MEMBER");
        when(userRepository.findById(3L)).thenReturn(Optional.of(member));
        when(installationRepository.save(installation)).thenReturn(installation);

        installationService.addMember(10L, 3L, 99L, true);

        assertTrue(installation.getMembers().contains(member));
        assertEquals("MEMBER", member.getRole());
        verify(notificationService).sendNotification(
                member,
                "Added to a shared installation",
                "You were added to Test installation.");
    }
}
