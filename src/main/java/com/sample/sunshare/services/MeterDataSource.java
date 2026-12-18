package com.sample.sunshare.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.sample.sunshare.dto.CurrentWeatherObservation;
import com.sample.sunshare.models.ElectronicDevice;
import com.sample.sunshare.models.Installation;

public interface MeterDataSource {

    MeterSimulationResult sample(
            Installation installation,
            Map<Long, List<ElectronicDevice>> devicesByUser,
            Long viewerUserId,
            CurrentWeatherObservation weather,
            LocalDateTime localTime);
}
