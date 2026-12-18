package com.sample.sunshare.services;

public record MeterSimulationResult(
        double solarPowerKw,
        double consumptionPowerKw,
        double generatedTodayKwh,
        double consumedTodayKwh,
        double generatedThisMonthKwh,
        double consumedThisMonthKwh,
        double estimatedVoltageV,
        double estimatedCurrentA,
        double estimatedPowerFactor,
        double solarPerformancePercent,
        String consumptionSource,
        Double myConsumptionPowerKw,
        Double myConsumedTodayKwh,
        Double myConsumedThisMonthKwh) {
}
