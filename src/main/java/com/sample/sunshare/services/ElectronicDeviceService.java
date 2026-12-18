
package com.sample.sunshare.services;

import java.util.List;

import org.springframework.stereotype.Service;

import com.sample.sunshare.models.ElectronicDevice;
import com.sample.sunshare.models.User;
import com.sample.sunshare.repos.ElectronicDeviceRepository;
import com.sample.sunshare.repos.UserRepository;

@Service
public class ElectronicDeviceService {

    private final ElectronicDeviceRepository electronicDeviceRepository;
    private final UserRepository userRepository;

    public ElectronicDeviceService(
            ElectronicDeviceRepository electronicDeviceRepository,
            UserRepository userRepository) {

        this.electronicDeviceRepository = electronicDeviceRepository;
        this.userRepository = userRepository;
    }

    public ElectronicDevice saveDevice(ElectronicDevice device, Long userId) {

        if (device.getPowerRatingWatts() == null ||
            device.getPowerRatingWatts() <= 0) {
            throw new RuntimeException("Power rating must be greater than zero");
        }

        if (device.getQuantity() == null || device.getQuantity() <= 0) {
            throw new RuntimeException("Quantity must be greater than zero");
        }

        if (device.getDailyUsageHours() == null ||
            device.getDailyUsageHours() < 0 ||
            device.getDailyUsageHours() > 24) {
            throw new RuntimeException("Daily usage must be between 0 and 24 hours");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        device.setUser(user);

        return electronicDeviceRepository.save(device);
    }

    public List<ElectronicDevice> getAllDevices() {
        return electronicDeviceRepository.findAll();
    }

    public List<ElectronicDevice> getDevicesByUser(Long userId) {
        return electronicDeviceRepository.findByUserId(userId);
    }

    public ElectronicDevice getDeviceById(Long id, Long userId) {
        return electronicDeviceRepository.findById(id)
                .filter(device -> device.getUser().getId().equals(userId))
                .orElse(null);
    }

    public Double calculateDailyConsumption(ElectronicDevice device) {

        return (device.getPowerRatingWatts()
                * device.getQuantity()
                * device.getDailyUsageHours()) / 1000.0;
    }

    public Double calculateMonthlyConsumption(ElectronicDevice device) {

        return calculateDailyConsumption(device) * 30;
    }

    public Double getTotalDailyConsumption(Long userId) {

        return getDevicesByUser(userId).stream()
                .mapToDouble(this::calculateDailyConsumption)
                .sum();
    }

    public Double getTotalMonthlyConsumption(Long userId) {

        return getTotalDailyConsumption(userId) * 30;
    }

    public ElectronicDevice updateDevice(
            Long id, ElectronicDevice updatedDevice, Long userId) {

        ElectronicDevice existingDevice =
                getDeviceById(id, userId);

        if (existingDevice == null) {
            return null;
        }

        if (updatedDevice.getDeviceName() == null ||
            updatedDevice.getDeviceName().isBlank()) {
            throw new RuntimeException("Device name is required");
        }

        if (updatedDevice.getPowerRatingWatts() == null ||
            updatedDevice.getPowerRatingWatts() <= 0) {
            throw new RuntimeException("Power rating must be greater than zero");
        }

        if (updatedDevice.getQuantity() == null ||
            updatedDevice.getQuantity() <= 0) {
            throw new RuntimeException("Quantity must be greater than zero");
        }

        if (updatedDevice.getDailyUsageHours() == null ||
            updatedDevice.getDailyUsageHours() < 0 ||
            updatedDevice.getDailyUsageHours() > 24) {
            throw new RuntimeException("Daily usage must be between 0 and 24 hours");
        }

        existingDevice.setDeviceName(updatedDevice.getDeviceName());
        existingDevice.setPowerRatingWatts(updatedDevice.getPowerRatingWatts());
        existingDevice.setQuantity(updatedDevice.getQuantity());
        existingDevice.setDailyUsageHours(updatedDevice.getDailyUsageHours());

        return electronicDeviceRepository.save(existingDevice);
    }

    public boolean deleteDevice(Long id, Long userId) {

        ElectronicDevice device = getDeviceById(id, userId);
        if (device == null) {
            return false;
        }

        electronicDeviceRepository.delete(device);
        return true;
    }
}
