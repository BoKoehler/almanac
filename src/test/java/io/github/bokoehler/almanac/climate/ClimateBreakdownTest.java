package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClimateBreakdownTest {
	private static final YearVariation VARIED = new YearVariation(987654321L, 1.0);
	private static final List<ClimateProfile> PROFILES = List.of(
			ClimateProfile.of(ClimateZone.TEMPERATE, 13.0, 0.4),
			ClimateProfile.of(ClimateZone.ARID, 24.0, 0.15),
			ClimateProfile.of(ClimateZone.POLAR, -5.0, 0.5),
			new ClimateProfile(ClimateZone.MONSOON, 25.0, 4.0, 8.0, 0.07, -20.0, 0.9)); // southern hemisphere

	@Test
	void thePartsAddUpToTheSample() {
		for (ClimateProfile profile : PROFILES) {
			for (int i = 0; i < 500; i++) {
				long year = 1 + i % 7;
				double yearFraction = (i * 0.137) % 1.0;
				double dayFraction = (i * 0.291) % 1.0;
				double y = 40 + i % 180;
				double clouds = (i % 5) / 4.0;
				ClimateBreakdown parts = ClimateModel.breakdown(profile, VARIED, year, yearFraction, dayFraction, y, clouds);
				ClimateSample sample = ClimateModel.sample(profile, VARIED, year, yearFraction, dayFraction, y, clouds);
				assertEquals(sample, parts.sample());
				assertEquals(parts.mean() + parts.seasonal() + parts.yearCharacter() + parts.timeOfDay() + parts.altitude(),
						parts.temperature(), 1e-9);
				assertEquals(ClimateModel.dailyMean(profile, VARIED, year, yearFraction), parts.dailyMean(), 1e-12);
				assertEquals(ClimateModel.moisture(profile, VARIED, year, yearFraction), parts.moisture(), 1e-12);
			}
		}
	}

	@Test
	void altitudeOnlyEverCools() {
		ClimateProfile plains = PROFILES.getFirst();
		assertEquals(0.0, ClimateModel.breakdown(plains, VARIED, 1, 0.3, 0.3, 64, 0).altitude());
		assertTrue(ClimateModel.breakdown(plains, VARIED, 1, 0.3, 0.3, 200, 0).altitude() < 0);
	}

	@Test
	void cloudinessIsClamped() {
		ClimateProfile plains = PROFILES.getFirst();
		assertEquals(1.0, ClimateModel.breakdown(plains, VARIED, 1, 0.3, 0.3, 64, 7.0).cloudiness());
		assertEquals(0.0, ClimateModel.breakdown(plains, VARIED, 1, 0.3, 0.3, 64, Double.NaN).cloudiness());
	}
}
