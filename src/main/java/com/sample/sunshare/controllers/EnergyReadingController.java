
package com.sample.sunshare.controllers;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.dto.EnergyReadingResponse;
import com.sample.sunshare.models.EnergyReading;
import com.sample.sunshare.models.ReadingReview;
import com.sample.sunshare.repos.ReadingReviewRepository;
import com.sample.sunshare.services.EnergyReadingService;

@RestController
@RequestMapping("/api/energy-readings")
public class EnergyReadingController {

    private final EnergyReadingService energyReadingService;
    private final ReadingReviewRepository readingReviewRepository;

    public EnergyReadingController(
            EnergyReadingService energyReadingService,
            ReadingReviewRepository readingReviewRepository) {
        this.energyReadingService = energyReadingService;
        this.readingReviewRepository = readingReviewRepository;
    }

    @PostMapping
    public ResponseEntity<EnergyReadingResponse> saveEnergyReading(
            @RequestBody EnergyReading reading,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = jwt.getClaim("userId");
        EnergyReading savedReading =
                energyReadingService.saveEnergyReading(reading, userId);

        return new ResponseEntity<>(EnergyReadingResponse.from(savedReading), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<EnergyReadingResponse>> getAllEnergyReadings(
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = jwt.getClaim("userId");
        if (jwt.getClaimAsStringList("roles").contains("COORDINATOR")) {
            return ResponseEntity.ok(energyReadingService.getAllEnergyReadings().stream()
                    .map(EnergyReadingResponse::from)
                    .toList());
        }
        return ResponseEntity.ok(
                energyReadingService.getAllEnergyReadings(userId).stream()
                        .map(EnergyReadingResponse::from)
                        .toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EnergyReadingResponse> getEnergyReadingById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = jwt.getClaim("userId");
        EnergyReading reading =
                energyReadingService.getEnergyReadingById(id, userId);

        if (reading == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(EnergyReadingResponse.from(reading));
    }

    @GetMapping("/{id}/review")
    public ResponseEntity<Map<String, Object>> getReadingReview(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        EnergyReading reading = energyReadingService.getAllEnergyReadings(
                jwt.getClaim("userId")).stream()
                .filter(item -> item.getId().equals(id))
                .findFirst()
                .orElse(null);
        boolean coordinator = jwt.getClaimAsStringList("roles")
                .contains("COORDINATOR");
        if (reading == null && !coordinator) {
            return ResponseEntity.notFound().build();
        }

        Optional<ReadingReview> review =
                readingReviewRepository.findFirstByEnergyReading_IdOrderByReviewedAtDesc(id);
        if (review.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        ReadingReview value = review.get();
        return ResponseEntity.ok(Map.of(
                "decision", value.getDecision(),
                "remarks", value.getRemarks() == null ? "" : value.getRemarks(),
                "reviewedAt", value.getReviewedAt()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EnergyReadingResponse> updateEnergyReading(
            @PathVariable Long id,
            @RequestBody EnergyReading reading,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = jwt.getClaim("userId");
        EnergyReading updatedReading =
                energyReadingService.updateEnergyReading(id, reading, userId);

        if (updatedReading == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(EnergyReadingResponse.from(updatedReading));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteEnergyReading(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = jwt.getClaim("userId");

        boolean deleted =
                energyReadingService.deleteEnergyReading(id, userId);

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok("Energy reading deleted successfully");
    }
}
