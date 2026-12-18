package com.sample.sunshare.dto;

import java.time.LocalDateTime;

public record CurrentWeatherObservation(
        String timezone,
        LocalDateTime localTime,
        Double temperatureCelsius,
        Double relativeHumidityPercent,
        Double precipitationMillimeters,
        Double rainMillimeters,
        Double cloudCoverPercent,
        Double shortwaveRadiationWattsPerSquareMeter,
        Double dailyShortwaveRadiationMegajoulesPerSquareMeter,
        Integer weatherCode) {
}
