package com.sample.sunshare.services;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.models.EmissionFactor;
import com.sample.sunshare.repos.EmissionFactorRepository;

@Service
public class EmissionFactorService {

    private static final double DEFAULT_GRID_EMISSION_FACTOR_KG_PER_KWH = 0.82;
    private final EmissionFactorRepository emissionFactorRepository;

    public EmissionFactorService(EmissionFactorRepository emissionFactorRepository) {
        this.emissionFactorRepository = emissionFactorRepository;
    }

    public EmissionFactor saveEmissionFactor(EmissionFactor factor) {
        return emissionFactorRepository.save(factor);
    }

    public List<EmissionFactor> getAllEmissionFactors() {
        return emissionFactorRepository.findAll();
    }

    public EmissionFactor getEmissionFactorById(Long id) {
        return emissionFactorRepository.findById(id).orElse(null);
    }

    public EmissionFactor updateEmissionFactor(Long id, EmissionFactor updatedFactor) {

        EmissionFactor existingFactor = emissionFactorRepository.findById(id).orElse(null);

        if (existingFactor == null) {
            return null;
        }

        existingFactor.setRegion(updatedFactor.getRegion());
        existingFactor.setFactorValue(updatedFactor.getFactorValue());
        existingFactor.setUnit(updatedFactor.getUnit());
        existingFactor.setEffectiveDate(updatedFactor.getEffectiveDate());
        existingFactor.setSource(updatedFactor.getSource());

        return emissionFactorRepository.save(existingFactor);
    }

    public boolean deleteEmissionFactor(Long id) {

        if (!emissionFactorRepository.existsById(id)) {
            return false;
        }

        emissionFactorRepository.deleteById(id);
        return true;
    }

    public Double calculateEmissionSavings(String region, Double energyGenerated) {

        if (energyGenerated == null || energyGenerated < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Energy generated must be zero or positive");
        }

        Optional<EmissionFactor> factor = region == null || region.isBlank()
                ? Optional.empty()
                : emissionFactorRepository
                        .findFirstByRegionAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
                                region.trim(), LocalDate.now());

        double emissionFactor = factor.map(EmissionFactor::getFactorValue)
                .orElse(DEFAULT_GRID_EMISSION_FACTOR_KG_PER_KWH);
        return energyGenerated * emissionFactor;
    }
}