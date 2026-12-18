package com.sample.sunshare.services;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.dto.DemoAnalyticsResponse;
import com.sample.sunshare.dto.DemoInstallationResponse;
import com.sample.sunshare.dto.DemoPrivateReadingResponse;
import com.sample.sunshare.dto.DemoPrivateStatsResponse;

@Service
public class DemoAnalyticsService {

    private static final String DATA_SOURCE = "SYNTHETIC_DEMO_CSV";
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final Map<String, DemoInstallation> installations;
    private final List<DailyRecord> dailyRecords;
    private final List<PrivateRecord> privateRecords;
    private final Map<Long, String> privateUserMappings;

    public DemoAnalyticsService(
            ResourceLoader resourceLoader,
            @Value("${sunshare.demo.private-user-mappings:}") String mappingConfig) {
        this.installations = loadInstallations(resourceLoader);
        this.dailyRecords = loadDailyRecords(resourceLoader, installations);
        this.privateRecords = loadPrivateRecords(resourceLoader);
        this.privateUserMappings = parseMappings(mappingConfig);
    }

    public List<DemoInstallationResponse> getInstallations(Long userId, boolean coordinator) {
        String demoUserId = userId == null ? null : privateUserMappings.get(userId);
        return installations.values().stream()
                .sorted(Comparator.comparing(DemoInstallation::installationId))
                .map(installation -> {
                    boolean canSeeParticipants = coordinator
                            || demoUserId != null && installation.participantUserIds().contains(demoUserId);
                    return new DemoInstallationResponse(
                            installation.installationId(),
                            installation.name(),
                            installation.location(),
                            installation.region(),
                            installation.type(),
                            installation.capacityKw(),
                            installation.shared(),
                            installation.participantCount(),
                            canSeeParticipants ? installation.participantNames() : List.of(),
                            DATA_SOURCE);
                })
                .toList();
    }

    public DemoAnalyticsResponse getOverview(
            String period,
            LocalDate requestedStart,
            LocalDate requestedEnd,
            String requestedInstallationId) {
        String normalizedPeriod = normalizePeriod(period);
        if (requestedInstallationId != null && !installations.containsKey(requestedInstallationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo installation not found");
        }

        LocalDate start = requestedStart == null
                ? dailyRecords.get(0).readingDate()
                : requestedStart;
        LocalDate end = requestedEnd == null
                ? dailyRecords.get(dailyRecords.size() - 1).readingDate()
                : requestedEnd;
        validateDateRange(start, end);

        List<DailyRecord> filtered = dailyRecords.stream()
                .filter(row -> !row.readingDate().isBefore(start) && !row.readingDate().isAfter(end))
                .filter(row -> requestedInstallationId == null
                        || requestedInstallationId.equals(row.installationId()))
                .toList();

        AnalyticsAccumulator total = new AnalyticsAccumulator();
        TreeMap<LocalDate, AnalyticsAccumulator> byPeriod = new TreeMap<>();
        Map<String, AnalyticsAccumulator> byInstallation = new HashMap<>();
        for (DailyRecord row : filtered) {
            LocalDate periodStart = periodStart(row.readingDate(), normalizedPeriod);
            byPeriod.computeIfAbsent(periodStart, unused -> new AnalyticsAccumulator()).add(row);
            byInstallation.computeIfAbsent(row.installationId(), unused -> new AnalyticsAccumulator()).add(row);
            total.add(row);
        }

        List<DemoAnalyticsResponse.TrendPoint> trends = byPeriod.entrySet().stream()
                .map(entry -> toTrend(entry.getKey(), normalizedPeriod, entry.getValue()))
                .toList();
        List<DemoAnalyticsResponse.InstallationBreakdown> breakdown = byInstallation.entrySet().stream()
                .map(entry -> toBreakdown(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(
                        DemoAnalyticsResponse.InstallationBreakdown::approvedEnergyGeneratedKwh,
                        Comparator.reverseOrder()))
                .toList();

        return new DemoAnalyticsResponse(
                DATA_SOURCE,
                normalizedPeriod,
                start,
                end,
                requestedInstallationId,
                total.approvedGenerated,
                total.approvedConsumed,
                total.approvedGenerated - total.approvedConsumed,
                total.pendingGenerated,
                total.pendingConsumed,
                total.pendingGenerated - total.pendingConsumed,
                total.approvedCount,
                total.pendingCount,
                total.approvedCo2,
                trends,
                breakdown);
    }

    public DemoPrivateStatsResponse getPrivateStats(
            Long authenticatedUserId,
            String installationId,
            LocalDate requestedStart,
            LocalDate requestedEnd) {
        if (privateUserMappings.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Private demo readings are disabled until trusted user-ID mappings are configured");
        }
        if (authenticatedUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user ID is missing");
        }
        String demoUserId = privateUserMappings.get(authenticatedUserId);
        if (demoUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "No private demo identity is mapped to this authenticated user");
        }
        DemoInstallation installation = installations.get(installationId);
        if (installation == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo installation not found");
        }
        if (!installation.participantUserIds().contains(demoUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "This user is not a participant in the demo installation");
        }

        LocalDate start = requestedStart == null
                ? privateRecords.get(0).readingDate()
                : requestedStart;
        LocalDate end = requestedEnd == null
                ? privateRecords.get(privateRecords.size() - 1).readingDate()
                : requestedEnd;
        validateDateRange(start, end);

        List<PrivateRecord> rows = privateRecords.stream()
                .filter(row -> row.installationId().equals(installationId))
                .filter(row -> row.userId().equals(demoUserId))
                .filter(row -> !row.readingDate().isBefore(start) && !row.readingDate().isAfter(end))
                .toList();

        double approvedGenerated = 0;
        double approvedConsumed = 0;
        double pendingGenerated = 0;
        double pendingConsumed = 0;
        long approvedCount = 0;
        long pendingCount = 0;
        List<DemoPrivateReadingResponse> readings = new ArrayList<>();
        for (PrivateRecord row : rows) {
            if ("APPROVED".equals(row.status())) {
                approvedGenerated += row.generatedKwh();
                approvedConsumed += row.consumedKwh();
                approvedCount++;
            } else if ("PENDING".equals(row.status())) {
                pendingGenerated += row.generatedKwh();
                pendingConsumed += row.consumedKwh();
                pendingCount++;
            }
            readings.add(new DemoPrivateReadingResponse(
                    row.readingDate(),
                    row.installationId(),
                    row.generatedKwh(),
                    row.consumedKwh(),
                    row.generatedKwh() - row.consumedKwh(),
                    row.status(),
                    DATA_SOURCE));
        }

        return new DemoPrivateStatsResponse(
                DATA_SOURCE,
                installationId,
                approvedGenerated,
                approvedConsumed,
                approvedGenerated - approvedConsumed,
                pendingGenerated,
                pendingConsumed,
                approvedCount,
                pendingCount,
                readings);
    }

    private static DemoAnalyticsResponse.TrendPoint toTrend(
            LocalDate periodStart, String period, AnalyticsAccumulator values) {
        double samples = values.weatherSampleCount;
        return new DemoAnalyticsResponse.TrendPoint(
                periodStart,
                switch (period) {
                    case "weekly" -> "Week of " + periodStart;
                    case "monthly" -> periodStart.format(MONTH_FORMAT);
                    case "yearly" -> Integer.toString(periodStart.getYear());
                    default -> periodStart.format(DATE_FORMAT);
                },
                values.approvedGenerated,
                values.approvedConsumed,
                values.pendingGenerated,
                values.pendingConsumed,
                average(values.solarRadiation, samples),
                average(values.temperature, samples),
                average(values.humidity, samples),
                average(values.cloudCover, samples),
                average(values.rainfall, samples),
                values.approvedCo2,
                values.approvedCount,
                values.pendingCount);
    }

    private DemoAnalyticsResponse.InstallationBreakdown toBreakdown(
            String installationId, AnalyticsAccumulator values) {
        DemoInstallation installation = installations.get(installationId);
        return new DemoAnalyticsResponse.InstallationBreakdown(
                installationId,
                installation.name(),
                values.approvedGenerated,
                values.approvedConsumed,
                values.approvedGenerated - values.approvedConsumed,
                values.pendingGenerated,
                values.pendingConsumed,
                values.approvedCount,
                values.pendingCount);
    }

    private static String normalizePeriod(String period) {
        String normalized = period == null ? "daily" : period.trim().toLowerCase(Locale.ROOT);
        if (!List.of("daily", "weekly", "monthly", "yearly").contains(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Period must be daily, weekly, monthly or yearly");
        }
        return normalized;
    }

    private static LocalDate periodStart(LocalDate date, String period) {
        return switch (period) {
            case "weekly" -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "monthly" -> date.withDayOfMonth(1);
            case "yearly" -> date.withDayOfYear(1);
            default -> date;
        };
    }

    private static void validateDateRange(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startDate must not be after endDate");
        }
    }

    private static Map<String, DemoInstallation> loadInstallations(ResourceLoader resourceLoader) {
        Map<String, DemoInstallation> result = new LinkedHashMap<>();
        for (Map<String, String> row : readCsv(resourceLoader, "data/sunshare_installations_metadata.csv")) {
            DemoInstallation installation = new DemoInstallation(
                    value(row, "installation_id"),
                    value(row, "installation_name"),
                    value(row, "location"),
                    value(row, "region"),
                    value(row, "installation_type"),
                    decimal(row, "capacity_kw"),
                    bool(row, "is_shared"),
                    integer(row, "participant_count"),
                    splitList(value(row, "participant_user_ids")),
                    splitList(value(row, "participant_names")));
            if (result.putIfAbsent(installation.installationId(), installation) != null) {
                throw new IllegalStateException("Duplicate installation ID in demo metadata");
            }
        }
        if (result.isEmpty()) {
            throw new IllegalStateException("Demo installation metadata is empty");
        }
        return Map.copyOf(result);
    }

    private static List<DailyRecord> loadDailyRecords(
            ResourceLoader resourceLoader, Map<String, DemoInstallation> installations) {
        List<DailyRecord> result = new ArrayList<>();
        for (Map<String, String> row : readCsv(resourceLoader, "data/sunshare_installation_daily_analytics.csv")) {
            String installationId = value(row, "installation_id");
            if (!installations.containsKey(installationId)
                    || !"true".equalsIgnoreCase(value(row, "is_aggregate_record"))
                    || !"SYNTHETIC_DEMO".equals(value(row, "data_source"))) {
                throw new IllegalStateException("Invalid aggregate demo analytics CSV row");
            }
            result.add(new DailyRecord(
                    LocalDate.parse(value(row, "reading_date")),
                    installationId,
                    value(row, "installation_name"),
                    decimal(row, "solar_radiation_kwh_m2"),
                    decimal(row, "temperature_c"),
                    decimal(row, "humidity_percent"),
                    decimal(row, "cloud_cover_percent"),
                    decimal(row, "rainfall_mm"),
                    decimal(row, "aggregate_energy_generated_kwh"),
                    decimal(row, "aggregate_energy_consumed_kwh"),
                    decimal(row, "estimated_co2_avoided_kg"),
                    value(row, "reading_status")));
        }
        result.sort(Comparator.comparing(DailyRecord::readingDate)
                .thenComparing(DailyRecord::installationId));
        if (result.isEmpty()) {
            throw new IllegalStateException("Demo daily analytics CSV is empty");
        }
        return List.copyOf(result);
    }

    private static List<PrivateRecord> loadPrivateRecords(ResourceLoader resourceLoader) {
        List<PrivateRecord> result = new ArrayList<>();
        for (Map<String, String> row : readCsv(resourceLoader, "data/sunshare_participant_private_readings.csv")) {
            if (!"PRIVATE_TO_THIS_USER".equals(value(row, "data_visibility"))
                    || !"SYNTHETIC_DEMO".equals(value(row, "data_source"))) {
                throw new IllegalStateException("Invalid private demo readings CSV row");
            }
            result.add(new PrivateRecord(
                    LocalDate.parse(value(row, "reading_date")),
                    value(row, "installation_id"),
                    value(row, "user_id"),
                    decimal(row, "individual_energy_generated_kwh"),
                    decimal(row, "individual_energy_consumed_kwh"),
                    value(row, "reading_status")));
        }
        result.sort(Comparator.comparing(PrivateRecord::readingDate)
                .thenComparing(PrivateRecord::installationId)
                .thenComparing(PrivateRecord::userId));
        if (result.isEmpty()) {
            throw new IllegalStateException("Private demo readings CSV is empty");
        }
        return List.copyOf(result);
    }

    private static Map<Long, String> parseMappings(String config) {
        if (config == null || config.isBlank()) {
            return Map.of();
        }
        Map<Long, String> mappings = new LinkedHashMap<>();
        java.util.HashSet<String> syntheticIds = new java.util.HashSet<>();
        for (String item : config.split(",")) {
            String[] pair = item.trim().split("=", -1);
            if (pair.length != 2 || !pair[1].trim().matches("USR-\\d{3}")) {
                throw new IllegalStateException(
                        "Invalid synthetic user mapping; expected comma-separated numericId=USR-### entries");
            }
            Long userId;
            try {
                userId = Long.valueOf(pair[0].trim());
            } catch (NumberFormatException exception) {
                throw new IllegalStateException("Invalid numeric user ID in synthetic user mapping", exception);
            }
            String syntheticId = pair[1].trim();
            if (userId <= 0 || mappings.putIfAbsent(userId, syntheticId) != null
                    || !syntheticIds.add(syntheticId)) {
                throw new IllegalStateException("Synthetic user mappings must be positive and one-to-one");
            }
        }
        return Map.copyOf(mappings);
    }

    private static List<Map<String, String>> readCsv(ResourceLoader loader, String path) {
        Resource resource = loader.getResource("classpath:" + path);
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new IllegalStateException("CSV resource is empty: " + path);
            }
            List<String> headers = parseCsvLine(headerLine);
            if (!headers.isEmpty() && headers.get(0).startsWith("\uFEFF")) {
                headers.set(0, headers.get(0).substring(1));
            }
            List<Map<String, String>> rows = new ArrayList<>();
            String line;
            int rowNumber = 1;
            while ((line = reader.readLine()) != null) {
                rowNumber++;
                if (line.isBlank()) {
                    continue;
                }
                List<String> fields = parseCsvLine(line);
                if (fields.size() != headers.size()) {
                    throw new IllegalStateException(
                            "Invalid CSV column count at " + path + ":" + rowNumber);
                }
                Map<String, String> row = new HashMap<>();
                for (int index = 0; index < headers.size(); index++) {
                    row.put(headers.get(index), fields.get(index));
                }
                rows.add(row);
            }
            return rows;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load demo CSV resource: " + path, exception);
        }
    }

    private static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (current == '"') {
                if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    field.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else if (current == ',' && !quoted) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(current);
            }
        }
        if (quoted) {
            throw new IllegalStateException("Malformed quoted CSV value");
        }
        fields.add(field.toString());
        return fields;
    }

    private static String value(Map<String, String> row, String name) {
        String value = row.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required demo CSV value is missing: " + name);
        }
        return value.trim();
    }

    private static double decimal(Map<String, String> row, String name) {
        try {
            return Double.parseDouble(value(row, name));
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Invalid numeric demo CSV value: " + name, exception);
        }
    }

    private static int integer(Map<String, String> row, String name) {
        try {
            return Integer.parseInt(value(row, name));
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Invalid integer demo CSV value: " + name, exception);
        }
    }

    private static boolean bool(Map<String, String> row, String name) {
        String value = value(row, name);
        if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw new IllegalStateException("Invalid boolean demo CSV value: " + name);
        }
        return Boolean.parseBoolean(value);
    }

    private static List<String> splitList(String value) {
        return java.util.Arrays.stream(value.split(";"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private static double average(double total, double count) {
        return count == 0 ? 0 : total / count;
    }

    private record DemoInstallation(
            String installationId,
            String name,
            String location,
            String region,
            String type,
            double capacityKw,
            boolean shared,
            int participantCount,
            List<String> participantUserIds,
            List<String> participantNames) {
    }

    private record DailyRecord(
            LocalDate readingDate,
            String installationId,
            String installationName,
            double solarRadiation,
            double temperature,
            double humidity,
            double cloudCover,
            double rainfall,
            double generatedKwh,
            double consumedKwh,
            double co2AvoidedKg,
            String status) {
    }

    private record PrivateRecord(
            LocalDate readingDate,
            String installationId,
            String userId,
            double generatedKwh,
            double consumedKwh,
            String status) {
    }

    private static final class AnalyticsAccumulator {
        private double approvedGenerated;
        private double approvedConsumed;
        private double pendingGenerated;
        private double pendingConsumed;
        private double approvedCo2;
        private double solarRadiation;
        private double temperature;
        private double humidity;
        private double cloudCover;
        private double rainfall;
        private double weatherSampleCount;
        private long approvedCount;
        private long pendingCount;

        private void add(DailyRecord row) {
            if ("APPROVED".equals(row.status())) {
                approvedGenerated += row.generatedKwh();
                approvedConsumed += row.consumedKwh();
                approvedCo2 += row.co2AvoidedKg();
                approvedCount++;
            } else if ("PENDING".equals(row.status())) {
                pendingGenerated += row.generatedKwh();
                pendingConsumed += row.consumedKwh();
                pendingCount++;
            }
            solarRadiation += row.solarRadiation();
            temperature += row.temperature();
            humidity += row.humidity();
            cloudCover += row.cloudCover();
            rainfall += row.rainfall();
            weatherSampleCount++;
        }
    }
}
