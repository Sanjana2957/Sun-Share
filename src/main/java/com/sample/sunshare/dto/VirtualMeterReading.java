package com.sample.sunshare.dto;

import java.time.Instant;
import java.time.LocalDateTime;

public record VirtualMeterReading(
        Long installationId,
        String installationName,
        LocalDateTime observedAt,
        String source,
        String dataSource,
        double solarPowerKw,
        double consumptionPowerKw,
        double surplusDeficitKw,
        double generatedTodayKwh,
        double consumedTodayKwh,
        double generatedThisMonthKwh,
        double consumedThisMonthKwh,
        double estimatedVoltageV,
        double estimatedCurrentA,
        double estimatedPowerFactor,
        Double batteryChargePercent,
        String weatherCondition,
        Double temperatureCelsius,
        Double relativeHumidityPercent,
        Double cloudCoverPercent,
        Double rainfallMillimeters,
        Double shortwaveRadiationWattsPerSquareMeter,
        double solarPerformancePercent,
        String consumptionSource,
        Double myConsumptionPowerKw,
        Double myConsumedTodayKwh,
        Double myConsumedThisMonthKwh,
        Instant updatedAt) {
}
