package com.sample.sunshare.controllers;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sample.sunshare.dto.VirtualMeterCoordinatorSummary;
import com.sample.sunshare.dto.VirtualMeterInstallationResponse;
import com.sample.sunshare.dto.VirtualMeterPeriodSummary;
import com.sample.sunshare.dto.VirtualMeterReading;
import com.sample.sunshare.dto.VirtualMeterSnapshotResponse;
import com.sample.sunshare.services.VirtualMeterService;

@RestController
@RequestMapping("/api/virtual-meter")
public class VirtualMeterController {

    private final VirtualMeterService virtualMeterService;

    public VirtualMeterController(VirtualMeterService virtualMeterService) {
        this.virtualMeterService = virtualMeterService;
    }

    @GetMapping("/my-installations")
    public ResponseEntity<List<VirtualMeterInstallationResponse>> getInstallations(
            @AuthenticationPrincipal Jwt jwt) {
        Set<String> roles = Set.copyOf(jwt.getClaimAsStringList("roles"));
        return ResponseEntity.ok(virtualMeterService.getInstallations(
                jwt.getClaim("userId"), roles.contains("COORDINATOR")));
    }

    @GetMapping("/installation/{installationId}/current")
    public ResponseEntity<VirtualMeterReading> getCurrent(
            @PathVariable Long installationId,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(virtualMeterService.getCurrent(
                installationId, jwt.getClaim("userId"), roles(jwt)));
    }

    @GetMapping("/installation/{installationId}/history")
    public ResponseEntity<List<VirtualMeterSnapshotResponse>> getHistory(
            @PathVariable Long installationId,
            @RequestParam(defaultValue = "24") int hours,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(virtualMeterService.getHistory(
                installationId, jwt.getClaim("userId"), roles(jwt), hours));
    }

    @GetMapping("/installation/{installationId}/daily-summary")
    public ResponseEntity<VirtualMeterPeriodSummary> getDailySummary(
            @PathVariable Long installationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(virtualMeterService.getDailySummary(
                installationId, jwt.getClaim("userId"), roles(jwt), date));
    }

    @GetMapping("/installation/{installationId}/monthly-summary")
    public ResponseEntity<VirtualMeterPeriodSummary> getMonthlySummary(
            @PathVariable Long installationId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(virtualMeterService.getMonthlySummary(
                installationId, jwt.getClaim("userId"), roles(jwt), year, month));
    }

    @GetMapping("/coordinator/summary")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<VirtualMeterCoordinatorSummary> getCoordinatorSummary() {
        return ResponseEntity.ok(virtualMeterService.getCoordinatorSummary());
    }

    private Set<String> roles(Jwt jwt) {
        return Set.copyOf(jwt.getClaimAsStringList("roles"));
    }
}
