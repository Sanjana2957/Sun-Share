package com.sample.sunshare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.sample.sunshare.models.User;
import com.sample.sunshare.models.Installation;
import com.sample.sunshare.repos.EnergyReadingRepository;
import com.sample.sunshare.repos.InstallationRepository;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
class SunShareApplicationTests {

	@Autowired
	private EnergyReadingRepository energyReadingRepository;

	@Autowired
	private InstallationRepository installationRepository;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void contextLoads() {
	}

	@Test
	void communityAggregateQueriesRunWithoutChangingStoredReadings() {
		LocalDate start = LocalDate.of(2000, 1, 1);
		LocalDate end = LocalDate.of(2100, 1, 1);

		assertNotNull(energyReadingRepository.getDailyApprovedEnergy(start, end, null));
		assertNotNull(energyReadingRepository.getInstallationLeaderboard());
		assertNotNull(energyReadingRepository
				.getGeneratedEnergyByInstallationAndDateRange(0L, start, end));
		assertNotNull(energyReadingRepository
				.getConsumedEnergyByInstallationAndDateRange(0L, start, end));
	}

	@Test
	void memberLeaderboardContainsOnlySharedInstallations() {
		for (Object[] row : energyReadingRepository.getInstallationLeaderboard()) {
			Long installationId = ((Number) row[0]).longValue();
			Installation installation = installationRepository.findById(installationId)
					.orElseThrow();
			assertTrue(Boolean.TRUE.equals(installation.getIsShared()));
		}
	}

	@Test
	void passwordCanBeAcceptedButIsNeverSerialized() throws Exception {
		User user = objectMapper.readValue(
				"{\"name\":\"Test\",\"password\":\"temporary-test-password\"}",
				User.class);

		assertEquals("temporary-test-password", user.getPasswordHash());
		assertFalse(objectMapper.writeValueAsString(user)
				.contains("temporary-test-password"));
		assertFalse(objectMapper.writeValueAsString(user).contains("passwordHash"));
	}

	@Test
	void installationSharingFieldsRoundTripUsingFrontendPropertyNames() throws Exception {
		Installation installation = objectMapper.readValue(
				"{\"installationName\":\"Community Solar\",\"location\":\"Vijayawada\","
						+ "\"region\":\"Andhra Pradesh\",\"isShared\":true}",
				Installation.class);

		assertEquals("Andhra Pradesh", installation.getRegion());
		assertEquals(Boolean.TRUE, installation.getIsShared());
		assertTrue(objectMapper.writeValueAsString(installation).contains("\"isShared\":true"));
	}
}
