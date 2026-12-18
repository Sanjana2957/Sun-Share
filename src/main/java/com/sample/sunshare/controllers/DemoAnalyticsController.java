package com.sample.sunshare.controllers;

import java.time.LocalDate;
import java.util.List;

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

import com.sample.sunshare.dto.DemoAnalyticsResponse;
import com.sample.sunshare.dto.DemoInstallationResponse;
import com.sample.sunshare.dto.DemoPrivateStatsResponse;
import com.sample.sunshare.services.DemoAnalyticsService;

@RestController
@RequestMapping("/api/demo-analytics")
public class DemoAnalyticsController {

    private final DemoAnalyticsService demoAnalyticsService;

    public DemoAnalyticsController(DemoAnalyticsService demoAnalyticsService) {
        this.demoAnalyticsService = demoAnalyticsService;
    }

    @GetMapping("/installations")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<List<DemoInstallationResponse>> getInstallations(
            @AuthenticationPrincipal Jwt jwt) {
        boolean coordinator = jwt.getClaimAsStringList("roles").contains("COORDINATOR");
        return ResponseEntity.ok(demoAnalyticsService.getInstallations(
                jwt.getClaim("userId"), coordinator));
    }

    @GetMapping("/overview")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<DemoAnalyticsResponse> getOverview(
            @RequestParam(required = false) String period,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String installationId) {
        return ResponseEntity.ok(demoAnalyticsService.getOverview(
                period, startDate, endDate, installationId));
    }

    @GetMapping("/installations/{installationId}/me")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<DemoPrivateStatsResponse> getMyPrivateStats(
            @PathVariable String installationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(demoAnalyticsService.getPrivateStats(
                jwt.getClaim("userId"), installationId, startDate, endDate));
    }
}
