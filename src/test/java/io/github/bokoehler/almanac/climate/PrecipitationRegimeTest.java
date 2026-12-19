package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrecipitationRegimeTest {
	@ParameterizedTest
	@EnumSource(PrecipitationRegime.class)
	void averagesToOneOverTheYearAndIsNeverNegative(PrecipitationRegime regime) {
		double sum = 0;
		int samples = 3650;
		for (int i = 0; i < samples; i++) {
			double factor = regime.factor((i + 0.5) / samples);
			assertTrue(factor >= 0, regime + " negative at " + i);
			sum += factor;
		}
		assertEquals(1.0, sum / samples, 0.001, regime.name());
	}

	@Test
	void monsoonHasADramaticWetBurst() {
		double wet = PrecipitationRegime.MONSOON.factor(0.42);
		double dry = PrecipitationRegime.MONSOON.factor(0.92);
		assertTrue(wet > 10 * dry, "monsoon wet " + wet + " dry " + dry);
	}

	@Test
	void tropicsHaveAWetAndADrySeason() {
		assertTrue(PrecipitationRegime.TROPICAL.factor(0.42) > 4 * PrecipitationRegime.TROPICAL.factor(0.92));
	}

	@Test
	void desertsGetMostOfTheirRainInAShortRainySeason() {
		double total = 0;
		double rainySeason = 0;
		int samples = 1200;
		for (int i = 0; i < samples; i++) {
			double t = (i + 0.5) / samples;
			double factor = PrecipitationRegime.ARID.factor(t);
			total += factor;
			if (t < 0.04 + 1.0 / 12 || t > 1.0 + 0.04 - 1.0 / 12) {
				rainySeason += factor;
			}
		}
		assertTrue(rainySeason / total > 0.6, "share of desert rain in its rainy sixth " + rainySeason / total);
		assertTrue(PrecipitationRegime.ARID.factor(0.5) < 0.25, "desert summer " + PrecipitationRegime.ARID.factor(0.5));
	}
}
