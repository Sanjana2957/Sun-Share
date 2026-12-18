package com.sample.sunshare.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.sample.sunshare.models.EnergyReading;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.ReadingReview;
import com.sample.sunshare.models.User;

public record ReadingReviewResponse(
        Long id,
        String decision,
        String remarks,
        LocalDateTime reviewedAt,
        InstallationResponse.UserSummary coordinator,
        ReadingSummary energyReading) {

    public static ReadingReviewResponse from(ReadingReview review) {
        EnergyReading reading = review.getEnergyReading();
        Installation installation = reading == null ? null : reading.getInstallation();
        User submitter = reading == null ? null : reading.getSubmittedBy();
        return new ReadingReviewResponse(
                review.getId(),
                review.getDecision(),
                review.getRemarks(),
                review.getReviewedAt(),
                InstallationResponse.UserSummary.from(review.getCoordinator()),
                reading == null ? null : new ReadingSummary(
                        reading.getId(),
                        reading.getReadingDate(),
                        reading.getEnergyGenerated(),
                        reading.getEnergyConsumed(),
                        reading.getStatus(),
                        installation == null ? null : new EnergyReadingResponse.InstallationSummary(
                                installation.getId(),
                                installation.getInstallationName(),
                                installation.getLocation(),
                                installation.getCapacity()),
                        submitter == null ? null : new EnergyReadingResponse.SubmitterSummary(
                                submitter.getId(),
                                submitter.getName(),
                                submitter.getEmail())));
    }

    public record ReadingSummary(
            Long id,
            LocalDate readingDate,
            Double energyGenerated,
            Double energyConsumed,
            String status,
            EnergyReadingResponse.InstallationSummary installation,
            EnergyReadingResponse.SubmitterSummary submittedBy) {
    }
}
