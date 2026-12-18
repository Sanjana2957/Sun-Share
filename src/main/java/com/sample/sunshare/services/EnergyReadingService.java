
package com.sample.sunshare.services;

import java.util.List;

import org.springframework.stereotype.Service;

import com.sample.sunshare.models.EnergyReading;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.EnergyReadingRepository;
import com.sample.sunshare.repos.InstallationRepository;
import com.sample.sunshare.repos.UserRepository;

@Service
public class EnergyReadingService {

    private final EnergyReadingRepository energyReadingRepository;
    private final InstallationRepository installationRepository;
    private final UserRepository userRepository;

    public EnergyReadingService(
            EnergyReadingRepository energyReadingRepository,
            InstallationRepository installationRepository,
            UserRepository userRepository) {
        this.energyReadingRepository = energyReadingRepository;
        this.installationRepository = installationRepository;
        this.userRepository = userRepository;
    }

    public EnergyReading saveEnergyReading(EnergyReading energyReading, Long userId) {

        if (energyReading.getEnergyGenerated() == null ||
            energyReading.getEnergyConsumed() == null ||
            energyReading.getEnergyGenerated() < 0 ||
            energyReading.getEnergyConsumed() < 0) {
            throw new RuntimeException("Invalid energy values");
        }

        Long installationId = energyReading.getInstallation().getId();

        Installation installation =
                installationRepository.findById(installationId).orElse(null);

        User user = userRepository.findById(userId).orElse(null);

        if (installation == null || user == null) {
            throw new RuntimeException("Installation or user not found");
        }

        boolean isOwner =
                installation.getProsumer().getId().equals(userId);

        boolean isMember = installation.getMembers().stream()
                .anyMatch(member -> member.getId().equals(userId));

        if (!isOwner && !isMember) {
            throw new RuntimeException("You do not belong to this installation");
        }

        boolean exists =
                energyReadingRepository
                .existsByInstallationIdAndSubmittedBy_IdAndReadingDate(
                        installationId, userId, energyReading.getReadingDate());

        if (exists) {
            throw new RuntimeException("You have already submitted a reading for this date");
        }

        energyReading.setInstallation(installation);
        energyReading.setSubmittedBy(user);
        energyReading.setStatus("PENDING");

        return energyReadingRepository.save(energyReading);
    }

    public List<EnergyReading> getAllEnergyReadings(Long userId) {
        return energyReadingRepository.findBySubmittedBy_Id(userId);
    }

    public List<EnergyReading> getAllEnergyReadings() {
        return energyReadingRepository.findAll();
    }

    public EnergyReading getEnergyReadingById(Long id, Long userId) {
        return energyReadingRepository
                .findByIdAndSubmittedBy_Id(id, userId)
                .orElse(null);
    }

    public EnergyReading updateEnergyReading(
            Long id, EnergyReading updatedReading, Long userId) {

        EnergyReading existingReading =
                getEnergyReadingById(id, userId);

        if (existingReading == null) {
            return null;
        }

        if (!"PENDING".equals(existingReading.getStatus())) {
            throw new RuntimeException("Only pending readings can be updated");
        }

        if (updatedReading.getEnergyGenerated() == null ||
            updatedReading.getEnergyConsumed() == null ||
            updatedReading.getEnergyGenerated() < 0 ||
            updatedReading.getEnergyConsumed() < 0) {
            throw new RuntimeException("Invalid energy values");
        }

        existingReading.setReadingDate(updatedReading.getReadingDate());
        existingReading.setEnergyGenerated(updatedReading.getEnergyGenerated());
        existingReading.setEnergyConsumed(updatedReading.getEnergyConsumed());

        return energyReadingRepository.save(existingReading);
    }

    public boolean deleteEnergyReading(Long id, Long userId) {

        EnergyReading reading = getEnergyReadingById(id, userId);

        if (reading == null || !"PENDING".equals(reading.getStatus())) {
            return false;
        }

        energyReadingRepository.delete(reading);
        return true;
    }
}
