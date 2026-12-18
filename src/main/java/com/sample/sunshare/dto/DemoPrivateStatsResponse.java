package com.sample.sunshare.dto;

import java.util.List;

public record DemoPrivateStatsResponse(
        String dataSource,
        String installationId,
        double approvedEnergyGeneratedKwh,
        double approvedEnergyConsumedKwh,
        double approvedEnergyBalanceKwh,
        double pendingEnergyGeneratedKwh,
        double pendingEnergyConsumedKwh,
        long approvedReadingCount,
        long pendingReadingCount,
        List<DemoPrivateReadingResponse> readings) {
}
