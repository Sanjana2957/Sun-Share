package com.sample.sunshare.dto;

import java.util.List;

import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;

public record InstallationResponse(
        Long id,
        String installationName,
        String location,
        String region,
        Double capacity,
        String installationType,
        Boolean isShared,
        UserSummary prosumer,
        List<UserSummary> members) {

    public static InstallationResponse from(Installation installation) {
        User owner = installation.getProsumer();
        List<UserSummary> members = installation.getMembers().stream()
                .filter(member -> owner == null || !member.getId().equals(owner.getId()))
                .map(UserSummary::from)
                .toList();
        return new InstallationResponse(
                installation.getId(),
                installation.getInstallationName(),
                installation.getLocation(),
                installation.getRegion(),
                installation.getCapacity(),
                installation.getInstallationType(),
                Boolean.TRUE.equals(installation.getIsShared()),
                UserSummary.from(owner),
                members);
    }

    public record UserSummary(Long id, String name, String role) {
        public static UserSummary from(User user) {
            return user == null ? null : new UserSummary(user.getId(), user.getName(), user.getRole());
        }
    }
}
