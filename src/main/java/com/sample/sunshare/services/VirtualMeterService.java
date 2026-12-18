package com.sample.sunshare.services;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.dto.CurrentWeatherObservation;
import com.sample.sunshare.dto.VirtualMeterCoordinatorSummary;
import com.sample.sunshare.dto.VirtualMeterDailyPoint;
import com.sample.sunshare.dto.VirtualMeterInstallationResponse;
import com.sample.sunshare.dto.VirtualMeterPeriodSummary;
import com.sample.sunshare.dto.VirtualMeterReading;
import com.sample.sunshare.dto.VirtualMeterSnapshotResponse;
import com.sample.sunshare.models.ElectronicDevice;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.VirtualMeterSnapshot;
import com.sample.sunshare.repos.ElectronicDeviceRepository;
import com.sample.sunshare.repos.InstallationRepository;
import com.sample.sunshare.repos.VirtualMeterSnapshotRepository;

@Service
public class VirtualMeterService {

    private static final String SIMULATED_SOURCE = "SIMULATED";

    private final InstallationRepository installationRepository;
    private final ElectronicDeviceRepository electronicDeviceRepository;
    private final VirtualMeterSnapshotRepository snapshotRepository;
    private final WeatherService weatherService;
    private final MeterDataSource meterDataSource;
    private final long weatherCacheTtlMillis;
    private final long fallbackCacheTtlMillis;
    private final long snapshotIntervalMillis;
    private final ConcurrentMap<String, CachedWeather> weatherCache = new ConcurrentHashMap<>();
    private final Map<Long, Instant> lastSnapshotAt = new HashMap<>();

    public VirtualMeterService(
            InstallationRepository installationRepository,
            ElectronicDeviceRepository electronicDeviceRepository,
            VirtualMeterSnapshotRepository snapshotRepository,
            WeatherService weatherService,
            MeterDataSource meterDataSource,
            @Value("${sunshare.virtual-meter.weather-cache-ttl-ms:300000}") long weatherCacheTtlMillis,
            @Value("${sunshare.virtual-meter.fallback-cache-ttl-ms:60000}") long fallbackCacheTtlMillis,
            @Value("${sunshare.virtual-meter.snapshot-interval-ms:300000}") long snapshotIntervalMillis) {
        this.installationRepository = installationRepository;
        this.electronicDeviceRepository = electronicDeviceRepository;
        this.snapshotRepository = snapshotRepository;
        this.weatherService = weatherService;
        this.meterDataSource = meterDataSource;
        this.weatherCacheTtlMillis = weatherCacheTtlMillis;
        this.fallbackCacheTtlMillis = fallbackCacheTtlMillis;
        this.snapshotIntervalMillis = snapshotIntervalMillis;
    }

    @Transactional(readOnly = true)
    public List<VirtualMeterInstallationResponse> getInstallations(
            Long userId, boolean coordinator) {
        List<Installation> installations = coordinator
                ? installationRepository.findAll()
                : accessibleInstallations(userId);
        return installations.stream()
                .map(VirtualMeterInstallationResponse::from)
                .toList();
    }

    @Transactional
    public VirtualMeterReading getCurrent(
            Long installationId, Long userId, Set<String> roles) {
        Installation installation = requireAccessibleInstallation(installationId, userId, roles);
        return sampleInstallation(installation, userId, roles, true);
    }

    @Transactional
    public List<VirtualMeterSnapshotResponse> getHistory(
            Long installationId, Long userId, Set<String> roles, int hours) {
        Installation installation = requireAccessibleInstallation(installationId, userId, roles);
        if (hours < 1 || hours > 168) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "History range must be between 1 and 168 hours");
        }
        return snapshotRepository
                .findByInstallation_IdAndRecordedAtAfterOrderByRecordedAtAsc(
                        installation.getId(), Instant.now().minus(Duration.ofHours(hours)))
                .stream()
                .map(VirtualMeterSnapshotResponse::from)
                .toList();
    }

    @Transactional
    public VirtualMeterPeriodSummary getDailySummary(
            Long installationId, Long userId, Set<String> roles, LocalDate requestedDate) {
        Installation installation = requireAccessibleInstallation(installationId, userId, roles);
        VirtualMeterReading current = sampleInstallation(installation, userId, roles, true);
        LocalDate date = requestedDate == null
                ? current.observedAt().toLocalDate()
                : requestedDate;
        if (date.isAfter(current.observedAt().toLocalDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date cannot be in the future");
        }

        List<VirtualMeterSnapshot> snapshots = snapshotRepository
                .findByInstallation_IdAndLocalDateOrderByRecordedAtAsc(installationId, date);
        VirtualMeterSnapshot latest = snapshots.isEmpty()
                ? null
                : snapshots.get(snapshots.size() - 1);
        return new VirtualMeterPeriodSummary(
                installationId,
                installation.getInstallationName(),
                date.toString(),
                latest == null ? 0 : latest.getGeneratedTodayKwh(),
                latest == null ? 0 : latest.getConsumedTodayKwh(),
                latest == null ? 0 : latest.getGeneratedTodayKwh() - latest.getConsumedTodayKwh(),
                snapshots.size(),
                snapshots.stream().map(VirtualMeterSnapshotResponse::from).toList(),
                latest == null ? SIMULATED_SOURCE : latest.getDataSource());
    }

    @Transactional
    public VirtualMeterPeriodSummary getMonthlySummary(
            Long installationId, Long userId, Set<String> roles, Integer year, Integer month) {
        Installation installation = requireAccessibleInstallation(installationId, userId, roles);
        VirtualMeterReading current = sampleInstallation(installation, userId, roles, true);
        YearMonth requestedMonth = year == null || month == null
                ? YearMonth.from(current.observedAt())
                : YearMonth.of(year, month);
        if (requestedMonth.isAfter(YearMonth.from(current.observedAt()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Month cannot be in the future");
        }

        List<VirtualMeterSnapshot> snapshots = snapshotRepository
                .findByInstallation_IdAndLocalDateBetweenOrderByRecordedAtAsc(
                        installationId,
                        requestedMonth.atDay(1),
                        requestedMonth.atEndOfMonth());
        VirtualMeterSnapshot latest = snapshots.isEmpty()
                ? null
                : snapshots.get(snapshots.size() - 1);
        return new VirtualMeterPeriodSummary(
                installationId,
                installation.getInstallationName(),
                requestedMonth.toString(),
                latest == null ? 0 : latest.getGeneratedMonthKwh(),
                latest == null ? 0 : latest.getConsumedMonthKwh(),
                latest == null ? 0 : latest.getGeneratedMonthKwh() - latest.getConsumedMonthKwh(),
                snapshots.size(),
                snapshots.stream().map(VirtualMeterSnapshotResponse::from).toList(),
                latest == null ? SIMULATED_SOURCE : latest.getDataSource());
    }

    @Transactional
    public VirtualMeterCoordinatorSummary getCoordinatorSummary() {
        List<Installation> installations = installationRepository.findAll();
        List<VirtualMeterReading> readings = installations.stream()
                .map(installation -> sampleInstallation(installation, null, Set.of("COORDINATOR"), true))
                .toList();

        double solarPower = readings.stream().mapToDouble(VirtualMeterReading::solarPowerKw).sum();
        double consumptionPower = readings.stream()
                .mapToDouble(VirtualMeterReading::consumptionPowerKw)
                .sum();
        double generatedToday = readings.stream()
                .mapToDouble(VirtualMeterReading::generatedTodayKwh)
                .sum();
        double consumedToday = readings.stream()
                .mapToDouble(VirtualMeterReading::consumedTodayKwh)
                .sum();

        List<VirtualMeterDailyPoint> dailyHistory = coordinatorDailyHistory();
        return new VirtualMeterCoordinatorSummary(
                SIMULATED_SOURCE,
                readings.size(),
                round(solarPower),
                round(consumptionPower),
                round(solarPower - consumptionPower),
                round(generatedToday),
                round(consumedToday),
                readings,
                dailyHistory,
                Instant.now());
    }

    @Transactional
    public void refreshAllMeters() {
        for (Installation installation : installationRepository.findAll()) {
            sampleInstallation(installation, null, Set.of("COORDINATOR"), true);
        }
    }

    private VirtualMeterReading sampleInstallation(
            Installation installation,
            Long viewerUserId,
            Set<String> roles,
            boolean persistSnapshot) {
        Set<Long> participantIds = new LinkedHashSet<>();
        participantIds.add(installation.getProsumer().getId());
        installation.getMembers().stream()
                .map(member -> member.getId())
                .forEach(participantIds::add);
        boolean personalViewAllowed = viewerUserId != null
                && !roles.contains("COORDINATOR")
                && participantIds.contains(viewerUserId);
        Long personalViewerId = personalViewAllowed ? viewerUserId : null;

        Map<Long, List<ElectronicDevice>> devicesByUser = new LinkedHashMap<>();
        participantIds.forEach(id -> devicesByUser.put(id, new ArrayList<>()));
        electronicDeviceRepository.findByUserIdIn(participantIds).forEach(device ->
                devicesByUser.computeIfAbsent(device.getUser().getId(), ignored -> new ArrayList<>())
                        .add(device));

        CurrentWeatherObservation weather = getCachedWeather(installation.getLocation());
        ZoneId zone = weather == null ? ZoneId.systemDefault() : safeZone(weather.timezone());
        LocalDateTime localTime = LocalDateTime.now(zone);
        MeterSimulationResult result = meterDataSource.sample(
                installation, devicesByUser, personalViewerId, weather, localTime);
        Instant updatedAt = Instant.now();
        String dataSource = weather == null
                ? "FALLBACK_SIMULATION"
                : "WEATHER_BASED_SIMULATION";

        VirtualMeterReading reading = new VirtualMeterReading(
                installation.getId(),
                installation.getInstallationName(),
                localTime,
                SIMULATED_SOURCE,
                dataSource,
                result.solarPowerKw(),
                result.consumptionPowerKw(),
                round(result.solarPowerKw() - result.consumptionPowerKw()),
                result.generatedTodayKwh(),
                result.consumedTodayKwh(),
                result.generatedThisMonthKwh(),
                result.consumedThisMonthKwh(),
                result.estimatedVoltageV(),
                result.estimatedCurrentA(),
                result.estimatedPowerFactor(),
                null,
                exposeWeather(roles) ? weatherCondition(weather) : null,
                exposeWeather(roles) ? value(weather, CurrentWeatherObservation::temperatureCelsius) : null,
                exposeWeather(roles) ? value(weather, CurrentWeatherObservation::relativeHumidityPercent) : null,
                exposeWeather(roles) ? value(weather, CurrentWeatherObservation::cloudCoverPercent) : null,
                exposeWeather(roles) ? value(weather, CurrentWeatherObservation::rainMillimeters) : null,
                exposeWeather(roles)
                        ? value(weather, CurrentWeatherObservation::shortwaveRadiationWattsPerSquareMeter)
                        : null,
                result.solarPerformancePercent(),
                result.consumptionSource(),
                personalViewAllowed ? result.myConsumptionPowerKw() : null,
                personalViewAllowed ? result.myConsumedTodayKwh() : null,
                personalViewAllowed ? result.myConsumedThisMonthKwh() : null,
                updatedAt);

        if (persistSnapshot) {
            persistSnapshot(installation, reading, result, weather);
        }
        return reading;
    }

    private synchronized CurrentWeatherObservation getCachedWeather(String location) {
        String key = location == null ? "" : location.trim().toLowerCase();
        Instant now = Instant.now();
        CachedWeather cached = weatherCache.get(key);
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached.observation();
        }

        try {
            CurrentWeatherObservation observation = weatherService.getCurrentConditions(location);
            weatherCache.put(key, new CachedWeather(
                    observation, now.plusMillis(weatherCacheTtlMillis)));
            return observation;
        } catch (ResponseStatusException exception) {
            weatherCache.put(key, new CachedWeather(
                    null, now.plusMillis(fallbackCacheTtlMillis)));
            return null;
        }
    }

    private Installation requireAccessibleInstallation(
            Long installationId, Long userId, Set<String> roles) {
        Installation installation = installationRepository.findById(installationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Installation not found"));
        boolean coordinator = roles.contains("COORDINATOR");
        boolean owner = installation.getProsumer().getId().equals(userId);
        boolean participant = installation.getMembers().stream()
                .anyMatch(member -> member.getId().equals(userId));
        if (!coordinator && !owner && !participant) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You must own or participate in this installation to view its simulated meter");
        }
        return installation;
    }

    private List<Installation> accessibleInstallations(Long userId) {
        Map<Long, Installation> installations = new LinkedHashMap<>();
        installationRepository.findByProsumer_Id(userId)
                .forEach(installation -> installations.put(installation.getId(), installation));
        installationRepository.findByMembersId(userId)
                .forEach(installation -> installations.put(installation.getId(), installation));
        return new ArrayList<>(installations.values());
    }

    private List<VirtualMeterDailyPoint> coordinatorDailyHistory() {
        List<VirtualMeterSnapshot> snapshots = snapshotRepository
                .findByRecordedAtAfterOrderByRecordedAtAsc(Instant.now().minus(Duration.ofDays(30)));
        Map<LocalDate, Map<Long, VirtualMeterSnapshot>> latestByInstallationAndDay =
                new LinkedHashMap<>();
        for (VirtualMeterSnapshot snapshot : snapshots) {
            latestByInstallationAndDay
                    .computeIfAbsent(snapshot.getLocalDate(), ignored -> new LinkedHashMap<>())
                    .put(snapshot.getInstallation().getId(), snapshot);
        }

        return latestByInstallationAndDay.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new VirtualMeterDailyPoint(
                        entry.getKey(),
                        round(entry.getValue().values().stream()
                                .mapToDouble(VirtualMeterSnapshot::getGeneratedTodayKwh).sum()),
                        round(entry.getValue().values().stream()
                                .mapToDouble(VirtualMeterSnapshot::getConsumedTodayKwh).sum())))
                .toList();
    }

    private synchronized void persistSnapshot(
            Installation installation,
            VirtualMeterReading reading,
            MeterSimulationResult result,
            CurrentWeatherObservation weather) {
        Instant now = reading.updatedAt();
        Long installationId = installation.getId();
        Instant lastSaved = lastSnapshotAt.get(installationId);
        if (lastSaved == null) {
            lastSaved = snapshotRepository.findTopByInstallation_IdOrderByRecordedAtDesc(installationId)
                    .map(VirtualMeterSnapshot::getRecordedAt)
                    .orElse(null);
        }
        if (lastSaved != null
                && Duration.between(lastSaved, now).toMillis() < snapshotIntervalMillis) {
            lastSnapshotAt.put(installationId, lastSaved);
            return;
        }

        VirtualMeterSnapshot snapshot = new VirtualMeterSnapshot();
        snapshot.setInstallation(installation);
        snapshot.setRecordedAt(now);
        snapshot.setLocalDate(reading.observedAt().toLocalDate());
        snapshot.setSource(SIMULATED_SOURCE);
        snapshot.setDataSource(reading.dataSource());
        snapshot.setSolarPowerKw(reading.solarPowerKw());
        snapshot.setConsumptionPowerKw(reading.consumptionPowerKw());
        snapshot.setSurplusDeficitKw(reading.surplusDeficitKw());
        snapshot.setGeneratedTodayKwh(result.generatedTodayKwh());
        snapshot.setConsumedTodayKwh(result.consumedTodayKwh());
        snapshot.setGeneratedMonthKwh(result.generatedThisMonthKwh());
        snapshot.setConsumedMonthKwh(result.consumedThisMonthKwh());
        snapshot.setEstimatedVoltageV(result.estimatedVoltageV());
        snapshot.setEstimatedCurrentA(result.estimatedCurrentA());
        snapshot.setEstimatedPowerFactor(result.estimatedPowerFactor());
        snapshot.setWeatherCondition(weatherCondition(weather));
        snapshot.setTemperatureCelsius(value(weather, CurrentWeatherObservation::temperatureCelsius));
        snapshot.setCloudCoverPercent(value(weather, CurrentWeatherObservation::cloudCoverPercent));
        snapshot.setRainfallMillimeters(value(weather, CurrentWeatherObservation::rainMillimeters));
        snapshot.setShortwaveRadiationWattsPerSquareMeter(
                value(weather, CurrentWeatherObservation::shortwaveRadiationWattsPerSquareMeter));
        snapshotRepository.save(snapshot);
        lastSnapshotAt.put(installationId, now);
    }

    private boolean exposeWeather(Set<String> roles) {
        return !roles.contains("PROSUMER");
    }

    private String weatherCondition(CurrentWeatherObservation weather) {
        if (weather == null || weather.weatherCode() == null) {
            return "Weather unavailable; fallback estimate";
        }
        int code = weather.weatherCode();
        if (code == 0) return "Clear";
        if (code <= 3) return "Partly cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code <= 57) return "Drizzle";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Rain showers";
        if (code <= 86) return "Snow showers";
        if (code <= 99) return "Thunderstorm";
        return "Unknown conditions";
    }

    private <T> T value(CurrentWeatherObservation weather, WeatherValue<T> getter) {
        return weather == null ? null : getter.get(weather);
    }

    private ZoneId safeZone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            return ZoneId.systemDefault();
        }
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @FunctionalInterface
    private interface WeatherValue<T> {
        T get(CurrentWeatherObservation observation);
    }

    private record CachedWeather(
            CurrentWeatherObservation observation,
            Instant expiresAt) {
    }
}
