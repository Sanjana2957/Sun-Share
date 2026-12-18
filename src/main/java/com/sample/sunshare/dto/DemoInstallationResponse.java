package com.sample.sunshare.dto;

import java.util.List;

public record DemoInstallationResponse(
        String installationId,
        String installationName,
        String location,
        String region,
        String installationType,
        Double capacityKw,
        boolean shared,
        int participantCount,
        List<String> participantNames,
        String dataSource) {
}
