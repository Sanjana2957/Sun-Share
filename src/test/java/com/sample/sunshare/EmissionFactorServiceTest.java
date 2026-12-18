package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.models.EmissionFactor;
import com.sample.sunshare.repos.EmissionFactorRepository;
import com.sample.sunshare.services.EmissionFactorService;

class EmissionFactorServiceTest {

    private EmissionFactorRepository repository;
    private EmissionFactorService service;

    @BeforeEach
    void setUp() {
        repository = mock(EmissionFactorRepository.class);
        service = new EmissionFactorService(repository);
    }

    @Test
    void usesDefaultGridFactorWhenNoRegionFactorIsConfigured() {
        assertEquals(8.2, service.calculateEmissionSavings("", 10.0), 0.0001);
    }

    @Test
    void prefersConfiguredRegionalFactor() {
        EmissionFactor factor = new EmissionFactor();
        factor.setFactorValue(0.5);
        when(repository.findFirstByRegionAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
                "North", java.time.LocalDate.now())).thenReturn(Optional.of(factor));

        assertEquals(5.0, service.calculateEmissionSavings(" North ", 10.0), 0.0001);
    }

    @Test
    void rejectsNegativeEnergyValues() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.calculateEmissionSavings(null, -1.0));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }
}
