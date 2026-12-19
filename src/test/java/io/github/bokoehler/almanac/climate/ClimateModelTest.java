package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClimateModelTest {
	private static final ClimateProfile PLAINS = ClimateProfile.of(ClimateZone.TEMPERATE, 13.0, 0.4);
	private static final ClimateProfile JUNGLE = ClimateProfile.of(ClimateZone.TROPICAL, 26.0, 0.9);
	private static final YearVariation CALM = YearVariation.none();

	@Test
	void plainsFreezeOnWinterNightsButNeverInSummer() {
		assertTrue(night(PLAINS, 0.88).freezing(), "mid-winter night " + night(PLAINS, 0.88));
		for (double t = 0.25; t < 0.5; t += 0.01) {
			assertFalse(night(PLAINS, t).freezing(), "summer night at " + t);
		}
		assertTrue(day(PLAINS, 0.4).temperature() > 25.0, "summer afternoon " + day(PLAINS, 0.4));
	}

	@Test
	void theTropicsNeverFreeze() {
		for (int i = 0; i < 48; i++) {
			assertTrue(night(JUNGLE, i / 48.0).temperature() > 15.0);
		}
	}

	@Test
	void seasonsFollowTheExpectedOrder() {
		double spring = dailyMean(PLAINS, 0.125);
		double summer = dailyMean(PLAINS, 0.375);
		double autumn = dailyMean(PLAINS, 0.625);
		double winter = dailyMean(PLAINS, 0.875);
		assertTrue(winter < spring && spring < summer, "spring " + spring + " summer " + summer);
		assertTrue(winter < autumn && autumn < summer, "autumn " + autumn);
	}

	@Test
	void mountainsAreColder() {
		double valley = ClimateModel.sample(PLAINS, CALM, 1, 0.4, 0.375, 64, 0).temperature();
		double peak = ClimateModel.sample(PLAINS, CALM, 1, 0.4, 0.375, 280, 0).temperature();
		assertEquals(-5.0, peak - valley, 1e-9);
	}

	@Test
	void theSouthernHemisphereHasSummerInTheCalendarsWinter() {
		ClimateProfile south = new ClimateProfile(ClimateZone.TEMPERATE, 13, 13, 9, 0.08, -45, 0.4);
		assertTrue(dailyMean(south, 0.875) > dailyMean(south, 0.375));
		assertEquals(dailyMean(PLAINS, 0.375), dailyMean(south, 0.875), 1e-9);
	}

	@Test
	void dailyMeanIsTheAverageOfTheDay() {
		// With the swing symmetric in area, the sample averaged over a day is close to the daily mean.
		double sum = 0;
		int steps = 2400;
		for (int i = 0; i < steps; i++) {
			sum += ClimateModel.sample(PLAINS, CALM, 1, 0.3, i / (double) steps, 64, 0).temperature();
		}
		assertEquals(dailyMean(PLAINS, 0.3), sum / steps, 0.3);
	}

	@Test
	void sameInputsGiveBitIdenticalOutputs() {
		YearVariation variation = new YearVariation(31337L, 1.0);
		for (int i = 0; i < 200; i++) {
			double t = i / 200.0;
			ClimateSample a = ClimateModel.sample(PLAINS, variation, 4, t, t * 7 % 1, 100, 0.3);
			ClimateSample b = ClimateModel.sample(PLAINS, variation, 4, t, t * 7 % 1, 100, 0.3);
			assertEquals(Double.doubleToRawLongBits(a.temperature()), Double.doubleToRawLongBits(b.temperature()));
			assertEquals(Double.doubleToRawLongBits(a.moisture()), Double.doubleToRawLongBits(b.moisture()));
		}
	}

	@Test
	void badProfileValuesAreClamped() {
		ClimateProfile wild = new ClimateProfile(ClimateZone.ARID, 999, -5, Double.NaN, 3, 200, -1);
		assertEquals(60.0, wild.meanTemperature());
		assertEquals(0.0, wild.seasonalAmplitude());
		assertEquals(0.0, wild.diurnalRange());
		assertEquals(0.25, wild.seasonalLag());
		assertEquals(90.0, wild.latitude());
		assertEquals(0.0, wild.moisture());
	}

	private static double dailyMean(ClimateProfile profile, double yearFraction) {
		return ClimateModel.dailyMean(profile, CALM, 1, yearFraction);
	}

	private static ClimateSample night(ClimateProfile profile, double yearFraction) {
		return ClimateModel.sample(profile, CALM, 1, yearFraction, DiurnalCycle.COLDEST, 64, 0);
	}

	private static ClimateSample day(ClimateProfile profile, double yearFraction) {
		return ClimateModel.sample(profile, CALM, 1, yearFraction, DiurnalCycle.WARMEST, 64, 0);
	}
}
