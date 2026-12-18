
package com.sample.sunshare.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.models.ElectronicDevice;
import com.sample.sunshare.services.ElectronicDeviceService;

@RestController
@RequestMapping("/api/electronic-devices")
@PreAuthorize("hasRole('PROSUMER')")
public class ElectronicDeviceController {

    private final ElectronicDeviceService electronicDeviceService;

    public ElectronicDeviceController(
            ElectronicDeviceService electronicDeviceService) {
        this.electronicDeviceService = electronicDeviceService;
    }

    @PostMapping
    public ResponseEntity<ElectronicDevice> saveDevice(
            @RequestBody ElectronicDevice device,
            @AuthenticationPrincipal Jwt jwt) {

        return new ResponseEntity<>(
                electronicDeviceService.saveDevice(
                        device, jwt.getClaim("userId")),
                HttpStatus.CREATED);
    }

    @GetMapping
    public List<ElectronicDevice> getAllDevices(
            @AuthenticationPrincipal Jwt jwt) {
        return electronicDeviceService.getDevicesByUser(jwt.getClaim("userId"));
    }

    @GetMapping("/user/{userId}")
    public List<ElectronicDevice> getDevicesByUser(
            @PathVariable Long userId,
            @AuthenticationPrincipal Jwt jwt) {

        if (!userId.equals(jwt.getClaim("userId"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "You can only view your own devices");
        }
        return electronicDeviceService.getDevicesByUser(userId);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ElectronicDevice> getDeviceById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        ElectronicDevice device =
                electronicDeviceService.getDeviceById(
                        id, jwt.getClaim("userId"));

        if (device == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(device);
    }

    @GetMapping("/user/{userId}/statistics")
    public Map<String, Double> getConsumptionStatistics(
            @PathVariable Long userId,
            @AuthenticationPrincipal Jwt jwt) {

        if (!userId.equals(jwt.getClaim("userId"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "You can only view your own statistics");
        }

        List<ElectronicDevice> devices =
                electronicDeviceService.getDevicesByUser(userId);

        Map<String, Double> statistics = new java.util.LinkedHashMap<>();

        for (ElectronicDevice device : devices) {
            statistics.put(
                    device.getDeviceName(),
                    electronicDeviceService.calculateDailyConsumption(device));
        }

        statistics.put(
                "TOTAL_DAILY_CONSUMPTION",
                electronicDeviceService.getTotalDailyConsumption(userId));

        statistics.put(
                "TOTAL_MONTHLY_CONSUMPTION",
                electronicDeviceService.getTotalMonthlyConsumption(userId));

        return statistics;
    }

    @PutMapping("/{id}")
    public ResponseEntity<ElectronicDevice> updateDevice(
            @PathVariable Long id,
            @RequestBody ElectronicDevice device,
            @AuthenticationPrincipal Jwt jwt) {

        ElectronicDevice updatedDevice =
                electronicDeviceService.updateDevice(
                        id, device, jwt.getClaim("userId"));

        if (updatedDevice == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(updatedDevice);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteDevice(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        boolean deleted = electronicDeviceService.deleteDevice(
                id, jwt.getClaim("userId"));

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok("Device deleted successfully");
    }
}
