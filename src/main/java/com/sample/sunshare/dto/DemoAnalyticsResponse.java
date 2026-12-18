package com.sample.sunshare.dto;

import java.time.LocalDate;
import java.util.List;

public record DemoAnalyticsResponse(
        String dataSource,
        String period,
        LocalDate startDate,
        LocalDate endDate,
        String installationId,
        double approvedEnergyGeneratedKwh,
        double approvedEnergyConsumedKwh,
        double approvedEnergyBalanceKwh,
        double pendingEnergyGeneratedKwh,
        double pendingEnergyConsumedKwh,
        double pendingEnergyBalanceKwh,
        long approvedReadingCount,
        long pendingReadingCount,
        double estimatedCo2AvoidedKg,
        List<TrendPoint> trends,
        List<InstallationBreakdown> installations) {

    public record TrendPoint(
            LocalDate periodStart,
            String label,
            double approvedEnergyGeneratedKwh,
            double approvedEnergyConsumedKwh,
            double pendingEnergyGeneratedKwh,
            double pendingEnergyConsumedKwh,
            double averageSolarRadiationKwhM2,
            double averageTemperatureC,
            double averageHumidityPercent,
            double averageCloudCoverPercent,
            double averageRainfallMm,
            double estimatedCo2AvoidedKg,
            long approvedReadingCount,
            long pendingReadingCount) {
    }

    public record InstallationBreakdown(
            String installationId,
            String installationName,
            double approvedEnergyGeneratedKwh,
            double approvedEnergyConsumedKwh,
            double approvedEnergyBalanceKwh,
            double pendingEnergyGeneratedKwh,
            double pendingEnergyConsumedKwh,
            long approvedReadingCount,
            long pendingReadingCount) {
    }
}
