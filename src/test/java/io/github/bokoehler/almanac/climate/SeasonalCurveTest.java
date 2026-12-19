package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonalCurveTest {
	@Test
	void warmestAndColdestComeAfterTheSolstices() {
		double lag = 0.08;
		double warmest = argMax(t -> SeasonalCurve.anomaly(t, 10, lag));
		double coldest = argMax(t -> -SeasonalCurve.anomaly(t, 10, lag));
		assertEquals(YearCycle.SUMMER_SOLSTICE + lag, warmest, 0.002);
		assertEquals(YearCycle.WINTER_SOLSTICE + lag, coldest, 0.002);
		// Mid-to-late summer and mid-to-late winter, as the design asks.
		assertTrue(warmest > 1.0 / 3.0 && warmest < 0.5, "warmest " + warmest);
		assertTrue(coldest > 5.0 / 6.0 && coldest < 1.0, "coldest " + coldest);
	}

	@Test
	void coastsPeakLaterThanDeserts() {
		assertTrue(SeasonalCurve.warmestPoint(ClimateZone.OCEANIC.seasonalLag())
				> SeasonalCurve.warmestPoint(ClimateZone.ARID.seasonalLag()));
	}

	@Test
	void swingStaysWithinTheAmplitudeAndRepeatsEveryYear() {
		for (int i = 0; i <= 1000; i++) {
			double t = i / 1000.0;
			assertTrue(Math.abs(SeasonalCurve.anomaly(t, 7, 0.1)) <= 7.0 + 1e-9);
		}
		assertEquals(SeasonalCurve.anomaly(0.0, 7, 0.1), SeasonalCurve.anomaly(1.0, 7, 0.1), 1e-9);
	}

	static double argMax(java.util.function.DoubleUnaryOperator f) {
		double best = 0;
		double bestValue = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < 10_000; i++) {
			double t = i / 10_000.0;
			double v = f.applyAsDouble(t);
			if (v > bestValue) {
				bestValue = v;
				best = t;
			}
		}
		return best;
	}
}
