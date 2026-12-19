package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YearVariationTest {
	private static final double HOUR = 1.0 / (4 * 28 * 24); // one in-game hour in a 28-day-season year

	@Test
	void strengthZeroMakesEveryYearTheSame() {
		YearVariation none = new YearVariation(123L, 0.0);
		for (long year = 1; year <= 20; year++) {
			assertEquals(0.0, none.temperatureDelta(year, 0.9, 1.0));
			assertEquals(1.0, none.moistureFactor(year, 0.3));
		}
	}

	@Test
	void changesAreSmoothHourByHourAcrossManyYearsIncludingNewYear() {
		YearVariation variation = new YearVariation(2024L, 2.0);
		double previousTemperature = variation.temperatureDelta(1, 0, 1.3);
		double previousMoisture = variation.moistureFactor(1, 0);
		for (long year = 1; year <= 30; year++) {
			for (double t = 0; t < 1.0; t += HOUR) {
				double temperature = variation.temperatureDelta(year, t, 1.3);
				double moisture = variation.moistureFactor(year, t);
				// Even at double strength, the sharpest cold snap moves less than 1 °C per hour, like a real front.
				assertTrue(Math.abs(temperature - previousTemperature) < 1.0, "°C jump in year " + year + " at " + t);
				assertTrue(Math.abs(moisture - previousMoisture) < 0.05, "wetness jump in year " + year + " at " + t);
				previousTemperature = temperature;
				previousMoisture = moisture;
			}
		}
	}

	@Test
	void traitsShowUpInTheRightSeason() {
		long seed = findSeedWith(YearTrait.BRUTAL_WINTER, 3);
		YearVariation variation = new YearVariation(seed, 1.0);
		// Mid winter of a brutal winter is clearly colder than the wobble alone could make it.
		assertTrue(variation.temperatureDelta(3, 0.86, 1.0) < -3.5);
	}

	@Test
	void moistureNeverGoesNegative() {
		YearVariation variation = new YearVariation(77L, 2.0);
		for (long year = 1; year <= 200; year++) {
			for (int i = 0; i < 48; i++) {
				assertTrue(variation.moistureFactor(year, i / 48.0) >= 0.0);
			}
		}
	}

	static long findSeedWith(YearTrait trait, long year) {
		for (long seed = 0; seed < 10_000; seed++) {
			if (YearPersonality.roll(seed, year).has(trait)) {
				return seed;
			}
		}
		throw new AssertionError("no seed rolls " + trait);
	}
}
