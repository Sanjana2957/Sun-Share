package com.sample.sunshare.dto;

import java.time.LocalDate;

public record VirtualMeterDailyPoint(
        LocalDate date,
        double generatedKwh,
        double consumedKwh) {
}
