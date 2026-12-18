package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerRoleAccessTest {

    private static final String VALID_REQUEST =
            "{\"name\":\"Account Test\",\"email\":\"account@example.test\","
                    + "\"password\":\"valid-password-123\"}";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void onlyMembersCanCreateMemberAccounts() throws Exception {
        mockMvc.perform(post("/api/auth/community-members")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_COORDINATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyCoordinatorsCanCreateCoordinatorAccounts() throws Exception {
        mockMvc.perform(post("/api/auth/coordinators")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEMBER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isForbidden());
    }

    @Test
    void accountCreationRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/coordinators")
                        .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_REQUEST))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidAccountRequestsDoNotEchoSubmittedPasswords() throws Exception {
        MvcResult response = mockMvc.perform(post("/api/auth/community-members")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEMBER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Account Test\",\"email\":\"account@example.test\","
                                + "\"password\":\"badpw\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertFalse(response.getResponse().getContentAsString().contains("badpw"));
    }
}
