package com.sample.sunshare.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.dto.InstallationResponse;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.services.InstallationService;

@RestController
@RequestMapping("/api/installations")
public class InstallationController {

    private final InstallationService installationService;

    public InstallationController(InstallationService installationService) {
        this.installationService = installationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('PROSUMER')")
    public ResponseEntity<InstallationResponse> saveInstallation(
            @RequestBody Installation installation,
            @AuthenticationPrincipal Jwt jwt) {
        Installation saved = installationService.saveInstallation(
                installation, jwt.getClaim("userId"));
        return new ResponseEntity<>(InstallationResponse.from(saved), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<InstallationResponse>> getAllInstallations(
            @AuthenticationPrincipal Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        List<Installation> installations;
        if (roles.contains("COORDINATOR")) {
            installations = installationService.getAllInstallations();
        } else if (roles.contains("MEMBER")) {
            installations = installationService.getSharedInstallations();
        } else {
            installations = installationService.getInstallationsForUser(jwt.getClaim("userId"));
        }
        return ResponseEntity.ok(installations.stream().map(InstallationResponse::from).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<InstallationResponse> getInstallationById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        Installation installation = installationService.getInstallationById(id);
        if (installation == null) {
            return ResponseEntity.notFound().build();
        }

        Long userId = jwt.getClaim("userId");
        boolean coordinator = jwt.getClaimAsStringList("roles").contains("COORDINATOR");
        boolean participant = installation.getProsumer().getId().equals(userId)
                || installation.getMembers().stream()
                .anyMatch(user -> user.getId().equals(userId));
        boolean memberViewingShared = jwt.getClaimAsStringList("roles").contains("MEMBER")
                && Boolean.TRUE.equals(installation.getIsShared());
        if (!coordinator && !participant && !memberViewingShared) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(InstallationResponse.from(installation));
    }

    @PostMapping("/{installationId}/members/{userId}")
    @PreAuthorize("hasAnyRole('PROSUMER', 'COORDINATOR')")
    public ResponseEntity<String> addMember(
            @PathVariable Long installationId,
            @PathVariable Long userId,
            @AuthenticationPrincipal Jwt jwt) {
        boolean coordinator = jwt.getClaimAsStringList("roles").contains("COORDINATOR");
        installationService.addMember(
                installationId, userId, jwt.getClaim("userId"), coordinator);
        return ResponseEntity.ok("Member added successfully");
    }

    @DeleteMapping("/{installationId}/members/{userId}")
    @PreAuthorize("hasAnyRole('PROSUMER', 'COORDINATOR')")
    public ResponseEntity<Void> removeMember(
            @PathVariable Long installationId,
            @PathVariable Long userId,
            @AuthenticationPrincipal Jwt jwt) {
        boolean coordinator = jwt.getClaimAsStringList("roles").contains("COORDINATOR");
        installationService.removeMember(
                installationId, userId, jwt.getClaim("userId"), coordinator);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{installationId}/member-candidates")
    @PreAuthorize("hasAnyRole('PROSUMER', 'COORDINATOR')")
    public ResponseEntity<List<InstallationResponse.UserSummary>> findMemberCandidates(
            @PathVariable Long installationId,
            @RequestParam String query,
            @AuthenticationPrincipal Jwt jwt) {
        boolean coordinator = jwt.getClaimAsStringList("roles").contains("COORDINATOR");
        List<InstallationResponse.UserSummary> candidates = installationService
                .findMemberCandidates(installationId, query, jwt.getClaim("userId"), coordinator)
                .stream()
                .map(InstallationResponse.UserSummary::from)
                .toList();
        return ResponseEntity.ok(candidates);
    }

    @GetMapping("/{installationId}/members")
    public ResponseEntity<List<InstallationResponse.UserSummary>> getMembers(
            @PathVariable Long installationId,
            @AuthenticationPrincipal Jwt jwt) {
        Installation installation = installationService.getInstallationById(installationId);
        if (installation == null) {
            return ResponseEntity.notFound().build();
        }
        Long requesterId = jwt.getClaim("userId");
        boolean participant = installation.getProsumer().getId().equals(requesterId)
                || installation.getMembers().stream()
                .anyMatch(user -> user.getId().equals(requesterId));
        boolean coordinator = jwt.getClaimAsStringList("roles").contains("COORDINATOR");
        boolean memberViewingShared = jwt.getClaimAsStringList("roles").contains("MEMBER")
                && Boolean.TRUE.equals(installation.getIsShared());
        if (!participant && !coordinator && !memberViewingShared) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        java.util.ArrayList<InstallationResponse.UserSummary> members = new java.util.ArrayList<>();
        members.add(InstallationResponse.UserSummary.from(installation.getProsumer()));
        installation.getMembers().stream()
                .filter(user -> !user.getId().equals(installation.getProsumer().getId()))
                .map(InstallationResponse.UserSummary::from)
                .forEach(members::add);
        return ResponseEntity.ok(members);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('PROSUMER')")
    public ResponseEntity<InstallationResponse> updateInstallation(
            @PathVariable Long id,
            @RequestBody Installation installation,
            @AuthenticationPrincipal Jwt jwt) {
        Installation updated = installationService.updateInstallation(
                id, installation, jwt.getClaim("userId"));
        return ResponseEntity.ok(InstallationResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('PROSUMER')")
    public ResponseEntity<String> deleteInstallation(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        boolean deleted = installationService.deleteInstallation(
                id, jwt.getClaim("userId"));
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok("Installation deleted successfully");
    }
}
