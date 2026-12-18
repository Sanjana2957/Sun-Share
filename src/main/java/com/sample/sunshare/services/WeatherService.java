
package com.sample.sunshare.services;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import tools.jackson.databind.JsonNode;

import com.sample.sunshare.dto.CurrentWeatherObservation;

@Service
public class WeatherService {

    private final RestClient geocodingClient;
    private final RestClient weatherClient;

    public WeatherService() {
        this.geocodingClient = RestClient.create(
                "https://geocoding-api.open-meteo.com");

        this.weatherClient = RestClient.create(
                "https://api.open-meteo.com");
    }

    public JsonNode getWeatherForecast(String location) {

        if (location == null || location.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Installation location is required");
        }
        String normalizedLocation = normalizeLocation(location);

        try {
            JsonNode result = geocode(normalizedLocation);

            double latitude = result.get("latitude").asDouble();
            double longitude = result.get("longitude").asDouble();

            URI weatherUri = UriComponentsBuilder
                    .fromUriString(
                            "https://api.open-meteo.com/v1/forecast")
                    .queryParam("latitude", latitude)
                    .queryParam("longitude", longitude)
                    .queryParam("daily",
                            "shortwave_radiation_sum,temperature_2m_mean,"
                            + "temperature_2m_max,precipitation_probability_max,weather_code")
                    .queryParam("forecast_days", 7)
                    .queryParam("timezone", "auto")
                    .build()
                    .encode()
                    .toUri();

            JsonNode forecast = weatherClient.get()
                    .uri(weatherUri)
                    .retrieve()
                    .body(JsonNode.class);

            if (forecast == null || !forecast.has("daily")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "Open-Meteo returned no daily forecast");
            }

            return forecast;

        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to retrieve the live Open-Meteo forecast");
        }
    }

    public CurrentWeatherObservation getCurrentConditions(String location) {
        if (location == null || location.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Installation location is required");
        }

        try {
            JsonNode result = geocode(normalizeLocation(location));
            URI weatherUri = UriComponentsBuilder
                    .fromUriString("https://api.open-meteo.com/v1/forecast")
                    .queryParam("latitude", result.get("latitude").asDouble())
                    .queryParam("longitude", result.get("longitude").asDouble())
                    .queryParam("current",
                            "temperature_2m,relative_humidity_2m,precipitation,rain,"
                                    + "cloud_cover,shortwave_radiation,weather_code")
                    .queryParam("daily", "shortwave_radiation_sum")
                    .queryParam("forecast_days", 1)
                    .queryParam("timezone", "auto")
                    .build()
                    .encode()
                    .toUri();

            JsonNode forecast = weatherClient.get()
                    .uri(weatherUri)
                    .retrieve()
                    .body(JsonNode.class);
            if (forecast == null || !forecast.has("current")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "Open-Meteo returned no current conditions");
            }

            JsonNode current = forecast.get("current");
            String timezone = forecast.has("timezone")
                    ? forecast.get("timezone").asText()
                    : ZoneId.systemDefault().getId();
            LocalDateTime localTime = parseLocalTime(current, timezone);
            JsonNode dailyRadiation = forecast.path("daily").path("shortwave_radiation_sum");

            return new CurrentWeatherObservation(
                    timezone,
                    localTime,
                    numberOrNull(current, "temperature_2m"),
                    numberOrNull(current, "relative_humidity_2m"),
                    numberOrNull(current, "precipitation"),
                    numberOrNull(current, "rain"),
                    numberOrNull(current, "cloud_cover"),
                    numberOrNull(current, "shortwave_radiation"),
                    dailyRadiation.isArray() && !dailyRadiation.isEmpty()
                            ? numberOrNull(dailyRadiation.get(0))
                            : null,
                    integerOrNull(current, "weather_code"));
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to retrieve current Open-Meteo conditions");
        }
    }

    private JsonNode geocode(String location) {
        URI geocodingUri = UriComponentsBuilder
                .fromUriString("https://geocoding-api.open-meteo.com/v1/search")
                .queryParam("name", location)
                .queryParam("count", 1)
                .queryParam("language", "en")
                .queryParam("format", "json")
                .build()
                .encode()
                .toUri();

        JsonNode locationData = geocodingClient.get()
                .uri(geocodingUri)
                .retrieve()
                .body(JsonNode.class);
        if (locationData == null || !locationData.has("results")
                || locationData.get("results").isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Open-Meteo could not find this installation location");
        }
        return locationData.get("results").get(0);
    }

    private LocalDateTime parseLocalTime(JsonNode current, String timezone) {
        if (current.has("time")) {
            try {
                return LocalDateTime.parse(current.get("time").asText());
            } catch (DateTimeParseException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "Open-Meteo returned an invalid local time");
            }
        }
        return LocalDateTime.now(ZoneId.of(timezone));
    }

    private Double numberOrNull(JsonNode node, String field) {
        return node.has(field) && node.get(field).isNumber()
                ? node.get(field).asDouble()
                : null;
    }

    private Double numberOrNull(JsonNode node) {
        return node != null && node.isNumber() ? node.asDouble() : null;
    }

    private Integer integerOrNull(JsonNode node, String field) {
        return node.has(field) && node.get(field).isNumber()
                ? node.get(field).asInt()
                : null;
    }

    private String normalizeLocation(String location) {
        String trimmed = location.trim();
        if (trimmed.equalsIgnoreCase("Viayawada")) {
            return "Vijayawada";
        }
        return trimmed;
    }
}
