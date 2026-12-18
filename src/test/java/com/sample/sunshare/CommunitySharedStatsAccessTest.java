package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;

import com.sample.sunshare.controllers.CommunityStatsController;
import com.sample.sunshare.controllers.InstallationController;
import com.sample.sunshare.dto.InstallationResponse;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;
import com.sample.sunshare.services.CommunityStatsService;
import com.sample.sunshare.services.InstallationService;

class CommunitySharedStatsAccessTest {

    private CommunityStatsService statsService;
    private InstallationService installationService;
    private CommunityStatsController controller;
    private InstallationController installationController;
    private Installation sharedInstallation;
    private Installation privateInstallation;

    @BeforeEach
    void setUp() {
        statsService = mock(CommunityStatsService.class);
        installationService = mock(InstallationService.class);
        controller = new CommunityStatsController(statsService, installationService);
        installationController = new InstallationController(installationService);

        User owner = new User();
        owner.setId(1L);
        owner.setName("Owner");
        owner.setRole("PROSUMER");
        sharedInstallation = installation(11L, owner, true);
        privateInstallation = installation(12L, owner, false);
        User participant = new User();
        participant.setId(2L);
        participant.setName("Participant");
        participant.setRole("MEMBER");
        sharedInstallation.getMembers().add(participant);
        when(installationService.getInstallationById(11L)).thenReturn(sharedInstallation);
        when(installationService.getInstallationById(12L)).thenReturn(privateInstallation);
        when(installationService.getSharedInstallations()).thenReturn(List.of(sharedInstallation));
        when(statsService.getGeneratedEnergyByInstallation(11L)).thenReturn(25.0);
        when(statsService.getConsumedEnergyByInstallation(11L)).thenReturn(8.0);
    }

    @Test
    void memberCanReadOnlyAggregateTotalsForSharedInstallations() {
        ResponseEntity<Map<String, Double>> response =
                controller.getInstallationStats(11L, memberJwt());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(Map.of("totalEnergyGenerated", 25.0, "totalEnergyConsumed", 8.0), response.getBody());
    }

    @Test
    void memberCannotReadPrivateInstallationTotals() {
        ResponseEntity<Map<String, Double>> response =
                controller.getInstallationStats(12L, memberJwt());

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void memberSharedInstallationListContainsOnlySharedDetailsAndNames() {
        ResponseEntity<List<InstallationResponse>> response =
                installationController.getAllInstallations(memberJwt());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().size());
        assertEquals("Owner", response.getBody().get(0).prosumer().name());
        assertEquals("Participant", response.getBody().get(0).members().get(0).name());
    }

    private static Installation installation(Long id, User owner, boolean shared) {
        Installation installation = new Installation();
        installation.setId(id);
        installation.setProsumer(owner);
        installation.setIsShared(shared);
        installation.setMembers(new LinkedHashSet<>());
        return installation;
    }

    private static Jwt memberJwt() {
        return Jwt.withTokenValue("test")
                .header("alg", "none")
                .claim("userId", 9L)
                .claim("roles", List.of("MEMBER"))
                .build();
    }
}
