package com.sample.sunshare.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.sample.sunshare.dto.CurrentWeatherObservation;
import com.sample.sunshare.models.ElectronicDevice;
import com.sample.sunshare.models.Installation;

@Component
public class VirtualMeterDataSource implements MeterDataSource {

    private static final double PERFORMANCE_RATIO = 0.75;
    private static final double ESTIMATED_VOLTAGE_V = 230.0;
    private static final double ESTIMATED_POWER_FACTOR = 0.95;
    private static final double FALLBACK_DAILY_RADIATION_KWH_PER_SQUARE_METER = 4.0;
    private static final double[] LIVE_LOAD_VARIATIONS = {0.80, 1.0, 1.20, 0.90, 1.10};
    private static final double[] SOLAR_OUTPUT_VARIATIONS = {0.92, 1.06, 0.98, 1.08, 0.96};

    private final SolarPredictionService solarPredictionService;

    public VirtualMeterDataSource(SolarPredictionService solarPredictionService) {
        this.solarPredictionService = solarPredictionService;
    }

    @Override
    public MeterSimulationResult sample(
            Installation installation,
            Map<Long, List<ElectronicDevice>> devicesByUser,
            Long viewerUserId,
            CurrentWeatherObservation weather,
            LocalDateTime localTime) {

        double capacityKw = installation.getCapacity();
        double solarCurve = solarCurve(localTime);
        double dailyRadiationKwh = weather == null
                || weather.dailyShortwaveRadiationMegajoulesPerSquareMeter() == null
                ? FALLBACK_DAILY_RADIATION_KWH_PER_SQUARE_METER
                : Math.max(0, weather.dailyShortwaveRadiationMegajoulesPerSquareMeter() / 3.6);
        double expectedDailySolarKwh = solarPredictionService
                .estimateDailyEnergyKwh(capacityKw, dailyRadiationKwh);
        double solarPowerKw = Math.min(
                capacityKw,
                expectedDailySolarKwh * Math.PI / 24.0
                        * solarCurve * currentWeatherFactor(weather, solarCurve)
                        * solarOutputVariation(installation, localTime));
        double daylightFraction = daylightEnergyFraction(localTime);
        double generatedTodayKwh = expectedDailySolarKwh * daylightFraction;
        double generatedThisMonthKwh = expectedDailySolarKwh
                * (localTime.getDayOfMonth() - 1 + daylightFraction);

        double consumptionPowerKw = 0;
        double consumedTodayKwh = 0;
        double consumedThisMonthKwh = 0;
        boolean usesFallbackProfile = false;
        for (Map.Entry<Long, List<ElectronicDevice>> entry : devicesByUser.entrySet()) {
            UserConsumption consumption = consumptionForUser(
                    entry.getKey(), entry.getValue(), localTime);
            consumptionPowerKw += consumption.currentPowerKw();
            consumedTodayKwh += consumption.consumedTodayKwh();
            consumedThisMonthKwh += consumption.consumedThisMonthKwh();
            usesFallbackProfile |= consumption.fallback();
        }

        Double myConsumptionPowerKw = null;
        Double myConsumedTodayKwh = null;
        Double myConsumedThisMonthKwh = null;
        if (viewerUserId != null && devicesByUser.containsKey(viewerUserId)) {
            UserConsumption personal = consumptionForUser(
                    viewerUserId, devicesByUser.get(viewerUserId), localTime);
            myConsumptionPowerKw = personal.currentPowerKw();
            myConsumedTodayKwh = personal.consumedTodayKwh();
            myConsumedThisMonthKwh = personal.consumedThisMonthKwh();
        }

        double estimatedCurrentA = consumptionPowerKw * 1000.0
                / (ESTIMATED_VOLTAGE_V * ESTIMATED_POWER_FACTOR);
        double solarPerformancePercent = capacityKw <= 0
                ? 0
                : Math.min(100, solarPowerKw / capacityKw * 100.0);

        return new MeterSimulationResult(
                round(solarPowerKw),
                round(consumptionPowerKw),
                round(generatedTodayKwh),
                round(consumedTodayKwh),
                round(generatedThisMonthKwh),
                round(consumedThisMonthKwh),
                ESTIMATED_VOLTAGE_V,
                round(estimatedCurrentA),
                ESTIMATED_POWER_FACTOR,
                round(solarPerformancePercent),
                usesFallbackProfile ? "FALLBACK_DEMO_PROFILE" : "REGISTERED_DEVICES_AND_BASE_LOAD",
                roundNullable(myConsumptionPowerKw),
                roundNullable(myConsumedTodayKwh),
                roundNullable(myConsumedThisMonthKwh));
    }

    private UserConsumption consumptionForUser(
            Long userId, List<ElectronicDevice> devices, LocalDateTime localTime) {
        boolean fallback = devices == null || devices.isEmpty();
        int variation = Math.floorMod(Long.hashCode(userId), 5);
        double steadyLoadKw = 0.045 + variation * 0.01;
        double peakActivityKw = 0.12 + variation * 0.015;
        double offPeakActivityKw = 0.035 + variation * 0.005;
        double elapsedHours = localTime.toLocalTime().toSecondOfDay() / 3600.0;
        double elapsedPeakHours = elapsedPeakHours(localTime);
        double dailyEnergyKwh = steadyLoadKw * 24
                + peakActivityKw * 10
                + offPeakActivityKw * 14;
        double consumedTodayKwh = steadyLoadKw * elapsedHours
                + peakActivityKw * elapsedPeakHours
                + offPeakActivityKw * (elapsedHours - elapsedPeakHours);
        double currentPowerKw = steadyLoadKw
                + householdActivityKw(localTime, peakActivityKw, offPeakActivityKw);

        if (!fallback) {
            for (ElectronicDevice device : devices) {
                double ratedPowerKw = Math.max(0, number(device.getPowerRatingWatts()))
                        * Math.max(0, number(device.getQuantity())) / 1000.0;
                double usageHours = usageHours(device);
                dailyEnergyKwh += ratedPowerKw * usageHours;
                currentPowerKw += isDeviceRunning(userId, device, localTime)
                        ? ratedPowerKw
                        : 0;
                consumedTodayKwh += ratedPowerKw
                        * elapsedUsageHours(userId, device, localTime);
            }
        }

        currentPowerKw *= liveLoadVariation(userId, localTime);
        return new UserConsumption(
                currentPowerKw,
                consumedTodayKwh,
                dailyEnergyKwh * (localTime.getDayOfMonth() - 1)
                        + consumedTodayKwh,
                fallback);
    }

    private double householdActivityKw(
            LocalDateTime localTime, double peakActivityKw, double offPeakActivityKw) {
        double hour = localTime.getHour() + localTime.getMinute() / 60.0;
        return hour >= 6 && hour < 10 || hour >= 17 && hour < 23
                ? peakActivityKw
                : offPeakActivityKw;
    }

    private double elapsedPeakHours(LocalDateTime localTime) {
        double elapsedHours = localTime.toLocalTime().toSecondOfDay() / 3600.0;
        return hoursBetween(0, elapsedHours, 6, 10)
                + hoursBetween(0, elapsedHours, 17, 23);
    }

    private double hoursBetween(
            double elapsedStart, double elapsedEnd, double periodStart, double periodEnd) {
        return Math.max(0, Math.min(elapsedEnd, periodEnd) - Math.max(elapsedStart, periodStart));
    }

    private double liveLoadVariation(Long userId, LocalDateTime localTime) {
        int phase = Math.floorMod(
                localTime.toLocalTime().toSecondOfDay() + Long.hashCode(userId),
                LIVE_LOAD_VARIATIONS.length);
        return LIVE_LOAD_VARIATIONS[phase];
    }

    private double solarOutputVariation(Installation installation, LocalDateTime localTime) {
        int installationOffset = installation.getId() == null
                ? 0
                : installation.getId().hashCode();
        int phase = Math.floorMod(
                localTime.toLocalTime().toSecondOfDay() + installationOffset,
                SOLAR_OUTPUT_VARIATIONS.length);
        return SOLAR_OUTPUT_VARIATIONS[phase];
    }

    private boolean isDeviceRunning(
            Long userId, ElectronicDevice device, LocalDateTime localTime) {
        double usageHours = usageHours(device);
        if (usageHours <= 0) {
            return false;
        }
        if (usageHours >= 24) {
            return true;
        }

        double startHour = usageStartHour(userId, device, usageHours);
        double nowHour = localTime.getHour() + localTime.getMinute() / 60.0;
        return nowHour >= startHour && nowHour < startHour + usageHours;
    }

    private double elapsedUsageHours(
            Long userId, ElectronicDevice device, LocalDateTime localTime) {
        double usageHours = usageHours(device);
        if (usageHours <= 0) {
            return 0;
        }
        double nowHour = localTime.getHour() + localTime.getMinute() / 60.0
                + localTime.getSecond() / 3600.0;
        if (usageHours >= 24) {
            return nowHour;
        }
        return Math.max(0, Math.min(
                usageHours,
                nowHour - usageStartHour(userId, device, usageHours)));
    }

    private double usageStartHour(Long userId, ElectronicDevice device, double usageHours) {
        int period = Math.floorMod(
                Long.hashCode(userId) * 31
                        + (device.getId() == null ? 0 : device.getId().hashCode())
                        + (device.getDeviceName() == null ? 0 : device.getDeviceName().hashCode()),
                3);
        double[] starts = {6.0, 10.0, 17.0};
        double[] ends = {10.0, 17.0, 23.0};
        double window = ends[period] - starts[period];
        if (usageHours > window) {
            return 0;
        }
        int offsetSlots = (int) Math.floor((window - usageHours) * 4);
        int offset = offsetSlots == 0 || device.getId() == null
                ? 0
                : Math.floorMod(device.getId().hashCode() + Long.hashCode(userId), offsetSlots + 1);
        return starts[period] + offset / 4.0;
    }

    private double solarCurve(LocalDateTime localTime) {
        double hour = localTime.getHour() + localTime.getMinute() / 60.0;
        if (hour < 6 || hour >= 18) {
            return 0;
        }
        return Math.sin(Math.PI * (hour - 6) / 12.0);
    }

    private double daylightEnergyFraction(LocalDateTime localTime) {
        double hour = localTime.getHour() + localTime.getMinute() / 60.0
                + localTime.getSecond() / 3600.0;
        if (hour <= 6) {
            return 0;
        }
        if (hour >= 18) {
            return 1;
        }
        double daylightProgress = (hour - 6) / 12.0;
        return (1 - Math.cos(Math.PI * daylightProgress)) / 2.0;
    }

    private double currentWeatherFactor(CurrentWeatherObservation weather, double solarCurve) {
        if (weather == null) {
            return 0.78;
        }
        double cloudCover = weather.cloudCoverPercent() == null
                ? 0
                : clamp(weather.cloudCoverPercent(), 0, 100);
        double cloudFactor = 1 - cloudCover / 100.0 * 0.75;
        double rainFactor = weather.rainMillimeters() != null
                && weather.rainMillimeters() > 0
                || weather.precipitationMillimeters() != null
                        && weather.precipitationMillimeters() > 0
                ? 0.65
                : 1.0;
        double fallbackFactor = cloudFactor * rainFactor;

        if (weather.shortwaveRadiationWattsPerSquareMeter() == null || solarCurve <= 0) {
            return fallbackFactor;
        }
        double clearSkyRadiation = 900 * solarCurve;
        double radiationFactor = clamp(
                weather.shortwaveRadiationWattsPerSquareMeter() / clearSkyRadiation,
                0,
                1.1);
        return clamp(0.7 * radiationFactor + 0.3 * fallbackFactor, 0, 1.1);
    }

    private double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private double number(Number value) {
        return value == null ? 0 : value.doubleValue();
    }

    private double usageHours(ElectronicDevice device) {
        return Math.max(0, Math.min(24, number(device.getDailyUsageHours())));
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private Double roundNullable(Double value) {
        return value == null ? null : round(value);
    }

    private record UserConsumption(
            double currentPowerKw,
            double consumedTodayKwh,
            double consumedThisMonthKwh,
            boolean fallback) {
    }
}
