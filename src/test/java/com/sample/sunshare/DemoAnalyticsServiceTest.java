package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import com.sample.sunshare.dto.DemoPrivateStatsResponse;
import com.sample.sunshare.services.DemoAnalyticsService;

@SpringBootTest
@AutoConfigureMockMvc
class DemoAnalyticsServiceTest {

    @Autowired
    private DemoAnalyticsService demoAnalyticsService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aggregateApiSeparatesPendingFromApprovedSyntheticRows() throws Exception {
        mockMvc.perform(get("/api/demo-analytics/overview")
                        .param("period", "daily")
                        .param("startDate", "2025-01-01")
                        .param("endDate", "2025-01-01")
                        .param("installationId", "INS-001")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_MEMBER"))
                                .jwt(token -> token
                                        .claim("userId", 1L)
                                        .claim("roles", List.of("MEMBER")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataSource").value("SYNTHETIC_DEMO_CSV"))
                .andExpect(jsonPath("$.approvedReadingCount").value(0))
                .andExpect(jsonPath("$.pendingReadingCount").value(1))
                .andExpect(jsonPath("$.approvedEnergyGeneratedKwh").value(0))
                .andExpect(jsonPath("$.pendingEnergyGeneratedKwh").isNumber())
                .andExpect(jsonPath("$.trends[0].pendingReadingCount").value(1));

        mockMvc.perform(get("/api/demo-analytics/overview")
                        .param("period", "daily")
                        .param("startDate", "2025-01-03")
                        .param("endDate", "2025-01-03")
                        .param("installationId", "INS-001")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_MEMBER"))
                                .jwt(token -> token
                                        .claim("userId", 1L)
                                        .claim("roles", List.of("MEMBER")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedReadingCount").value(1))
                .andExpect(jsonPath("$.pendingReadingCount").value(0))
                .andExpect(jsonPath("$.approvedEnergyGeneratedKwh").value(10.74));
    }

    @Test
    void privateDemoApiIsDisabledWhenNoTrustedMappingIsConfigured() throws Exception {
        mockMvc.perform(get("/api/demo-analytics/installations/INS-005/me")
                        .param("userId", "13")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_MEMBER"))
                                .jwt(token -> token
                                        .claim("userId", 13L)
                                        .claim("roles", List.of("MEMBER")))))
                .andExpect(status().isServiceUnavailable());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> demoAnalyticsService.getPrivateStats(
                        13L, "INS-005", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1)));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }

    @Test
    void mappedPrivateCsvStatsAreScopedByJwtUserAndMetadataMembership() {
        DemoAnalyticsService mappedService = new DemoAnalyticsService(
                new DefaultResourceLoader(), "13=USR-013,14=USR-014");
        DemoPrivateStatsResponse personalStats = mappedService.getPrivateStats(
                13L, "INS-005", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1));
        DemoPrivateStatsResponse anotherParticipantStats = mappedService.getPrivateStats(
                14L, "INS-005", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1));

        assertEquals("SYNTHETIC_DEMO_CSV", personalStats.dataSource());
        assertEquals(1, personalStats.readings().size());
        assertEquals(5.24, personalStats.readings().get(0).energyGeneratedKwh(), 0.001);
        assertEquals(6.32, anotherParticipantStats.readings().get(0).energyGeneratedKwh(), 0.001);
        assertFalse(personalStats.readings().get(0).toString().contains("USR-014"));
        assertThrows(ResponseStatusException.class, () -> mappedService.getPrivateStats(
                13L, "INS-001", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1)));
    }

    @Test
    void invalidAnalyticsPeriodsAreRejected() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> demoAnalyticsService.getOverview("quarterly", null, null, null));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void weeklyMonthlyAndYearlyPeriodsProduceBucketedTrends() {
        LocalDate start = LocalDate.of(2025, 1, 1);
        LocalDate end = LocalDate.of(2025, 1, 31);

        assertEquals(5, demoAnalyticsService.getOverview("weekly", start, end, "INS-001")
                .trends().size());
        assertEquals(1, demoAnalyticsService.getOverview("monthly", start, end, "INS-001")
                .trends().size());
        assertEquals(1, demoAnalyticsService.getOverview("yearly", start, end, null)
                .trends().size());
    }
}
