package com.sample.sunshare.dto;

public record SolarForecastDay(
        String date,
        double installationCapacityKW,
        double solarRadiationKWhPerSquareMeter,
        double averageTemperatureCelsius,
        double maximumTemperatureCelsius,
        int precipitationProbabilityPercent,
        int weatherCode,
        String weatherDescription,
        double predictedEnergyKWh,
        String estimateSource) {
}
