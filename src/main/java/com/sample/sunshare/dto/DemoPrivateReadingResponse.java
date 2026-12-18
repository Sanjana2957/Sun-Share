package com.sample.sunshare.dto;

import java.time.LocalDate;

public record DemoPrivateReadingResponse(
        LocalDate readingDate,
        String installationId,
        double energyGeneratedKwh,
        double energyConsumedKwh,
        double energyBalanceKwh,
        String status,
        String dataSource) {
}
