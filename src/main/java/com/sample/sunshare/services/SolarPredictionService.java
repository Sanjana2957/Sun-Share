
package com.sample.sunshare.services;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

import com.sample.sunshare.dto.SolarForecastDay;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.repos.InstallationRepository;

@Service
public class SolarPredictionService {

    private final WeatherService weatherService;
    private final InstallationRepository installationRepository;

    // Assumed overall solar system efficiency
    private static final double PERFORMANCE_RATIO = 0.75;

    public SolarPredictionService(
            WeatherService weatherService,
            InstallationRepository installationRepository) {

        this.weatherService = weatherService;
        this.installationRepository = installationRepository;
    }

    public List<SolarForecastDay> predictEnergyProduction(
            Long installationId, String forecastLocation) {

        Installation installation = installationRepository
                .findById(installationId)
                .orElseThrow(() -> new RuntimeException("Installation not found"));

        String location = forecastLocation == null || forecastLocation.isBlank()
                ? installation.getLocation()
                : forecastLocation.trim();
        Double capacity = installation.getCapacity();

        if (capacity == null || capacity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Installation capacity must be greater than zero");
        }

        try {
            return createWeatherEstimate(weatherService.getWeatherForecast(location), capacity);
        } catch (ResponseStatusException exception) {
            return typicalWeatherEstimate(capacity);
        }
    }

    private List<SolarForecastDay> createWeatherEstimate(JsonNode forecast, double capacity) {
        if (forecast == null || !forecast.has("daily") || !forecast.get("daily").has("time")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Open-Meteo forecast is missing daily values");
        }
        JsonNode daily = forecast.get("daily");

        JsonNode dates = daily.get("time");
        if (dates == null || !dates.isArray() || dates.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Open-Meteo forecast contains no dates");
        }
        JsonNode radiation = daily.get("shortwave_radiation_sum");
        JsonNode temperature = daily.get("temperature_2m_mean");
        JsonNode maximumTemperature = daily.get("temperature_2m_max");
        JsonNode precipitationProbability = daily.get("precipitation_probability_max");
        JsonNode weatherCode = daily.get("weather_code");

        List<SolarForecastDay> predictions = new ArrayList<>();

        for (int i = 0; i < dates.size(); i++) {
            double radiationKWhPerSquareMeter = requiredValue(radiation, i, "solar radiation") / 3.6;
            double predictedEnergy = estimateDailyEnergyKwh(capacity, radiationKWhPerSquareMeter);
            int code = (int) requiredValue(weatherCode, i, "weather code");

            predictions.add(new SolarForecastDay(
                    dates.get(i).asText(),
                    capacity,
                    round(radiationKWhPerSquareMeter),
                    requiredValue(temperature, i, "average temperature"),
                    requiredValue(maximumTemperature, i, "maximum temperature"),
                    (int) requiredValue(precipitationProbability, i, "precipitation probability"),
                    code,
                    weatherDescription(code),
                    round(predictedEnergy),
                    "OPEN_METEO"));
        }

        return predictions;
    }

    private List<SolarForecastDay> typicalWeatherEstimate(double capacity) {
        List<SolarForecastDay> predictions = new ArrayList<>();
        for (int day = 0; day < 7; day++) {
            predictions.add(new SolarForecastDay(
                    LocalDate.now().plusDays(day).toString(),
                    capacity,
                    4.0,
                    0.0,
                    0.0,
                    0,
                    -1,
                    "Typical-weather estimate",
                    estimateDailyEnergyKwh(capacity, 4.0),
                    "TYPICAL_WEATHER_ESTIMATE"));
        }
        return predictions;
    }

    public double estimateDailyEnergyKwh(double capacityKw, double radiationKwhPerSquareMeter) {
        if (capacityKw <= 0 || radiationKwhPerSquareMeter < 0) {
            throw new IllegalArgumentException("Capacity must be positive and radiation cannot be negative");
        }
        return round(capacityKw * radiationKwhPerSquareMeter * PERFORMANCE_RATIO);
    }

    private double requiredValue(JsonNode values, int index, String field) {
        if (values == null || values.size() <= index || values.get(index).isNull()
                || !values.get(index).isNumber()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Open-Meteo forecast is missing " + field);
        }
        return values.get(index).asDouble();
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private String weatherDescription(int code) {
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
}
