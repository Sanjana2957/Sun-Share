package com.sample.sunshare.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.sample.sunshare.models.VirtualMeterSnapshot;

public record VirtualMeterSnapshotResponse(
        Long installationId,
        LocalDate localDate,
        Instant recordedAt,
        String source,
        String dataSource,
        double solarPowerKw,
        double consumptionPowerKw,
        double surplusDeficitKw,
        double generatedTodayKwh,
        double consumedTodayKwh) {

    public static VirtualMeterSnapshotResponse from(VirtualMeterSnapshot snapshot) {
        return new VirtualMeterSnapshotResponse(
                snapshot.getInstallation().getId(),
                snapshot.getLocalDate(),
                snapshot.getRecordedAt(),
                snapshot.getSource(),
                snapshot.getDataSource(),
                snapshot.getSolarPowerKw(),
                snapshot.getConsumptionPowerKw(),
                snapshot.getSurplusDeficitKw(),
                snapshot.getGeneratedTodayKwh(),
                snapshot.getConsumedTodayKwh());
    }
}
