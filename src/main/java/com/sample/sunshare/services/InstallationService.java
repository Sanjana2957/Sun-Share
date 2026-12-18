package com.sample.sunshare.services;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.InstallationRepository;
import com.sample.sunshare.repos.UserRepository;

@Service
public class InstallationService {

    private final InstallationRepository installationRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public InstallationService(
            InstallationRepository installationRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.installationRepository = installationRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Installation saveInstallation(Installation installation, Long userId) {
        validateInstallation(installation);
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        installation.setProsumer(owner);
        installation.setMembers(new LinkedHashSet<>());
        if (installation.getIsShared() == null) {
            installation.setIsShared(false);
        }
        return installationRepository.save(installation);
    }

    public List<Installation> getAllInstallations() {
        return installationRepository.findAll();
    }

    public List<Installation> getSharedInstallations() {
        return installationRepository.findByIsSharedTrue();
    }

    public List<Installation> getInstallationsForUser(Long userId) {
        Map<Long, Installation> installations = new LinkedHashMap<>();
        installationRepository.findByProsumer_Id(userId)
                .forEach(installation -> installations.put(installation.getId(), installation));
        installationRepository.findByMembersId(userId)
                .forEach(installation -> installations.put(installation.getId(), installation));
        return new ArrayList<>(installations.values());
    }

    public Installation getInstallationById(Long id) {
        return installationRepository.findById(id).orElse(null);
    }

    @Transactional
    public Installation updateInstallation(
            Long id, Installation updatedInstallation, Long userId) {
        validateInstallation(updatedInstallation);
        Installation existing = installationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Installation not found"));
        if (!existing.getProsumer().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the installation owner can edit it");
        }
        Boolean requestedShared = updatedInstallation.getIsShared() == null
                ? existing.getIsShared()
                : updatedInstallation.getIsShared();
        if (Boolean.FALSE.equals(requestedShared)
                && !existing.getMembers().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Remove participants before making this installation private");
        }

        existing.setInstallationName(updatedInstallation.getInstallationName().trim());
        existing.setLocation(updatedInstallation.getLocation().trim());
        if (updatedInstallation.getRegion() != null) {
            existing.setRegion(updatedInstallation.getRegion());
        }
        existing.setCapacity(updatedInstallation.getCapacity());
        existing.setInstallationType(updatedInstallation.getInstallationType());
        existing.setIsShared(Boolean.TRUE.equals(requestedShared));
        return installationRepository.save(existing);
    }

    @Transactional
    public void addMember(
            Long installationId,
            Long userId,
            Long requestingUserId,
            boolean coordinator) {
        Installation installation = requireInstallation(installationId);
        requireOwnerOrCoordinator(installation, requestingUserId, coordinator);
        if (!Boolean.TRUE.equals(installation.getIsShared())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Participants can only join a shared installation");
        }

        User owner = installation.getProsumer();
        if (owner.getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The owner is already part of this installation");
        }
        if (installation.getMembers().stream().anyMatch(member -> member.getId().equals(userId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This user is already a participant");
        }

        User member = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        installation.getMembers().add(member);
        installationRepository.save(installation);
        notificationService.sendNotification(
                member,
                "Added to a shared installation",
                "You were added to " + installation.getInstallationName() + ".");
    }

    @Transactional
    public void removeMember(
            Long installationId,
            Long memberId,
            Long requestingUserId,
            boolean coordinator) {
        Installation installation = requireInstallation(installationId);
        requireOwnerOrCoordinator(installation, requestingUserId, coordinator);
        if (installation.getProsumer().getId().equals(memberId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The installation owner cannot be removed");
        }

        User member = installation.getMembers().stream()
                .filter(candidate -> candidate.getId().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Participant not found"));
        installation.getMembers().remove(member);
        installationRepository.save(installation);
        notificationService.sendNotification(
                member,
                "Removed from a shared installation",
                "You were removed from " + installation.getInstallationName() + ".");
    }

    public List<User> findMemberCandidates(
            Long installationId,
            String query,
            Long requestingUserId,
            boolean coordinator) {
        Installation installation = requireInstallation(installationId);
        requireOwnerOrCoordinator(installation, requestingUserId, coordinator);
        if (!Boolean.TRUE.equals(installation.getIsShared())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Participants can only join a shared installation");
        }
        String term = query == null ? "" : query.trim();
        if (term.length() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search with at least two characters");
        }

        LinkedHashSet<Long> excluded = new LinkedHashSet<>();
        excluded.add(installation.getProsumer().getId());
        installation.getMembers().forEach(member -> excluded.add(member.getId()));
        return userRepository.findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(term, term)
                .stream()
                .filter(candidate -> !excluded.contains(candidate.getId()))
                .toList();
    }

    @Transactional
    public boolean deleteInstallation(Long id, Long userId) {
        Installation installation = installationRepository.findById(id).orElse(null);
        if (installation == null || !installation.getProsumer().getId().equals(userId)) {
            return false;
        }
        installationRepository.delete(installation);
        return true;
    }

    private Installation requireInstallation(Long id) {
        return installationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Installation not found"));
    }

    private static void requireOwnerOrCoordinator(
            Installation installation, Long requesterId, boolean coordinator) {
        if (!coordinator && !installation.getProsumer().getId().equals(requesterId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Only the owner or a coordinator can manage participants");
        }
    }

    private static void validateInstallation(Installation installation) {
        if (installation == null
                || installation.getInstallationName() == null
                || installation.getInstallationName().isBlank()
                || installation.getLocation() == null
                || installation.getLocation().isBlank()
                || installation.getCapacity() == null
                || installation.getCapacity() <= 0
                || installation.getInstallationType() == null
                || installation.getInstallationType().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Name, location, type and positive capacity are required");
        }
    }
}
