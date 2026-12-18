package com.sample.sunshare.dto;

import java.util.ArrayList;
import java.util.List;

import com.sample.sunshare.models.Installation;

public record VirtualMeterInstallationResponse(
        Long id,
        String installationName,
        String location,
        String region,
        String installationType,
        Double capacityKw,
        boolean shared,
        String ownerName,
        List<String> participantNames) {

    public static VirtualMeterInstallationResponse from(Installation installation) {
        List<String> participants = new ArrayList<>();
        if (installation.getProsumer() != null && installation.getProsumer().getName() != null) {
            participants.add(installation.getProsumer().getName());
        }
        installation.getMembers().stream()
                .map(member -> member.getName())
                .filter(name -> name != null && !name.isBlank())
                .forEach(participants::add);

        return new VirtualMeterInstallationResponse(
                installation.getId(),
                installation.getInstallationName(),
                installation.getLocation(),
                installation.getRegion(),
                installation.getInstallationType(),
                installation.getCapacity(),
                Boolean.TRUE.equals(installation.getIsShared()),
                installation.getProsumer() == null ? null : installation.getProsumer().getName(),
                participants.stream().distinct().toList());
    }
}
