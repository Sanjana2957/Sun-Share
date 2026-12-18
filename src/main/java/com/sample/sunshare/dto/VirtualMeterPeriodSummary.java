package com.sample.sunshare.dto;

import java.util.List;

public record VirtualMeterPeriodSummary(
        Long installationId,
        String installationName,
        String period,
        double generatedKwh,
        double consumedKwh,
        double energyBalanceKwh,
        int snapshotCount,
        List<VirtualMeterSnapshotResponse> snapshots,
        String source) {
}
