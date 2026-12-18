
package com.sample.sunshare.controllers;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;
import com.sample.sunshare.services.CommunityStatsService;
import com.sample.sunshare.services.InstallationService;

@RestController
@RequestMapping("/api/community-stats")
public class CommunityStatsController {

    private final CommunityStatsService communityStatsService;
    private final InstallationService installationService;

    public CommunityStatsController(
            CommunityStatsService communityStatsService,
            InstallationService installationService) {
        this.communityStatsService = communityStatsService;
        this.installationService = installationService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MEMBER', 'COORDINATOR')")
    public ResponseEntity<Map<String, Double>> getCommunityStats() {
        Map<String, Double> stats = Map.of(
                "totalEnergyGenerated", communityStatsService.getTotalEnergyGenerated(),
                "totalEnergyConsumed", communityStatsService.getTotalEnergyConsumed(),
                "energyDifference", communityStatsService.getEnergyDifference()
        );
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/installation/{installationId}")
    public ResponseEntity<Map<String, Double>> getInstallationStats(
            @PathVariable Long installationId,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = jwt.getClaim("userId");

        Installation installation =
                installationService.getInstallationById(installationId);

        if (installation == null) {
            return ResponseEntity.notFound().build();
        }

        boolean isCoordinator = jwt.getClaimAsStringList("roles")
                .contains("COORDINATOR");
        boolean isOwner =
                installation.getProsumer().getId().equals(userId);

        boolean isMember = installation.getMembers().stream()
                .anyMatch(user -> user.getId().equals(userId));
        boolean memberViewingShared = jwt.getClaimAsStringList("roles").contains("MEMBER")
                && Boolean.TRUE.equals(installation.getIsShared());

        if (!isOwner && !isMember && !isCoordinator && !memberViewingShared) {
            return ResponseEntity.status(403).build();
        }

        Map<String, Double> stats = Map.of(
                "totalEnergyGenerated",
                communityStatsService.getGeneratedEnergyByInstallation(installationId),
                "totalEnergyConsumed",
                communityStatsService.getConsumedEnergyByInstallation(installationId)
        );

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/installation/{installationId}/date-range")
    public ResponseEntity<Map<String, Double>> getInstallationStatsByDateRange(
            @PathVariable Long installationId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Jwt jwt) {
        if (startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest().build();
        }
        Installation installation =
                installationService.getInstallationById(installationId);
        if (installation == null) {
            return ResponseEntity.notFound().build();
        }

        Long userId = jwt.getClaim("userId");
        boolean coordinator = jwt.getClaimAsStringList("roles")
                .contains("COORDINATOR");
        boolean participant = installation.getProsumer().getId().equals(userId)
                || installation.getMembers().stream()
                .anyMatch(user -> user.getId().equals(userId));
        boolean memberViewingShared = jwt.getClaimAsStringList("roles").contains("MEMBER")
                && Boolean.TRUE.equals(installation.getIsShared());
        if (!participant && !coordinator && !memberViewingShared) {
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(Map.of(
                "totalEnergyGenerated",
                communityStatsService.getGeneratedEnergyByInstallationAndDateRange(
                        installationId, startDate, endDate),
                "totalEnergyConsumed",
                communityStatsService.getConsumedEnergyByInstallationAndDateRange(
                        installationId, startDate, endDate)));
    }

    @GetMapping("/date-range")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<Map<String, Double>> getStatsByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        if (startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest().build();
        }

        Map<String, Double> stats = Map.of(
                "totalEnergyGenerated",
                communityStatsService.getGeneratedEnergyByDateRange(startDate, endDate),
                "totalEnergyConsumed",
                communityStatsService.getConsumedEnergyByDateRange(startDate, endDate)
        );

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/history")
    public ResponseEntity<List<Map<String, Object>>> getDailyHistory(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long installationId,
            @AuthenticationPrincipal Jwt jwt) {
        if (startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest().build();
        }

        Long userId = jwt.getClaim("userId");
        boolean coordinator = jwt.getClaimAsStringList("roles")
                .contains("COORDINATOR");
        if (installationId == null && !coordinator) {
            return ResponseEntity.status(403).build();
        }
        if (installationId != null) {
            Installation installation =
                    installationService.getInstallationById(installationId);
            if (installation == null) {
                return ResponseEntity.notFound().build();
            }
            boolean participant = installation.getProsumer().getId().equals(userId)
                    || installation.getMembers().stream()
                    .anyMatch(user -> user.getId().equals(userId));
            boolean memberViewingShared = jwt.getClaimAsStringList("roles").contains("MEMBER")
                    && Boolean.TRUE.equals(installation.getIsShared());
            if (!participant && !coordinator && !memberViewingShared) {
                return ResponseEntity.status(403).build();
            }
        }

        return ResponseEntity.ok(communityStatsService.getDailyApprovedEnergy(
                startDate, endDate, installationId));
    }

    @GetMapping("/leaderboard")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<List<Map<String, Object>>> getInstallationLeaderboard() {
        return ResponseEntity.ok(communityStatsService.getInstallationLeaderboard());
    }
}
