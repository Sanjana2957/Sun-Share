package com.sample.sunshare.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MeterSimulationScheduler {

    private final VirtualMeterService virtualMeterService;

    public MeterSimulationScheduler(VirtualMeterService virtualMeterService) {
        this.virtualMeterService = virtualMeterService;
    }

    @Scheduled(
            initialDelayString = "${sunshare.virtual-meter.initial-delay-ms:5000}",
            fixedDelayString = "${sunshare.virtual-meter.update-interval-ms:5000}")
    public void updateVirtualMeters() {
        virtualMeterService.refreshAllMeters();
    }
}
