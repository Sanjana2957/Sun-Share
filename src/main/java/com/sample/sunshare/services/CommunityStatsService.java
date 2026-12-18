
package com.sample.sunshare.services;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.sample.sunshare.repos.EnergyReadingRepository;

@Service
public class CommunityStatsService {

    private final EnergyReadingRepository energyReadingRepository;

    public CommunityStatsService(EnergyReadingRepository energyReadingRepository) {
        this.energyReadingRepository = energyReadingRepository;
    }

    public Double getTotalEnergyGenerated() {
        return energyReadingRepository.getTotalApprovedEnergyGenerated();
    }

    public Double getTotalEnergyConsumed() {
        return energyReadingRepository.getTotalApprovedEnergyConsumed();
    }

    public Double getEnergyDifference() {
        return getTotalEnergyGenerated() - getTotalEnergyConsumed();
    }

    public Double getGeneratedEnergyByInstallation(Long installationId) {
        return energyReadingRepository.getGeneratedEnergyByInstallation(installationId);
    }

    public Double getConsumedEnergyByInstallation(Long installationId) {
        return energyReadingRepository.getConsumedEnergyByInstallation(installationId);
    }

    public Double getGeneratedEnergyByDateRange(LocalDate startDate, LocalDate endDate) {
        return energyReadingRepository.getGeneratedEnergyByDateRange(startDate, endDate);
    }

    public Double getConsumedEnergyByDateRange(LocalDate startDate, LocalDate endDate) {
        return energyReadingRepository.getConsumedEnergyByDateRange(startDate, endDate);
    }

    public Double getGeneratedEnergyByInstallationAndDateRange(
            Long installationId, LocalDate startDate, LocalDate endDate) {
        return energyReadingRepository.getGeneratedEnergyByInstallationAndDateRange(
                installationId, startDate, endDate);
    }

    public Double getConsumedEnergyByInstallationAndDateRange(
            Long installationId, LocalDate startDate, LocalDate endDate) {
        return energyReadingRepository.getConsumedEnergyByInstallationAndDateRange(
                installationId, startDate, endDate);
    }

    public List<Map<String, Object>> getDailyApprovedEnergy(
            LocalDate startDate, LocalDate endDate, Long installationId) {
        return energyReadingRepository
                .getDailyApprovedEnergy(startDate, endDate, installationId)
                .stream()
                .map(row -> {
                    Map<String, Object> daily = new LinkedHashMap<>();
                    daily.put("date", row[0]);
                    daily.put("totalEnergyGenerated", row[1]);
                    daily.put("totalEnergyConsumed", row[2]);
                    return daily;
                })
                .toList();
    }

    public List<Map<String, Object>> getInstallationLeaderboard() {
        return energyReadingRepository.getInstallationLeaderboard()
                .stream()
                .map(row -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("installationId", row[0]);
                    item.put("installationName", row[1]);
                    item.put("location", row[2]);
                    item.put("capacity", row[3]);
                    item.put("totalEnergyGenerated", row[4]);
                    item.put("totalEnergyConsumed", row[5]);
                    return item;
                })
                .toList();
    }
}
