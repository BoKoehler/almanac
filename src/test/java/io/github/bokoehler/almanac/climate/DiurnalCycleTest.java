package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiurnalCycleTest {
	@Test
	void coldestBeforeSunriseAndWarmestMidAfternoon() {
		assertEquals(-1.0, DiurnalCycle.shape(DiurnalCycle.COLDEST), 1e-9);
		assertEquals(1.0, DiurnalCycle.shape(DiurnalCycle.WARMEST), 1e-9);
		assertEquals(DiurnalCycle.WARMEST, SeasonalCurveTest.argMax(DiurnalCycle::shape), 0.001);
		// Noon (tick 6000) is warmer than sunrise (tick 0) and midnight (tick 18000).
		assertTrue(DiurnalCycle.shape(0.25) > DiurnalCycle.shape(0.0));
		assertTrue(DiurnalCycle.shape(0.25) > DiurnalCycle.shape(0.75));
	}

	@Test
	void theCurveIsSmoothAcrossTheWholeDay() {
		double previous = DiurnalCycle.shape(0.0);
		for (int tick = 1; tick <= 24_000; tick++) {
			double current = DiurnalCycle.shape(tick / 24_000.0);
			assertTrue(Math.abs(current - previous) < 0.001, "jump at tick " + tick);
			previous = current;
		}
	}

	@Test
	void cloudsAndPolarNightShrinkTheSwing() {
		double clear = DiurnalCycle.offset(DiurnalCycle.WARMEST, 10, 0, 0.5);
		assertEquals(5.0, clear, 1e-9);
		assertEquals(2.0, DiurnalCycle.offset(DiurnalCycle.WARMEST, 10, 1, 0.5), 1e-9);
		assertEquals(1.5, DiurnalCycle.offset(DiurnalCycle.WARMEST, 10, 0, 0.0), 1e-9);
	}
}
