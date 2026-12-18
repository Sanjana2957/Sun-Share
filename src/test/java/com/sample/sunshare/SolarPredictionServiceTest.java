package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.dto.SolarForecastDay;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.repos.InstallationRepository;
import com.sample.sunshare.services.SolarPredictionService;
import com.sample.sunshare.services.WeatherService;

class SolarPredictionServiceTest {

    private WeatherService weatherService;
    private InstallationRepository installationRepository;
    private SolarPredictionService service;

    @BeforeEach
    void setUp() {
        weatherService = mock(WeatherService.class);
        installationRepository = mock(InstallationRepository.class);
        service = new SolarPredictionService(weatherService, installationRepository);
    }

    @Test
    void returnsSevenDayTypicalEstimateWhenWeatherServiceIsUnavailable() {
        Installation installation = new Installation();
        installation.setId(7L);
        installation.setLocation("Unknown place");
        installation.setCapacity(5.0);
        when(installationRepository.findById(7L)).thenReturn(Optional.of(installation));
        when(weatherService.getWeatherForecast("Unknown place"))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY));

        List<SolarForecastDay> forecast = service.predictEnergyProduction(7L, null);

        assertEquals(7, forecast.size());
        assertEquals(15.0, forecast.get(0).predictedEnergyKWh(), 0.0001);
        assertEquals("TYPICAL_WEATHER_ESTIMATE", forecast.get(0).estimateSource());
        assertTrue(forecast.get(0).date().length() == 10);
    }
}
