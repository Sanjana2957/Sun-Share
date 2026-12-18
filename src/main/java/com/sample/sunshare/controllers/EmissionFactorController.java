package com.sample.sunshare.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.models.EmissionFactor;
import com.sample.sunshare.services.EmissionFactorService;

@RestController
@RequestMapping("/api/emission-factors")
public class EmissionFactorController {

    private final EmissionFactorService emissionFactorService;

    public EmissionFactorController(EmissionFactorService emissionFactorService) {
        this.emissionFactorService = emissionFactorService;
    }

    @PostMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<EmissionFactor> saveEmissionFactor(
            @RequestBody EmissionFactor factor) {

        return new ResponseEntity<>(
                emissionFactorService.saveEmissionFactor(factor),
                HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<EmissionFactor>> getAllEmissionFactors() {
        return ResponseEntity.ok(emissionFactorService.getAllEmissionFactors());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmissionFactor> getEmissionFactorById(@PathVariable Long id) {

        EmissionFactor factor = emissionFactorService.getEmissionFactorById(id);

        if (factor == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(factor);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<EmissionFactor> updateEmissionFactor(
            @PathVariable Long id,
            @RequestBody EmissionFactor factor) {

        EmissionFactor updatedFactor =
                emissionFactorService.updateEmissionFactor(id, factor);

        if (updatedFactor == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(updatedFactor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<String> deleteEmissionFactor(@PathVariable Long id) {

        boolean deleted = emissionFactorService.deleteEmissionFactor(id);

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok("Emission factor deleted successfully");
    }

    @GetMapping("/calculate")
    public ResponseEntity<Double> calculateEmissionSavings(
            @RequestParam(required = false) String region,
            @RequestParam Double energyGenerated) {

        Double savings = emissionFactorService.calculateEmissionSavings(
                region, energyGenerated);

        return ResponseEntity.ok(savings);
    }
}