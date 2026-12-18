package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sample.sunshare.dto.CurrentWeatherObservation;
import com.sample.sunshare.models.ElectronicDevice;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.services.MeterSimulationResult;
import com.sample.sunshare.services.SolarPredictionService;
import com.sample.sunshare.services.VirtualMeterDataSource;

class VirtualMeterDataSourceTest {

    private SolarPredictionService solarPredictionService;
    private VirtualMeterDataSource dataSource;

    @BeforeEach
    void setUp() {
        solarPredictionService = mock(SolarPredictionService.class);
        dataSource = new VirtualMeterDataSource(solarPredictionService);
        when(solarPredictionService.estimateDailyEnergyKwh(5.0, 4.0)).thenReturn(15.0);
        when(solarPredictionService.estimateDailyEnergyKwh(8.0, 4.0)).thenReturn(24.0);
    }

    @Test
    void productionIsZeroAtNightAndNeverExceedsInstallationCapacity() {
        Installation installation = installation(5.0);
        CurrentWeatherObservation weather = weather(14.4, 0.0, 0.0, 0.0);

        MeterSimulationResult night = dataSource.sample(
                installation,
                Map.of(7L, List.<ElectronicDevice>of()),
                7L,
                weather,
                LocalDateTime.of(2026, 1, 2, 23, 59));

        assertEquals(0.0, night.solarPowerKw());
        assertEquals(15.0, night.generatedTodayKwh());
        assertTrue(night.solarPowerKw() <= installation.getCapacity());
    }

    @Test
    void cloudyRainyWeatherReducesCurrentSolarOutput() {
        Installation installation = installation(8.0);
        LocalDateTime noon = LocalDateTime.of(2026, 1, 2, 12, 0);

        MeterSimulationResult clear = dataSource.sample(
                installation, Map.of(7L, List.<ElectronicDevice>of()), null,
                weather(14.4, 900.0, 0.0, 0.0), noon);
        MeterSimulationResult cloudy = dataSource.sample(
                installation, Map.of(7L, List.<ElectronicDevice>of()), null,
                weather(14.4, 100.0, 90.0, 2.0), noon);

        assertTrue(clear.solarPowerKw() > cloudy.solarPowerKw());
        assertTrue(clear.solarPowerKw() <= installation.getCapacity());
    }

    @Test
    void registeredDeviceUsageProducesPrivateAndInstallationEstimates() {
        ElectronicDevice device = new ElectronicDevice();
        device.setId(3L);
        device.setDeviceName("Washing machine");
        device.setPowerRatingWatts(1000.0);
        device.setQuantity(1);
        device.setDailyUsageHours(4.0);

        MeterSimulationResult result = dataSource.sample(
                installation(5.0),
                Map.of(10L, List.of(device)),
                10L,
                null,
                LocalDateTime.of(2026, 1, 2, 23, 59));

        assertEquals("REGISTERED_DEVICES_AND_BASE_LOAD", result.consumptionSource());
        assertTrue(result.myConsumedTodayKwh() > 4.0);
        assertTrue(result.myConsumedThisMonthKwh() > 8.0);
        assertTrue(result.consumedTodayKwh() > 4.0);
    }

    @Test
    void fallbackConsumptionProfilesVaryByUser() {
        LocalDateTime noon = LocalDateTime.of(2026, 1, 2, 12, 0);
        MeterSimulationResult first = dataSource.sample(
                installation(5.0), Map.of(11L, List.<ElectronicDevice>of()),
                11L, null, noon);
        MeterSimulationResult second = dataSource.sample(
                installation(5.0), Map.of(22L, List.<ElectronicDevice>of()),
                22L, null, noon);

        assertEquals("FALLBACK_DEMO_PROFILE", first.consumptionSource());
        assertNotEquals(first.consumedTodayKwh(), second.consumedTodayKwh());
    }

    @Test
    void livePowerStaysNonZeroAndChangesBetweenSamples() {
        LocalDateTime firstSampleTime = LocalDateTime.of(2026, 1, 2, 12, 0, 0);
        Map<Long, List<ElectronicDevice>> usersWithoutDevices =
                Map.of(11L, List.<ElectronicDevice>of());

        MeterSimulationResult first = dataSource.sample(
                installation(5.0), usersWithoutDevices, 11L, null, firstSampleTime);
        MeterSimulationResult next = dataSource.sample(
                installation(5.0), usersWithoutDevices, 11L, null, firstSampleTime.plusSeconds(2));

        assertTrue(first.consumptionPowerKw() > 0);
        assertTrue(next.consumptionPowerKw() > 0);
        assertNotEquals(first.consumptionPowerKw(), next.consumptionPowerKw());
        assertTrue(first.solarPowerKw() > 0);
        assertNotEquals(first.solarPowerKw(), next.solarPowerKw());
    }

    private Installation installation(double capacity) {
        Installation installation = new Installation();
        installation.setId(1L);
        installation.setCapacity(capacity);
        return installation;
    }

    private CurrentWeatherObservation weather(
            double dailyRadiationMj, double radiationWm2, double cloudPercent, double rainMm) {
        return new CurrentWeatherObservation(
                "Asia/Kolkata",
                LocalDateTime.of(2026, 1, 2, 12, 0),
                28.0,
                60.0,
                rainMm,
                rainMm,
                cloudPercent,
                radiationWm2,
                dailyRadiationMj,
                1);
    }
}
