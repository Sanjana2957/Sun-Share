package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.dto.CurrentWeatherObservation;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.ElectronicDeviceRepository;
import com.sample.sunshare.repos.InstallationRepository;
import com.sample.sunshare.repos.VirtualMeterSnapshotRepository;
import com.sample.sunshare.services.MeterDataSource;
import com.sample.sunshare.services.MeterSimulationResult;
import com.sample.sunshare.services.VirtualMeterService;
import com.sample.sunshare.services.WeatherService;

class VirtualMeterServiceAccessTest {

    @Test
    void unrelatedMemberCannotReadInstallationMeter() {
        InstallationRepository installationRepository = mock(InstallationRepository.class);
        ElectronicDeviceRepository deviceRepository = mock(ElectronicDeviceRepository.class);
        VirtualMeterSnapshotRepository snapshotRepository = mock(VirtualMeterSnapshotRepository.class);
        WeatherService weatherService = mock(WeatherService.class);
        MeterDataSource meterDataSource = mock(MeterDataSource.class);

        User owner = new User();
        owner.setId(1L);
        Installation installation = new Installation();
        installation.setId(5L);
        installation.setProsumer(owner);
        when(installationRepository.findById(5L)).thenReturn(Optional.of(installation));

        VirtualMeterService service = new VirtualMeterService(
                installationRepository,
                deviceRepository,
                snapshotRepository,
                weatherService,
                meterDataSource,
                300_000,
                60_000,
                300_000);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getCurrent(5L, 9L, Set.of("MEMBER")));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(deviceRepository, snapshotRepository, weatherService, meterDataSource);
    }

    @Test
    void coordinatorGetsOnlyAggregateMeterFields() {
        InstallationRepository installationRepository = mock(InstallationRepository.class);
        ElectronicDeviceRepository deviceRepository = mock(ElectronicDeviceRepository.class);
        VirtualMeterSnapshotRepository snapshotRepository = mock(VirtualMeterSnapshotRepository.class);
        WeatherService weatherService = mock(WeatherService.class);
        MeterDataSource meterDataSource = mock(MeterDataSource.class);

        User owner = new User();
        owner.setId(1L);
        Installation installation = new Installation();
        installation.setId(5L);
        installation.setInstallationName("Test solar");
        installation.setLocation("Vijayawada");
        installation.setCapacity(5.0);
        installation.setProsumer(owner);

        CurrentWeatherObservation weather = new CurrentWeatherObservation(
                "Asia/Kolkata", LocalDateTime.now(), 28.0, 60.0, 0.0, 0.0,
                20.0, 800.0, 18.0, 1);
        MeterSimulationResult result = new MeterSimulationResult(
                1.0, 0.5, 2.0, 1.0, 20.0, 10.0,
                230.0, 2.29, 0.95, 20.0, "REGISTERED_DEVICES",
                0.5, 1.0, 10.0);

        when(installationRepository.findById(5L)).thenReturn(Optional.of(installation));
        when(deviceRepository.findByUserIdIn(anyCollection())).thenReturn(List.of());
        when(weatherService.getCurrentConditions("Vijayawada")).thenReturn(weather);
        when(meterDataSource.sample(
                eq(installation), anyMap(), isNull(), eq(weather), any(LocalDateTime.class)))
                .thenReturn(result);

        VirtualMeterService service = new VirtualMeterService(
                installationRepository,
                deviceRepository,
                snapshotRepository,
                weatherService,
                meterDataSource,
                300_000,
                60_000,
                300_000);

        var reading = service.getCurrent(5L, 3L, Set.of("COORDINATOR"));

        assertEquals(1.0, reading.solarPowerKw());
        assertNull(reading.myConsumptionPowerKw());
        assertNull(reading.myConsumedTodayKwh());
        assertNull(reading.myConsumedThisMonthKwh());
        verify(meterDataSource).sample(
                eq(installation), anyMap(), isNull(), eq(weather), any(LocalDateTime.class));
    }

    @Test
    void participantGetsOnlyTheirOwnPersonalMeterSummary() {
        InstallationRepository installationRepository = mock(InstallationRepository.class);
        ElectronicDeviceRepository deviceRepository = mock(ElectronicDeviceRepository.class);
        VirtualMeterSnapshotRepository snapshotRepository = mock(VirtualMeterSnapshotRepository.class);
        WeatherService weatherService = mock(WeatherService.class);
        MeterDataSource meterDataSource = mock(MeterDataSource.class);

        User owner = new User();
        owner.setId(1L);
        User participant = new User();
        participant.setId(2L);
        Installation installation = new Installation();
        installation.setId(5L);
        installation.setInstallationName("Test solar");
        installation.setLocation("Vijayawada");
        installation.setCapacity(5.0);
        installation.setProsumer(owner);
        installation.setMembers(new LinkedHashSet<>(List.of(participant)));

        CurrentWeatherObservation weather = new CurrentWeatherObservation(
                "Asia/Kolkata", LocalDateTime.now(), 28.0, 60.0, 0.0, 0.0,
                20.0, 800.0, 18.0, 1);
        MeterSimulationResult result = new MeterSimulationResult(
                1.0, 0.5, 2.0, 1.0, 20.0, 10.0,
                230.0, 2.29, 0.95, 20.0, "REGISTERED_DEVICES",
                0.2, 0.4, 4.0);

        when(installationRepository.findById(5L)).thenReturn(Optional.of(installation));
        when(deviceRepository.findByUserIdIn(anyCollection())).thenReturn(List.of());
        when(weatherService.getCurrentConditions("Vijayawada")).thenReturn(weather);
        when(meterDataSource.sample(
                eq(installation), anyMap(), eq(2L), eq(weather), any(LocalDateTime.class)))
                .thenReturn(result);

        VirtualMeterService service = new VirtualMeterService(
                installationRepository,
                deviceRepository,
                snapshotRepository,
                weatherService,
                meterDataSource,
                300_000,
                60_000,
                300_000);

        var reading = service.getCurrent(5L, 2L, Set.of("MEMBER"));

        assertEquals(1.0, reading.solarPowerKw());
        assertEquals(0.2, reading.myConsumptionPowerKw());
        assertEquals(0.4, reading.myConsumedTodayKwh());
        assertEquals(4.0, reading.myConsumedThisMonthKwh());
    }
}
