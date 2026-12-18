
package com.sample.sunshare.controllers;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.models.Installation;
import com.sample.sunshare.dto.SolarForecastDay;
import com.sample.sunshare.services.InstallationService;
import com.sample.sunshare.services.SolarPredictionService;

@RestController
@RequestMapping("/api/solar-predictions")
public class SolarPredictionController {

    private final SolarPredictionService solarPredictionService;
    private final InstallationService installationService;

    public SolarPredictionController(
            SolarPredictionService solarPredictionService,
            InstallationService installationService) {

        this.solarPredictionService = solarPredictionService;
        this.installationService = installationService;
    }

    @GetMapping("/{installationId}")
    public ResponseEntity<List<SolarForecastDay>> predictEnergyProduction(
            @PathVariable Long installationId,
            @RequestParam(required = false) String location,
            @AuthenticationPrincipal Jwt jwt) {

        Installation installation =
                installationService.getInstallationById(installationId);
        if (installation == null) {
            return ResponseEntity.notFound().build();
        }
        Long userId = jwt.getClaim("userId");
        boolean isParticipant = installation.getProsumer().getId().equals(userId)
                || installation.getMembers().stream()
                .anyMatch(user -> user.getId().equals(userId));
        boolean isCoordinator = jwt.getClaimAsStringList("roles")
                .contains("COORDINATOR");
        if (!isParticipant && !isCoordinator) {
            return ResponseEntity.status(403).build();
        }

        List<SolarForecastDay> predictions =
                solarPredictionService.predictEnergyProduction(installationId, location);

        return ResponseEntity.ok(predictions);
    }
}
