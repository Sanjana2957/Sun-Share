package com.sample.sunshare.dto;

import com.sample.sunshare.models.EnergyReading;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;

public record EnergyReadingResponse(
        Long id,
        java.time.LocalDate readingDate,
        Double energyGenerated,
        Double energyConsumed,
        String status,
        InstallationSummary installation,
        SubmitterSummary submittedBy) {

    public static EnergyReadingResponse from(EnergyReading reading) {
        Installation installation = reading.getInstallation();
        User submitter = reading.getSubmittedBy();
        return new EnergyReadingResponse(
                reading.getId(),
                reading.getReadingDate(),
                reading.getEnergyGenerated(),
                reading.getEnergyConsumed(),
                reading.getStatus(),
                installation == null ? null : new InstallationSummary(
                        installation.getId(),
                        installation.getInstallationName(),
                        installation.getLocation(),
                        installation.getCapacity()),
                submitter == null ? null : new SubmitterSummary(
                        submitter.getId(),
                        submitter.getName(),
                        submitter.getEmail()));
    }

    public record InstallationSummary(Long id, String installationName, String location, Double capacity) {
    }

    public record SubmitterSummary(Long id, String name, String email) {
    }
}
