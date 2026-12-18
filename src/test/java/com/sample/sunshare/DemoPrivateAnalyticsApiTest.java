package com.sample.sunshare;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "sunshare.demo.private-user-mappings=13=USR-013,14=USR-014")
@AutoConfigureMockMvc
class DemoPrivateAnalyticsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void privateEndpointUsesJwtIdentityAndIgnoresFrontendUserId() throws Exception {
        mockMvc.perform(get("/api/demo-analytics/installations/INS-005/me")
                        .param("startDate", "2025-01-01")
                        .param("endDate", "2025-01-01")
                        .param("userId", "14")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEMBER")).jwt(token -> token
                                .claim("userId", 13L)
                                .claim("roles", List.of("MEMBER")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readings[0].energyGeneratedKwh").value(5.24))
                .andExpect(jsonPath("$.readings[0].energyConsumedKwh").value(3.51))
                .andExpect(jsonPath("$..userId").doesNotExist())
                .andExpect(content().string(not(containsString("USR-014"))));
    }

    @Test
    void privateEndpointRejectsMappedUsersOutsideMetadataMembership() throws Exception {
        mockMvc.perform(get("/api/demo-analytics/installations/INS-001/me")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEMBER")).jwt(token -> token
                                .claim("userId", 13L)
                                .claim("roles", List.of("MEMBER")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void prosumerCannotAccessCommunityWideOrSyntheticAnalytics() throws Exception {
        var prosumer = jwt().authorities(new SimpleGrantedAuthority("ROLE_PROSUMER")).jwt(token -> token
                .claim("userId", 15L)
                .claim("roles", List.of("PROSUMER")));

        mockMvc.perform(get("/api/community-stats").with(prosumer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/community-stats/leaderboard").with(prosumer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/demo-analytics/installations").with(prosumer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/demo-analytics/overview").with(prosumer))
                .andExpect(status().isForbidden());
    }
}
