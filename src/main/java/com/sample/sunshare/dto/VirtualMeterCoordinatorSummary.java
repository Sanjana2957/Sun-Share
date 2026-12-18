package com.sample.sunshare.dto;

import java.time.Instant;
import java.util.List;

public record VirtualMeterCoordinatorSummary(
        String dataClassification,
        int installationsMonitored,
        double currentProductionKw,
        double currentConsumptionKw,
        double currentSurplusDeficitKw,
        double generatedTodayKwh,
        double consumedTodayKwh,
        List<VirtualMeterReading> installations,
        List<VirtualMeterDailyPoint> dailyHistory,
        Instant updatedAt) {
}
